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
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.opensubsonic.CertificatePin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

class JellyfinClientTest {

    private class FakeSettings(
        override var enabled: Boolean = true,
        override var url: String = "https://media.example.com/jellyfin/",
        var saved: JellyfinSession? = JellyfinSession("user1", "token1"),
    ) : JellyfinSettings {

        override val allowSelfSigned = false
        override val pinnedCertificate: CertificatePin? = null

        override suspend fun session() = saved

        override fun pin(pin: CertificatePin?) = Unit
    }

    private val requests = mutableListOf<HttpRequestData>()

    private fun client(
        settings: JellyfinSettings = FakeSettings(),
        status: HttpStatusCode = HttpStatusCode.OK,
        answer: () -> String = { """{"Items":[],"TotalRecordCount":0}""" },
    ): JellyfinClient {
        val engine = MockEngine { request ->
            requests += request
            respond(answer(), status)
        }
        val http = HttpClient(engine)
        return JellyfinClient({ http }, Json, settings) { JellyfinDevice("Pixel \"6\"", "d1", "1.0") }
    }

    @Test
    fun nothingIsSentWhileDisabled() = runBlocking {
        val client = client(FakeSettings(enabled = false))

        assertNull(client.serverVersion())
        assertNull(client.signIn("me", "secret"))
        assertNull(client.items(JellyfinType.SONG))
        assertNull(client.albumArtists())
        assertNull(client.streamUrl("a"))
        assertNull(client.imageUrl("a"))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun theLibraryNeedsASignIn() = runBlocking {
        assertNull(client(FakeSettings(saved = null)).items(JellyfinType.SONG))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun signInSendsThePasswordInTheBodyAndKeepsTheToken() = runBlocking {
        val client = client(answer = { """{"AccessToken":"t","User":{"Id":"u"}}""" })

        val session = client.signIn("me", "sec\"ret")

        assertEquals(JellyfinSession("u", "t"), session)
        val request = requests.single()
        assertEquals(
            "https://media.example.com/jellyfin/Users/AuthenticateByName",
            request.url.toString(),
        )
        assertEquals(
            """{"Username":"me","Pw":"sec\"ret"}""",
            request.body.toByteArray().decodeToString(),
        )
        assertEquals(
            """MediaBrowser Client="Kreate", Device="Pixel 6", DeviceId="d1", Version="1.0"""",
            request.headers[HttpHeaders.Authorization],
        )
    }

    @Test
    fun theTokenTravelsInTheHeaderOnly() = runBlocking {
        client().items(JellyfinType.SONG, search = "a&b", limit = 5)

        val request = requests.single()
        assertTrue(request.headers[HttpHeaders.Authorization]!!.endsWith("""Token="token1""""))
        assertFalse("token1" in request.url.toString())
        assertEquals("a&b", request.url.parameters["SearchTerm"])
        assertEquals("Audio", request.url.parameters["IncludeItemTypes"])
        assertEquals("user1", request.url.parameters["userId"])
        assertEquals("5", request.url.parameters["Limit"])
    }

    @Test
    fun songsOfAnAlbumComeInItsOrder() = runBlocking {
        client().items(JellyfinType.SONG, albumId = "al")

        val url = requests.single().url
        assertEquals("al", url.parameters["ParentId"])
        assertEquals("ParentIndexNumber,IndexNumber,SortName", url.parameters["SortBy"])
    }

    @Test
    fun aSongIsAddedToAPlaylistWithNothingBack() = runBlocking {
        assertTrue(client(answer = { "" }).addToPlaylist("pl", "s1"))

        val request = requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("/jellyfin/Playlists/pl/Items", request.url.encodedPath)
        assertEquals("s1", request.url.parameters["ids"])
    }

    @Test
    fun aPlaylistIsMadeWithItsSongs() = runBlocking {
        val id = client(answer = { """{"Id":"new"}""" }).createPlaylist("Mix", listOf("s1"))

        assertEquals("new", id)
        assertEquals("/jellyfin/Playlists", requests.single().url.encodedPath)
    }

    @Test
    fun aRadioAsksForTheSongsInstantMix() = runBlocking {
        client().instantMix("379a", limit = 20)

        val url = requests.single().url
        assertEquals("/jellyfin/Items/379a/InstantMix", url.encodedPath)
        assertEquals("user1", url.parameters["userId"])
        assertEquals("20", url.parameters["Limit"])
    }

    @Test
    fun songsAreRead() = runBlocking {
        val page = client(answer = { SONGS }).items(JellyfinType.SONG)!!

        assertEquals(7, page.total)
        // The one without an id is left out
        val song = page.items.single()
        assertEquals("First Frost", song.name)
        assertEquals(80.seconds, song.duration)
        assertEquals(1, song.trackNumber)
        assertEquals("13a6", song.albumId)
        assertEquals(listOf(JellyfinCredit("71c2", "Mira Vale")), song.artists)
        assertEquals("2c6f", song.albumImageTag)
        assertNull(song.primaryImageTag)
        assertTrue(song.isFavorite)
        assertEquals(-6f, song.normalizationGain)
        assertEquals(JellyfinFile("flac", 132797, 1327971), song.file)
    }

    @Test
    fun failuresSayWhatHappened() {
        assertThrows(JellyfinException.Unauthorized::class.java) {
            runBlocking { client(status = HttpStatusCode.Unauthorized).items(JellyfinType.SONG) }
        }
        assertThrows(JellyfinException.Refused::class.java) {
            runBlocking { client(status = HttpStatusCode.NotFound).items(JellyfinType.SONG) }
        }
        assertThrows(JellyfinException.NotJellyfin::class.java) {
            runBlocking { client(answer = { "<html>" }).items(JellyfinType.SONG) }
        }
        assertThrows(JellyfinException.Unreachable::class.java) {
            runBlocking { client(answer = { throw IOException() }).serverVersion() }
        }
    }

    @Test
    fun anAddressThatCantBeReadIsAFailureNotACrash() {
        val client = client(FakeSettings(url = "http://media.example.com:8096st:8443"))

        assertThrows(JellyfinException.Unreachable::class.java) {
            runBlocking { client.signIn("me", "") }
        }
        assertTrue(requests.isEmpty())
    }

    @Test
    fun addressesForThePlayerAndCovers() = runBlocking {
        val client = client()

        val stream = Url(client.streamUrl("a/b")!!)
        assertEquals("/jellyfin/Audio/a%2Fb/stream", stream.encodedPath)
        assertEquals("token1", stream.parameters["ApiKey"])
        assertEquals(
            "https://media.example.com/jellyfin/Items/al/Images/Primary?tag=x&maxWidth=96&maxHeight=96",
            client.imageUrl("al", tag = "x", size = 96),
        )
        assertTrue(requests.isEmpty())
    }

    @Test
    fun songsBecomeModelsWithTheirAlbumsPicture() = runBlocking {
        val provider = JellyfinProvider(client(answer = { SONGS }), FakeSettings())

        val found = provider.findSongs()

        val remote = found.items.single()
        assertEquals(7, found.total)
        assertEquals(Origin.JELLYFIN, remote.song.origin)
        assertEquals("13a6", remote.song.albumId)
        assertEquals(
            "https://media.example.com/jellyfin/Items/13a6/Images/Primary?tag=2c6f",
            remote.song.thumbnail.toString(),
        )
        assertEquals(listOf("71c2"), remote.artists.map { it.id })
    }

    @Test
    fun onlyPicturesOfTheServerAreRecognised() {
        val client = client()

        assertTrue(client.isImageUrl("https://media.example.com/jellyfin/Items/a/Images/Primary"))
        assertFalse(client.isImageUrl("https://other.example.com/jellyfin/Items/a/Images/Primary"))
        assertFalse(client.isImageUrl("https://media.example.com/jellyfin/Audio/a/stream"))
    }

    @Test
    fun aSessionDoesNotPrintItsToken() {
        assertFalse("secret" in JellyfinSession("u", "secret").toString())
    }

    private companion object {
        const val SONGS = """{"Items":[
            {"Name":"First Frost","Id":"379a","Type":"Audio","RunTimeTicks":800000000,
             "IndexNumber":1,"ProductionYear":2023,"AlbumId":"13a6","Album":"Glass Orchard",
             "AlbumPrimaryImageTag":"2c6f","ImageTags":{},"NormalizationGain":-6,
             "UserData":{"IsFavorite":true},
             "ArtistItems":[{"Id":"71c2","Name":"Mira Vale"}],
             "MediaSources":[{"Container":"flac","Bitrate":132797,"Size":1327971}]},
            {"Name":"No id"}
        ],"TotalRecordCount":7}"""
    }
}
