/*
 * Kreate
 * Copyright (C) 2026 KnightHat
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package me.knighthat.kreate3.provider.jellyfin

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.database.model.UserSong
import me.knighthat.kreate3.database.repository.UserAlbumRepository
import me.knighthat.kreate3.database.repository.UserArtistRepository
import me.knighthat.kreate3.database.repository.RemoteCatalogRepository
import me.knighthat.kreate3.database.repository.RemoteSong
import me.knighthat.kreate3.database.repository.SongReplacement
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.opensubsonic.CertificatePin
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.Collections
import kotlin.time.Instant

/** A [T] that fails at every call, for the parts a test doesn't use. */
private inline fun <reified T> unused(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
        error("${method.name} isn't used here")
    } as T

class JellyfinLibraryTest {

    private class Settings : JellyfinSettings {
        override val enabled = true
        override val url = "https://media.example.com"
        override val allowSelfSigned = false
        override val pinnedCertificate: CertificatePin? = null
        override suspend fun session() = JellyfinSession("user1", "token1")
        override fun pin(pin: CertificatePin?) = Unit
    }

    /** Remembers what it was asked to store, as the ids of the liked songs. */
    private class Recorder : RemoteCatalogRepository {
        val calls: MutableList<String> = Collections.synchronizedList(mutableListOf())
        var origin: Origin? = null

        override suspend fun syncLikedSongs(
            origin: Origin,
            songs: List<RemoteSong>,
            complete: Boolean,
        ) {
            this.origin = origin
            calls += "liked ${songs.map { it.song.id }}"
        }

        override suspend fun savePlayedSong(song: RemoteSong) = error("Not played here")

        override suspend fun saveQueuedSong(song: RemoteSong) = error("Not queued here")

        override suspend fun addToLibrary(songId: String): Boolean = error("Not added here")

        override suspend fun replaceSong(oldId: String, song: RemoteSong): SongReplacement =
            error("Not replaced here")
    }

    /** Keeps the reaction of each song, the rest of the library isn't used here. */
    private class Reactions : UserSongRepository by unused() {
        val likedAt: MutableMap<String, Instant?> = Collections.synchronizedMap(mutableMapOf())

        override suspend fun update(songId: String, transform: (UserSong) -> UserSong) {
            likedAt[songId] = transform(UserSong(songId, likedAt = likedAt[songId])).likedAt
        }
    }

    /** Remembers the bookmarks it was asked to sync, as the origin and the ids. */
    private class Bookmarks : UserAlbumRepository by unused() {
        val calls: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override suspend fun syncBookmarks(
            origin: Origin,
            bookmarked: Set<String>,
            complete: Boolean,
        ) {
            calls += "$origin ${bookmarked.sorted()}"
        }
    }

    /** Remembers the follows it was asked to sync, as the origin and the ids. */
    private class Follows : UserArtistRepository by unused() {
        val calls: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override suspend fun syncFollows(
            origin: Origin,
            followed: Set<String>,
            complete: Boolean,
        ) {
            calls += "$origin ${followed.sorted()}"
        }
    }

    private val settings = Settings()
    private val bookmarks = Bookmarks()
    private val follows = Follows()
    private val repository = Recorder()
    private val reactions = Reactions()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** The marks sent to the server, as the method and the song id. */
    private val sent: MutableList<String> = Collections.synchronizedList(mutableListOf())

    private var status = HttpStatusCode.OK

    private val liked = Instant.parse("2024-03-04T05:06:07Z")
    private val disliked = Instant.fromEpochMilliseconds(-1)

