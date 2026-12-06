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

package me.knighthat.kreate3.provider.opensubsonic

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.database.repository.RemoteSong
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.SearchResults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.Collections
import javax.net.ssl.SSLHandshakeException
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class OpenSubsonicProviderTest {

    private class FakeSettings(
        override var enabled: Boolean = true,
        override var url: String = "https://music.example.com",
        override var auth: OpenSubsonicAuth = OpenSubsonicAuth.PASSWORD,
        var username: String = "me",
        var password: String = "secret",
        var apiKey: String = "key123",
        override var allowSelfSigned: Boolean = false,
        override var pinnedCertificate: CertificatePin? = null,
    ) : OpenSubsonicSettings {

        override suspend fun username() = username

        override suspend fun password() = password

        override suspend fun apiKey() = apiKey

        override fun pin(pin: CertificatePin?) {
            pinnedCertificate = pin
        }
    }

    // Requests may run in parallel, like the albums of an artist
    private val requests: MutableList<HttpRequestData> =
        Collections.synchronizedList(mutableListOf())

    private fun provider(
        settings: OpenSubsonicSettings = FakeSettings(),
        respond: suspend (HttpRequestData) -> String = { OK },
    ): OpenSubsonicProvider {
        val engine = MockEngine { request ->
            requests += request
            respond(
                content = respond(request),
                status = HttpStatusCode.OK,
                headers = Headers.build { append(HttpHeaders.ContentType, "application/json") },
            )
        }
        val client = HttpClient(engine)
        return OpenSubsonicProvider({ client }, Json { ignoreUnknownKeys = true }, settings)
    }

    private fun HttpRequestData.form(): Parameters = runBlocking {
        io.ktor.http.parseQueryString(body.toByteArray().decodeToString())
    }

    @Test
    fun pingDoesNotContactTheServerWhileDisabled() = runBlocking {
        val result = provider(FakeSettings(enabled = false)).ping()

        assertEquals(ServerCheck.Disabled, result)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun checkingCredentialsDoesNotContactTheServerWhileDisabled() = runBlocking {
        val result = provider(FakeSettings(enabled = false)).checkCredentials()

        assertEquals(ServerCheck.Disabled, result)
        assertTrue(requests.isEmpty())
    }

    @Test
    fun pingNeedsAnAddress() = runBlocking {
        assertEquals(ServerCheck.NotConfigured, provider(FakeSettings(url = " ")).ping())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun pingSendsNoCredentialsAndReportsTheServer() = runBlocking {
        val result = provider().ping()

        val server = (result as ServerCheck.Success).server
        assertEquals("1.16.1", server.apiVersion)
        assertEquals("navidrome", server.type)
        assertEquals("0.55.0", server.serverVersion)
        assertTrue(server.isOpenSubsonic)

        val request = requests.single()
        assertEquals("https://music.example.com/rest/ping", request.url.toString())
        val form = request.form()
        assertNull(form["u"])
        assertNull(form["t"])
        assertNull(form["apiKey"])
    }

    @Test
    fun serverThatRefusesTheMissingSignInIsStillAvailable() = runBlocking {
        val result = provider { FAILED_40 }.ping()

        assertTrue(result is ServerCheck.Success)
    }

    @Test
    fun pingNoticesAnAnswerThatIsNotSubsonic() = runBlocking {
        assertEquals(ServerCheck.NotSubsonic, provider { "<html>Login</html>" }.ping())
    }

    @Test
    fun pingReportsAServerThatCannotBeReached() = runBlocking {
        val result = provider { throw IOException("refused") }.ping()

        assertEquals(ServerCheck.Unreachable("refused"), result)
    }

    @Test
    fun aChangedCertificateIsReportedWithBothFingerprints() = runBlocking {
        val changed = CertificateChangedException("music.test", "NEW", "OLD")
        val result =
            provider { throw SSLHandshakeException("refused").apply { initCause(changed) } }.ping()

        assertEquals(ServerCheck.CertificateChanged("music.test", "NEW", "OLD"), result)
    }

    @Test
    fun anUntrustedCertificateIsNotReportedAsUnreachable() = runBlocking {
        val result = provider { throw SSLHandshakeException("Trust anchor not found") }.ping()

        assertEquals(ServerCheck.UntrustedCertificate("Trust anchor not found"), result)
    }

    @Test
    fun aCertificateProblemOnAnotherAddressOfTheHostIsFound() = runBlocking {
        val result = provider {
            throw IOException("Failed to connect to [fd00::1]:443").apply {
                addSuppressed(SSLHandshakeException("Trust anchor not found"))
            }
        }.ping()

        assertEquals(ServerCheck.UntrustedCertificate("Trust anchor not found"), result)
    }

    @Test
    fun aSelfSignedCertificateIsReportedWithItsDetails() = runBlocking {
        val certificate = SelfSignedCertificate("music.test", "CN=music.test", 1L, 2L, "FP")
        val untrusted = UntrustedSelfSignedException(certificate)
        val result =
            provider { throw SSLHandshakeException("refused").apply { initCause(untrusted) } }.ping()

        assertEquals(
            ServerCheck.UntrustedCertificate(untrusted.message.orEmpty(), certificate),
            result
        )
    }

    @Test
    fun acceptingACertificateRemembersIt() {
        val settings = FakeSettings()

        provider(settings).trust(SelfSignedCertificate("music.test", "CN=music.test", 1L, 2L, "FP"))

        assertEquals(CertificatePin("music.test", "FP"), settings.pinnedCertificate)
    }

    @Test
    fun trustingAChangeRemembersTheNewCertificate() {
        val settings = FakeSettings(pinnedCertificate = CertificatePin("music.test", "OLD"))

        provider(settings).trust(ServerCheck.CertificateChanged("music.test", "NEW", "OLD"))

        assertEquals(CertificatePin("music.test", "NEW"), settings.pinnedCertificate)
    }

    @Test
    fun theServerAddressIsKnownOnlyWhileInUse() {
        assertEquals(
            "https://music.example.com",
            provider(FakeSettings(url = "https://music.example.com/")).serverUrl
        )
        assertNull(provider(FakeSettings(url = "")).serverUrl)
        assertNull(provider(FakeSettings(enabled = false)).serverUrl)
    }

    @Test
    fun theLibraryIsNotListedWhileDisabled() = runBlocking {
        val server = provider(FakeSettings(enabled = false))

        assertNull(server.libraryAlbums())
        assertNull(server.libraryArtists())
        assertNull(server.libraryPlaylists())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun albumsAreListedPageByPageWithTheirStars() = runBlocking {
        val server = provider { request ->
            val offset = request.form()["offset"]!!.toInt()
            // A full first page, then the last one
            val count = if (offset == 0) 500 else 2
            val albums = (0 until count).joinToString(",") { i ->
                val n = offset + i
                if (n == 0)
                    """{"id":"a0","name":"First","artist":"Solo","year":2001,"starred":"2024-05-01T10:00:00Z","explicitStatus":"explicit"}"""
                else
                    """{"id":"a$n","name":"Album $n","artists":[{"id":"x","name":"One"},{"id":"y","name":"Two"}]}"""
            }
            """{"subsonic-response":{"status":"ok","version":"1.16.1","albumList2":{"album":[$albums]}}}"""
        }

        val albums = server.libraryAlbums()!!

        assertEquals(502, albums.size)
        assertEquals(listOf("0", "500"), requests.map { it.form()["offset"] })
        assertTrue(requests.all { it.form()["type"] == "alphabeticalByName" && it.form()["u"] == "me" })

        val (first, starred) = albums.first()
        assertEquals("a0", first.id)
        assertEquals(Origin.OPEN_SUBSONIC, first.origin)
        assertEquals("First", first.name)
        assertEquals(listOf("Solo"), first.artists)
        assertEquals(2001, first.year)
        assertEquals(true, first.isExplicit)
        assertEquals(Instant.parse("2024-05-01T10:00:00Z"), starred)

        val (second, notStarred) = albums[1]
        assertEquals(listOf("One", "Two"), second.artists)
        assertNull(second.isExplicit)
        assertNull(notStarred)
    }

    @Test
    fun artistsOfEveryIndexAreListed() = runBlocking {
        val server = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","artists":{"index":[
                {"name":"A","artist":[{"id":"r1","name":"Abba","starred":"2023-01-02T03:04:05.678Z"}]},
                {"name":"B","artist":[{"id":"r2","name":"Bjork"}]}]}}}"""
        }

        val artists = server.libraryArtists()!!

        assertEquals("getArtists", requests.single().url.encodedPath.substringAfterLast('/'))
        assertEquals(listOf("Abba", "Bjork"), artists.map { it.item.name })
        assertEquals("r1", artists[0].item.id)
        assertEquals(Instant.parse("2023-01-02T03:04:05.678Z"), artists[0].starredAt)
        assertNull(artists[1].starredAt)
    }

    @Test
    fun starredAlbumsAreAskedForByType() = runBlocking {
        val server = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","albumList2":{"album":[
                {"id":"a1","name":"Liked","starred":"2024-05-01T10:00:00Z"}]}}}"""
        }

        val albums = server.libraryAlbums(starredOnly = true)!!

        assertEquals("starred", requests.single().form()["type"])
        assertEquals(listOf("a1"), albums.map { it.item.id })
    }

    @Test
    fun starredArtistsLeaveTheOthersOut() = runBlocking {
        val server = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","artists":{"index":[
                {"name":"A","artist":[{"id":"r1","name":"Abba","starred":"2023-01-02T03:04:05.678Z"}]},
                {"name":"B","artist":[{"id":"r2","name":"Bjork"}]}]}}}"""
        }

        assertEquals(listOf("r1"), server.libraryArtists(starredOnly = true)!!.map { it.item.id })
    }

    @Test
    fun playlistsKeepTheirServerIdApart() = runBlocking {
        val server = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","playlists":{"playlist":[
                {"id":"p1","name":"Road trip","songCount":3}]}}}"""
        }

        val playlist = server.libraryPlaylists()!!.single()

        assertEquals("Road trip", playlist.name)
        assertEquals(0L, playlist.id)
        assertEquals(Origin.OPEN_SUBSONIC, playlist.origin)
        assertEquals("p1", playlist.remoteId)
    }

    @Test
    fun anAlbumComesWithItsSongsInOrder() = runBlocking {
        val (album, songs) = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","album":{
                "id":"al1","name":"FEAR","artist":"NF","year":2025,"starred":"2024-01-01T00:00:00Z","song":[
                {"id":"s1","title":"One","albumId":"al1","album":"FEAR","track":1,"duration":200,"artistId":"ar1","artist":"NF"},
                {"id":"s2","title":"Two","albumId":"al1","album":"FEAR","track":2,"duration":181,"explicitStatus":"explicit",
                 "starred":"2024-02-03T04:05:06Z","artists":[{"id":"ar1","name":"NF"},{"id":"ar2","name":"mgk"}]}]}}}"""
        }.albumWithSongs("al1")!!

        assertEquals("al1", requests.single().form()["id"])
        assertEquals("FEAR", album.item.name)
        assertEquals(listOf("s1", "s2"), songs.map { it.song.id })

        val (one, onesAlbum, onesArtists, notStarred) = songs[0]
        assertEquals("One", one.name)
        assertEquals(Origin.OPEN_SUBSONIC, one.origin)
        assertEquals("al1", one.albumId)
        assertEquals(1, one.albumPosition)
        assertEquals(200.seconds, one.duration)
        assertEquals("FEAR", onesAlbum?.name)
        assertEquals(listOf("ar1"), onesArtists.map { it.id })
        assertNull(notStarred)

        val two = songs[1]
        assertEquals(true, two.song.isExplicit)
        assertEquals(listOf("NF", "mgk"), two.artists.map { it.name })
        assertEquals(Instant.parse("2024-02-03T04:05:06Z"), two.starredAt)
    }

    @Test
    fun anArtistComesWithTheSongsOfEveryAlbum() = runBlocking {
        val found = provider { request ->
            when (request.url.encodedPath.substringAfterLast('/')) {
                "getArtist" -> """{"subsonic-response":{"status":"ok","version":"1.16.1","artist":{
                    "id":"ar1","name":"NF","album":[{"id":"al1","name":"A"},{"id":"al2","name":"B"}]}}}"""

                else -> {
                    val id = request.form()["id"]
                    """{"subsonic-response":{"status":"ok","version":"1.16.1","album":{"id":"$id","name":"$id",
                        "song":[{"id":"$id-s","title":"t","albumId":"$id","artistId":"ar1"}]}}}"""
                }
            }
        }.artistWithSongs("ar1")!!

        assertEquals("NF", found.artist.item.name)
        assertEquals(setOf("al1", "al2"), found.albums.map { it.item.id }.toSet())
        assertEquals(setOf("al1-s", "al2-s"), found.songs.map { it.song.id }.toSet())
        assertEquals(3, requests.size)
    }

    @Test
    fun anArtistComesWithTheirAlbumsAlone() = runBlocking {
        val (artist, albums) = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","artist":{
                "id":"ar1","name":"NF","album":[{"id":"al1","name":"A"},{"id":"al2","name":"B"}]}}}"""
        }.artistWithAlbums("ar1")!!

        assertEquals("NF", artist.item.name)
        assertEquals(listOf("al1", "al2"), albums.map { it.item.id })
        assertTrue(requests.single().url.encodedPath.endsWith("getArtist"))
    }

    @Test
    fun topSongsAreTheServersRankingWhenItHasEnough() = runBlocking {
        val songs = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","topSongs":{"song":[
                {"id":"s1","title":"One","artistId":"ar1"},
                {"id":"x1","title":"Other","artistId":"ar9"},
                {"id":"s2","title":"Two","artistId":"ar1"},
                {"id":"s3","title":"Three","artistId":"ar1"}]}}}"""
        }.topSongs("ar1", "NF", 2)!!

        val form = requests.single().form()
        assertTrue(requests.single().url.encodedPath.endsWith("getTopSongs"))
        assertEquals("NF", form["artist"])
        assertEquals("2", form["count"])
        assertEquals(listOf("s1", "s2"), songs.map { it.song.id })
    }

    @Test
    fun topSongsAreFilledFromASearchOfTheArtistsName() = runBlocking {
        val songs = provider { request ->
            when (request.url.encodedPath.substringAfterLast('/')) {
                "getTopSongs" ->
                    """{"subsonic-response":{"status":"ok","version":"1.16.1","topSongs":{"song":[
                        {"id":"s1","title":"One","artistId":"ar1"}]}}}"""

                else ->
                    """{"subsonic-response":{"status":"ok","version":"1.16.1","searchResult3":{"song":[
                        {"id":"x1","title":"NF tribute","artistId":"ar9"},
                        {"id":"s1","title":"One","artistId":"ar1"},
                        {"id":"s2","title":"Two","artists":[{"id":"ar9","name":"mgk"},{"id":"ar1","name":"NF"}]},
                        {"id":"s3","title":"Three","artistId":"ar1"},
                        {"id":"s4","title":"Four","artistId":"ar1"}]}}}"""
            }
        }.topSongs("ar1", "NF", 3)!!

        assertEquals(listOf("s1", "s2", "s3"), songs.map { it.song.id })
        val search = requests.last().form()
        assertEquals("NF", search["query"])
        assertEquals("50", search["songCount"])
        assertEquals(listOf("0", "0"), listOf(search["albumCount"], search["artistCount"]))
    }

    @Test
    fun aServerWithoutTopSongsHasThemFromTheSearch() = runBlocking {
        val songs = provider { request ->
            when (request.url.encodedPath.substringAfterLast('/')) {
                "getTopSongs" ->
                    """{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":0,"message":"Not implemented"}}}"""

                else ->
                    """{"subsonic-response":{"status":"ok","version":"1.16.1","searchResult3":{"song":[
                        {"id":"s1","title":"One","artistId":"ar1"}]}}}"""
            }
        }.topSongs("ar1", "NF", 10)!!

        assertEquals(listOf("s1"), songs.map { it.song.id })
        assertEquals(2, requests.size)
    }

    @Test
    fun aPlaylistComesWithItsEntries() = runBlocking {
        val (playlist, songs, editable) = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","playlist":{"id":"p1","name":"Mix","entry":[
                {"id":"s9","title":"Nine"},{"id":"s3","title":"Three","albumId":"al3","album":"Three"}]}}}"""
        }.playlistWithSongs("p1")!!

        assertEquals("p1", requests.single().form()["id"])
        assertEquals("Mix", playlist.name)
        assertEquals("p1", playlist.remoteId)
        // Naming neither a `readonly` nor an owner, it is tried
        assertTrue(editable)
        assertEquals(listOf("s9", "s3"), songs.map { it.song.id })
        assertNull(songs[0].album)
        assertEquals("al3", songs[1].album?.id)
    }

    @Test
    fun aPlaylistIsRearrangedByTakingEverySongOutAndAddingThemAgain() = runBlocking {
        val server = provider { request ->
            if (request.url.encodedPath.endsWith("getPlaylist")) {
                """{"subsonic-response":{"status":"ok","version":"1.16.1","playlist":{"id":"p1","name":"Mix","entry":[
                    {"id":"a"},{"id":"b"},{"id":"c"}]}}}"""
            } else {
                OK
            }
        }

        val done = server.rearrangePlaylist("p1") { current -> current.reversed() }

        assertEquals(true, done)
        val update = requests.last()
        assertTrue(update.url.encodedPath.endsWith("updatePlaylist"))
        assertEquals(listOf("p1"), update.form().getAll("playlistId"))
        assertEquals(listOf("0", "1", "2"), update.form().getAll("songIndexToRemove"))
        assertEquals(listOf("c", "b", "a"), update.form().getAll("songIdToAdd"))
    }

    @Test
    fun manySongsAreAddedWithOneRequestAndTheServerKeepsDuplicates() = runBlocking {
        val server = provider()

        val sent = server.addSongsToPlaylist("p1", listOf("a", "b", "a"), skipExisting = false)

        assertEquals(3, sent)
        // Nothing is read first, the server takes a song twice
        val update = requests.single()
        assertTrue(update.url.encodedPath.endsWith("updatePlaylist"))
        assertEquals(listOf("p1"), update.form().getAll("playlistId"))
        assertEquals(listOf("a", "b", "a"), update.form().getAll("songIdToAdd"))
    }

    @Test
    fun songsAlreadyInThePlaylistAreLeftOutWhenAskedTo() = runBlocking {
        val server = provider { request ->
            if (request.url.encodedPath.endsWith("getPlaylist")) {
                """{"subsonic-response":{"status":"ok","version":"1.16.1","playlist":{"id":"p1","name":"Mix","entry":[
                    {"id":"a"},{"id":"b"}]}}}"""
            } else {
                OK
            }
        }

        val sent = server.addSongsToPlaylist("p1", listOf("a", "c", "d"), skipExisting = true)

        assertEquals(2, sent)
        assertEquals(listOf("c", "d"), requests.last().form().getAll("songIdToAdd"))
    }

    @Test
    fun aLongListOfSongsIsSentInParts() = runBlocking {
        val server = provider()
        val ids = (1..450).map { "s$it" }

        val sent = server.addSongsToPlaylist("p1", ids, skipExisting = false)

        assertEquals(450, sent)
        assertEquals(listOf(200, 200, 50), requests.map { it.form().getAll("songIdToAdd")!!.size })
        assertEquals(ids, requests.flatMap { it.form().getAll("songIdToAdd")!! })
    }

    @Test
    fun songsAreNotAddedWhileTheServerIsOff() = runBlocking {
        val server = provider(FakeSettings(enabled = false))

        assertNull(server.addSongsToPlaylist("p1", listOf("a"), skipExisting = false))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun songsOnlyTakenOutAreRemovedByPositionAndNotAddedAgain() = runBlocking {
        val server = provider { request ->
            if (request.url.encodedPath.endsWith("getPlaylist")) {
                """{"subsonic-response":{"status":"ok","version":"1.16.1","playlist":{"id":"p1","name":"Mix","entry":[
                    {"id":"a"},{"id":"b"},{"id":"a"}]}}}"""
            } else {
                OK
            }
        }

        val done = server.rearrangePlaylist("p1") { current -> current.filter { it != "a" } }

        assertEquals(true, done)
        val update = requests.last()
        assertEquals(listOf("0", "2"), update.form().getAll("songIndexToRemove"))
        assertTrue(update.form().getAll("songIdToAdd").isNullOrEmpty())
    }

    @Test
    fun aPlaylistIsDeletedById() = runBlocking {
        assertTrue(provider().deletePlaylist("p1"))

        val request = requests.single()
        assertTrue(request.url.encodedPath.endsWith("deletePlaylist"))
        assertEquals("p1", request.form()["id"])
    }

    @Test
    fun aPlaylistThatChangedIsLeftAlone() = runBlocking {
        val server = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","playlist":{"id":"p1","name":"Mix","entry":[{"id":"a"}]}}}"""
        }

        assertEquals(false, server.rearrangePlaylist("p1") { null })
        // Only the fetch, nothing was written
        assertEquals(1, requests.size)
    }

    @Test
    fun aPlaylistTheServerCallsReadonlyCannotBeEdited() = runBlocking {
        fun editable(fields: String) = runBlocking {
            requests.clear()
            provider {
                """{"subsonic-response":{"status":"ok","version":"1.16.1","playlist":{"id":"p1","name":"Mix",$fields"entry":[]}}}"""
            }.playlistWithSongs("p1")!!.editable
        }

        assertFalse(editable(""""readonly":true,"""))
        assertTrue(editable(""""readonly":false,"owner":"someone","""))
        // Without `readonly`, the owner decides
        assertFalse(editable(""""owner":"someone","""))
        assertTrue(editable(""""owner":"me","""))
    }

    @Test
    fun starredSongsComeWithWhenTheyWereStarred() = runBlocking {
        val songs = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","starred2":{
                "album":[{"id":"al1","name":"A"}],
                "song":[{"id":"s1","title":"One","starred":"2024-02-03T04:05:06Z"},{"id":"s2","title":"Two","starred":"2024-01-01T00:00:00Z"}]}}}"""
        }.starredSongs()!!

        assertTrue(requests.single().url.encodedPath.endsWith("getStarred2"))
        assertEquals(listOf("s1", "s2"), songs.map { it.song.id })
        assertEquals(Instant.parse("2024-02-03T04:05:06Z"), songs[0].starredAt)
    }

    @Test
    fun aStarIsSentAndTakenAwayById() = runBlocking {
        val server = provider()

        assertTrue(server.setStarred("s1", true))
        assertTrue(server.setStarred("s1", false))

        assertEquals(
            listOf("star s1", "unstar s1"),
            requests.map { "${it.url.encodedPath.substringAfterLast('/')} ${it.form()["id"]}" },
        )
    }

    @Test
    fun albumsAndArtistsAreStarredByTheirOwnParameter() = runBlocking {
        val server = provider()

        assertTrue(server.setAlbumStarred("al1", true))
        assertTrue(server.setArtistStarred("ar1", false))

        assertEquals(
            listOf("star albumId=al1", "unstar artistId=ar1"),
            requests.map { request ->
                val form = request.form()
                val (name, id) = listOf("albumId", "artistId").firstNotNullOf { name ->
                    form[name]?.let { name to it }
                }
                "${request.url.encodedPath.substringAfterLast('/')} $name=$id"
            },
        )
        // Not as a song, the id alone would name a folder
        assertTrue(requests.none { it.form()["id"] != null })
    }

    @Test
    fun aStarTheServerRefusesFails() {
        val server = provider {
            """{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":70,"message":"Not found"}}}"""
        }

        assertThrows(ServerException::class.java) { runBlocking { server.setStarred("s1", true) } }
    }

    @Test
    fun theSongPlayingNowIsToldWithoutCountingAPlay() = runBlocking {
        assertTrue(provider().scrobble("s1", playedAt = null))

        val request = requests.single()
        assertTrue(request.url.encodedPath.endsWith("scrobble"))
        val form = request.form()
        assertEquals("s1", form["id"])
        assertEquals("false", form["submission"])
        assertNull(form["time"])
    }

    @Test
    fun aPlayIsCountedAtTheTimeItBegan() = runBlocking {
        assertTrue(provider().scrobble("s1", Instant.fromEpochSeconds(1_700_000_000)))

        val form = requests.single().form()
        assertEquals("s1", form["id"])
        assertEquals("true", form["submission"])
        assertEquals("1700000000000", form["time"])
    }

    @Test
    fun aSongComesWithItsAlbumAndArtists() = runBlocking {
        val song = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","song":{
                "id":"s1","title":"One","albumId":"al1","album":"A",
                "artists":[{"id":"ar1","name":"Abba"}]}}}"""
        }.songDetails("s1")!!

        val request = requests.single()
        assertTrue(request.url.encodedPath.endsWith("getSong"))
        assertEquals("s1", request.form()["id"])
        assertEquals("One", song.song.name)
        assertEquals("al1", song.album?.id)
        assertEquals(listOf("ar1"), song.artists.map { it.id })
    }

    @Test
    fun similarSongsAreAskedForByIdAndCount() = runBlocking {
        val server = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","similarSongs2":{
                "song":[{"id":"s2","title":"Two"},{"id":"s3","title":"Three"}]}}}"""
        }
        val songs = server.similarSongs("s1", 20)!!

        val request = requests.single()
        assertTrue(request.url.encodedPath.endsWith("getSimilarSongs2"))
        assertEquals("s1", request.form()["id"])
        assertEquals("20", request.form()["count"])
        assertEquals(listOf("s2", "s3"), songs.map { it.song.id })
    }

    @Test
    fun aServerWithNothingSimilarAnswersEmpty() = runBlocking {
        val songs = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1"}}"""
        }.similarSongs("s1", 20)

        assertEquals(emptyList<RemoteSong>(), songs)
    }

    @Test
    fun albumNotesAndArtistBiographiesArePlainText() = runBlocking {
        val server = provider { request ->
            when (request.url.encodedPath.substringAfterLast('/')) {
                "getAlbumInfo2" ->
                    """{"subsonic-response":{"status":"ok","version":"1.16.1","albumInfo":{
                        "notes":"An album.<br/><a href=\"https://last.fm\">Read more</a>"}}}"""

                else ->
                    """{"subsonic-response":{"status":"ok","version":"1.16.1","artistInfo2":{
                        "biography":" ","similarArtist":[]}}}"""
            }
        }

        assertEquals("An album.\nRead more", server.albumNotes("al1"))
        assertEquals("al1", requests.single().form()["id"])
        // A server without a biography gives a blank one
        assertNull(server.artistBiography("ar1"))
        assertEquals("0", requests.last().form()["count"])
    }

    private fun lyricsServer(extensions: String, lyrics: String) = provider { request ->
        when (request.url.encodedPath.substringAfterLast('/')) {
            "getOpenSubsonicExtensions" ->
                """{"subsonic-response":{"status":"ok","version":"1.16.1","openSubsonicExtensions":[
                    $extensions]}}"""

            else -> """{"subsonic-response":{"status":"ok","version":"1.16.1","lyricsList":{
                    "structuredLyrics":[$lyrics]}}}"""
        }
    }

    @Test
    fun lyricsAreTheFirstSyncedOnesWithTheirOffsetApplied() = runBlocking {
        val server = lyricsServer(
            """{"name":"songLyrics","versions":[1]}""",
            """{"lang":"eng","synced":false,"line":[{"value":"Plain"}]},
               {"lang":"eng","synced":true,"offset":500,
                "line":[{"start":300,"value":"A"},{"start":2500,"value":"B"}]}"""
        )

        val lyrics = server.lyrics("s1")!!

        assertTrue(lyrics.synced)
        assertEquals(
            listOf(
                ServerLyrics.LyricsLine(0, "A"),
                ServerLyrics.LyricsLine(2000, "B")
            ), lyrics.lines
        )
        assertEquals("s1", requests.last().form()["id"])
    }

    @Test
    fun lyricsWithoutTimesArePlain() = runBlocking {
        val server = lyricsServer(
            """{"name":"songLyrics","versions":[1]}""",
            """{"lang":"xxx","synced":false,"line":[{"value":"One"},{"value":"Two"}]}"""
        )

        val lyrics = server.lyrics("s1")!!

        assertFalse(lyrics.synced)
        assertEquals(listOf(null, null), lyrics.lines.map { it.start })
        assertEquals(listOf("One", "Two"), lyrics.lines.map { it.text })
    }

    @Test
    fun aServerWithoutTheExtensionHasNoLyrics() = runBlocking {
        val server = lyricsServer("""{"name":"transcoding","versions":[1]}""", "")

        assertNull(server.lyrics("s1"))
        assertTrue(requests.none { it.url.encodedPath.endsWith("getLyricsBySongId") })
    }

    @Test
    fun anEmptyAnswerIsNoLyrics() = runBlocking {
        val server = lyricsServer(
            """{"name":"songLyrics","versions":[1]}""",
            """{"lang":"eng","synced":true,"line":[]}"""
        )

        assertNull(server.lyrics("s1"))
    }

    @Test
    fun nothingIsFetchedWhileDisabled() = runBlocking {
        val server = provider(FakeSettings(enabled = false))

        assertNull(server.albumWithSongs("al1"))
        assertNull(server.artistWithSongs("ar1"))
        assertNull(server.artistWithAlbums("ar1"))
        assertNull(server.topSongs("ar1", "NF", 10))
        assertNull(server.playlistWithSongs("p1"))
        assertNull(server.starredSongs())
        assertFalse(server.setStarred("s1", true))
        assertFalse(server.setAlbumStarred("al1", true))
        assertFalse(server.setArtistStarred("ar1", true))
        assertFalse(server.scrobble("s1", playedAt = null))
        assertNull(server.similarSongs("s1", 20))
        assertNull(server.songDetails("s1"))
        assertNull(server.albumNotes("al1"))
        assertNull(server.artistBiography("ar1"))
        assertNull(server.lyrics("s1"))
        assertNull(server.searchLibrary("abba", 10, 10, 10))
        assertEquals(SearchResults.EMPTY, server.search("abba"))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun searchingAsksForEachKindFromTheSameOffset() = runBlocking {
        val found = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","searchResult3":{
                "artist":[{"id":"ar1","name":"ABBA"}],
                "album":[{"id":"al1","name":"Gold","artist":"ABBA"}],
                "song":[{"id":"s1","title":"Waterloo"},{"id":"s2","title":"SOS"}]}}}"""
        }.searchLibrary("abba", songs = 20, albums = 0, artists = 5, offset = 40)!!

        val request = requests.single()
        assertTrue(request.url.encodedPath.endsWith("search3"))
        val form = request.form()
        assertEquals("abba", form["query"])
        assertEquals(
            listOf("20", "0", "5"),
            listOf(form["songCount"], form["albumCount"], form["artistCount"])
        )
        assertEquals(
            listOf("40", "40", "40"),
            listOf(form["songOffset"], form["albumOffset"], form["artistOffset"])
        )

        assertEquals(listOf("s1", "s2"), found.songs.map { it.song.id })
        // Asked for none, so the album the server listed anyway is left out
        assertTrue(found.albums.isEmpty())
        assertEquals(listOf("ABBA"), found.artists.map { it.item.name })
    }

    @Test
    fun aSearchCountsTheSongsLeftOutWithoutAnId() = runBlocking {
        val found = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","searchResult3":{
                "song":[{"id":"s1","title":"Waterloo"},{"title":"No id"},{"id":"s3","title":"SOS"}]}}}"""
        }.searchLibrary("abba", songs = 3, albums = 0, artists = 0)!!

        assertEquals(listOf("s1", "s3"), found.songs.map { it.song.id })
        // Three were listed, so a page of three isn't taken for the last one
        assertEquals(3, found.songsListed)
    }

    @Test
    fun aBlankSearchAsksNothing() = runBlocking {
        assertEquals(SearchResults.EMPTY, provider().search("  "))
        assertTrue(requests.isEmpty())
    }

    /** Answers `getShares` with [shares] and `createShare` with a new link, other calls with [other]. */
    private fun shareServer(shares: String, other: (HttpRequestData) -> String = { OK }) =
        provider { request ->
            when (request.url.encodedPath.substringAfterLast('/')) {
                "getShares" -> """{"subsonic-response":{"status":"ok","version":"1.16.1","shares":{"share":[$shares]}}}"""
                "createShare" -> """{"subsonic-response":{"status":"ok","version":"1.16.1","shares":{"share":[
                {"id":"new","url":"https://music.example.com/share/new"}]}}}"""

                else -> other(request)
            }
        }

    private fun share(id: String, vararg entries: String, expires: String? = null) =
        """{"id":"$id","url":"https://music.example.com/share/$id"${
            expires?.let { ",\"expires\":\"$it\"" }.orEmpty()
        },
            "entry":[${entries.joinToString(",") { """{"id":"$it"}""" }}]}"""

    private fun createdShares() = requests.filter { it.url.encodedPath.endsWith("/createShare") }

    @Test
    fun anAlbumsExistingShareIsUsedAgain() = runBlocking {
        val link = shareServer(share("other", "al-2") + "," + share("mine", "al-1"))
            .shareLink(Shareable.Album("al-1"), "FEAR")

        assertEquals("https://music.example.com/share/mine", link)
        assertTrue(createdShares().isEmpty())
    }

    @Test
    fun aShareIsMadeWhenTheItemHasNone() = runBlocking {
        val link = shareServer(share("other", "al-2")).shareLink(Shareable.Album("al-1"), "FEAR")

        assertEquals("https://music.example.com/share/new", link)
        val form = createdShares().single().form()
        assertEquals("al-1", form["id"])
        assertEquals("FEAR", form["description"])
    }

    @Test
    fun aSongIsSharedAlone() = runBlocking {
        val server = shareServer(share("two", "s-1", "s-2") + "," + share("one", "s-1"))

        assertEquals(
            "https://music.example.com/share/one",
            server.shareLink(Shareable.Song("s-1"), "Mockingbird"),
        )
        assertEquals(
            "https://music.example.com/share/new",
            server.shareLink(Shareable.Song("s-2"), "Lose Yourself"),
        )
        assertEquals("s-2", createdShares().single().form()["id"])
    }

    @Test
    fun anExpiredShareIsNotUsedAgain() = runBlocking {
        val link = shareServer(share("old", "al-1", expires = "2000-01-01T00:00:00Z"))
            .shareLink(Shareable.Album("al-1"), null)

        assertEquals("https://music.example.com/share/new", link)
    }

    @Test
    fun anArtistsShareHoldsAllOfTheirAlbums() = runBlocking {
        val artist =
            """{"subsonic-response":{"status":"ok","version":"1.16.1","artist":{"id":"ar-1",
            "album":[{"id":"al-1"},{"id":"al-2"}]}}}"""

        // A share of one of their albums isn't a share of the artist
        val made =
            shareServer(share("one", "al-1")) { artist }.shareLink(Shareable.Artist("ar-1"), "NF")
        assertEquals("https://music.example.com/share/new", made)
        assertEquals("ar-1", createdShares().single().form()["id"])

        requests.clear()
        val found = shareServer(share("all", "al-2", "al-1")) { artist }.shareLink(
            Shareable.Artist("ar-1"),
            "NF"
        )
        assertEquals("https://music.example.com/share/all", found)
        assertTrue(createdShares().isEmpty())
    }

    @Test
    fun aPlaylistsShareHoldsAllOfItsSongs() = runBlocking {
        val playlist =
            """{"subsonic-response":{"status":"ok","version":"1.16.1","playlist":{"id":"p-1",
            "entry":[{"id":"s-1"},{"id":"s-2"}]}}}"""

        val found = shareServer(
            share(
                "mix",
                "s-1",
                "s-2"
            )
        ) { playlist }.shareLink(Shareable.Playlist("p-1"), "Mix")

        assertEquals("https://music.example.com/share/mix", found)
        assertTrue(createdShares().isEmpty())
    }

    @Test
    fun aServerThatDeniesTheShareSaysWhy() = runBlocking {
        val server = provider { request ->
            if (request.url.encodedPath.endsWith("/getShares"))
                """{"subsonic-response":{"status":"ok","version":"1.16.1","shares":{}}}"""
            else
                """{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":70,"message":"not found"}}}"""
        }

        val error = assertThrows(ServerException::class.java) {
            runBlocking { server.shareLink(Shareable.Album("al-1"), null) }
        }
        assertEquals(ServerCheck.Rejected(70, "not found"), error.check)
    }

    @Test
    fun noShareIsMadeWhileDisabled() = runBlocking {
        assertNull(provider(FakeSettings(enabled = false)).shareLink(Shareable.Album("al-1"), null))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun theShareRoleIsReadForTheUser() = runBlocking {
        val server = provider { USER_MAY_SHARE }

        assertEquals(true, server.shareRole())
        assertEquals("me", requests.single().form()["username"])
        assertTrue(requests.single().url.encodedPath.endsWith("/rest/getUser"))
    }

    @Test
    fun theShareRoleIsAskedOnce() = runBlocking {
        val server = provider {
            """{"subsonic-response":{"status":"ok","version":"1.16.1","user":{"username":"me","shareRole":false}}}"""
        }

        assertEquals(false, server.shareRole())
        assertEquals(false, server.shareRole())
        assertEquals(1, requests.size)
    }

    @Test
    fun anUnreadableShareRoleIsUnknown() = runBlocking {
        val server = provider {
            """{"subsonic-response":{"status":"failed","version":"1.16.1","error":{"code":50,"message":"admin only"}}}"""
        }

        assertNull(server.shareRole())
        assertNull(provider(FakeSettings(enabled = false)).shareRole())
    }

    @Test
    fun withAnApiKeyTheUsernameComesFromTheToken() = runBlocking {
        val role =
            provider(FakeSettings(auth = OpenSubsonicAuth.API_KEY, username = "")) { request ->
                if (request.url.encodedPath.endsWith("/tokenInfo"))
                    """{"subsonic-response":{"status":"ok","version":"1.16.1","tokenInfo":{"username":"keyed"}}}"""
                else
                    USER_MAY_SHARE
            }.shareRole()

        assertEquals(true, role)
        assertEquals("keyed", requests.last().form()["username"])
    }

    @Test
    fun aRefusedListingThrowsWithTheReason() = runBlocking {
        val error = assertThrows(ServerException::class.java) {
            runBlocking { provider { FAILED_40 }.libraryPlaylists() }
        }

        assertEquals(ServerCheck.Rejected(40, "Wrong username or password"), error.check)
    }

    @Test
    fun acceptedCredentialsSucceed() = runBlocking {
        assertTrue(provider().checkCredentials() is ServerCheck.Success)
    }

    @Test
    fun refusedCredentialsAreRejected() = runBlocking {
        val result = provider { FAILED_40 }.checkCredentials()

        assertEquals(ServerCheck.Rejected(40, "Wrong username or password"), result)
    }

    @Test
    fun passwordSignInSendsAHashNeverThePassword() = runBlocking {
        provider().checkCredentials()

        val request = requests.single()
        val form = request.form()
        assertEquals("me", form["u"])
        assertEquals(32, form["t"]?.length)
        assertEquals(16, form["s"]?.length)
        assertNull(form["apiKey"])
        assertFalse(form.entries().any { (_, values) -> "secret" in values })
        // The address stays free of the sign in
        assertEquals("https://music.example.com/rest/ping", request.url.toString())
    }

    @Test
    fun apiKeySignInSendsOnlyTheKey() = runBlocking {
        provider(FakeSettings(auth = OpenSubsonicAuth.API_KEY)).checkCredentials()

        val form = requests.single().form()
        assertEquals("key123", form["apiKey"])
        assertNull(form["u"])
        assertNull(form["t"])
        assertNull(form["s"])
    }

    @Test
    fun credentialsOfTheOtherMethodDoNotCount() = runBlocking {
        val settings = FakeSettings(auth = OpenSubsonicAuth.API_KEY, apiKey = "")

        assertEquals(ServerCheck.NotConfigured, provider(settings).checkCredentials())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun passwordSignInNeedsBothUsernameAndPassword() = runBlocking {
        val settings = FakeSettings(username = "")

        assertEquals(ServerCheck.NotConfigured, provider(settings).checkCredentials())
        assertTrue(requests.isEmpty())
    }

    private companion object {

        const val OK =
            """{"subsonic-response":{"status":"ok","version":"1.16.1","type":"navidrome","serverVersion":"0.55.0","openSubsonic":true}}"""

        const val USER_MAY_SHARE =
            """{"subsonic-response":{"status":"ok","version":"1.16.1","user":{"username":"me","shareRole":true}}}"""

        const val FAILED_40 =
            """{"subsonic-response":{"status":"failed","version":"1.16.1","type":"navidrome","serverVersion":"0.55.0","openSubsonic":true,"error":{"code":40,"message":"Wrong username or password"}}}"""
    }
}