    private val provider: JellyfinProvider = run {
        val http = HttpClient(MockEngine { request ->
            val path = request.url.encodedPath
            if ("FavoriteItems" in path) {
                sent += "${request.method.value} ${path.substringAfterLast('/')}"
                respond("""{"IsFavorite":true}""", status)
            } else if ("Artists" in path) {
                respond(
                    """{"Items":[{"Id":"r1","Name":"Who","Type":"MusicArtist"}],"TotalRecordCount":1}""",
                    status,
                )
            } else if (request.url.parameters["IncludeItemTypes"] == "MusicAlbum") {
                respond(
                    """{"Items":[{"Id":"a1","Name":"Disc","Type":"MusicAlbum"},{"Id":"a2","Name":"Other","Type":"MusicAlbum"}],"TotalRecordCount":2}""",
                    status,
                )
            } else {
                respond(
                    """{"Items":[{"Id":"s1","Name":"One","Type":"Audio"},{"Id":"s2","Name":"Two","Type":"Audio"}],"TotalRecordCount":2}""",
                    status,
                )
            }
        })
        val client = JellyfinClient({ http }, Json, settings) { JellyfinDevice("Pixel", "d1", "1.0") }
        JellyfinProvider(client, settings)
    }

    private var syncs = true
    private var syncsAlbums = false
    private var syncsArtists = false

    private val library = JellyfinLibrary(
        provider,
        repository,
        reactions,
        bookmarks,
        follows,
        scope,
        syncsAlbums = { syncsAlbums },
        syncsArtists = { syncsArtists },
        syncs = { syncs },
    )

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun likingASongMarksItAsAFavoriteOnTheServer() = runBlocking {
        library.react("s1") { liked }

        assertEquals(liked, reactions.likedAt["s1"])
        assertEquals(listOf("POST s1"), sent)
    }

    @Test
    fun takingTheLikeBackTakesTheMarkAway() = runBlocking {
        reactions.likedAt["s1"] = liked

        library.react("s1") { null }

        assertNull(reactions.likedAt["s1"])
        assertEquals(listOf("DELETE s1"), sent)
    }

    @Test
    fun dislikingAFavoriteOnlyTakesTheMarkAway() = runBlocking {
        reactions.likedAt["s1"] = liked

        library.react("s1") { disliked }

        assertEquals(disliked, reactions.likedAt["s1"])
        assertEquals(listOf("DELETE s1"), sent)
    }

    @Test
    fun aDislikeOfANeutralSongStaysOnTheDevice() = runBlocking {
        library.react("s1") { disliked }

        assertEquals(disliked, reactions.likedAt["s1"])
        assertTrue(sent.isEmpty())
    }

    @Test
    fun nothingIsSentWhileTheSyncingIsOff() = runBlocking {
        syncs = false

        library.react("s1") { liked }

        assertEquals(liked, reactions.likedAt["s1"])
        assertTrue(sent.isEmpty())
    }

    @Test
    fun aMarkTheServerRefusesTakesTheLikeBack() = runBlocking {
        status = HttpStatusCode.InternalServerError

        val e = assertThrows(ServerException::class.java) {
            runBlocking { library.react("s1") { liked } }
        }

        assertTrue(e.check is ServerCheck.Rejected)
        assertNull(reactions.likedAt["s1"])
    }

    @Test
    fun theFavoritesAreStoredAsTheLikedSongs() = runBlocking {
        library.refresh().join()

        assertEquals(listOf("liked [s1, s2]"), repository.calls)
        assertEquals(Origin.JELLYFIN, repository.origin)
    }

    @Test
    fun nothingIsStoredWhileTheSyncingIsOff() = runBlocking {
        syncs = false

        library.refresh().join()

        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun theStoredAlbumsAndArtistsTakeTheirMarksFromTheFavorites() = runBlocking {
        syncs = false
        syncsAlbums = true
        syncsArtists = true

        library.refresh().join()

        assertEquals(listOf("JELLYFIN [a1, a2]"), bookmarks.calls)
        assertEquals(listOf("JELLYFIN [r1]"), follows.calls)
        assertTrue(repository.calls.isEmpty())
    }

    @Test
    fun albumsAndArtistsAreLeftAloneWhileTheirSyncingIsOff() = runBlocking {
        library.refresh().join()

        assertTrue(bookmarks.calls.isEmpty())
        assertTrue(follows.calls.isEmpty())
    }

    @Test
    fun theFavoritesAreNotFetchedAgainRightAway() = runBlocking {
        library.refresh().join()
        library.refresh().join()

        assertEquals(1, repository.calls.size)

        library.refreshNow().join()

        assertEquals(2, repository.calls.size)
    }
}
