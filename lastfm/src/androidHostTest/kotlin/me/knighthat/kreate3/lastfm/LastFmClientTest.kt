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

package me.knighthat.kreate3.lastfm

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.forms.FormDataContent
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import okio.ByteString.Companion.encodeUtf8
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class LastFmClientTest {

    private val requests = mutableListOf<HttpRequestData>()

    private fun client(
        answer: String = "",
        status: HttpStatusCode = HttpStatusCode.OK,
    ): LastFmClient {
        val engine = MockEngine { request ->
            requests += request
            respond(answer, status)
        }
        return LastFmClient(HttpClient(engine), "key", "secret", "1.0", Duration.ZERO)
    }

    private val track = LastFmTrack(
        artist = "Neon Coast",
        title = "Aurora",
        album = "Tides",
        duration = 200.seconds,
        startedAt = Instant.fromEpochSeconds(1_700_000_000),
    )

    private fun form(request: HttpRequestData) = (request.body as FormDataContent).formData

    @Test
    fun theSignInPageCarriesTheKeyAndTheCallback() {
        assertEquals(
            "https://www.last.fm/api/auth/?api_key=key&cb=kreate3%3A%2F%2Flastfm%2Fcallback",
            client().authorizeUrl("kreate3://lastfm/callback"),
        )
    }

    @Test
    fun aTokenIsTradedForASessionWithASignedPost() = runBlocking {
        val client = client("""{"session":{"name":"coast","key":"abc","subscriber":0}}""")

        val result = client.session("token") as SessionResult.Signed

        assertEquals("coast", result.userName)
        assertEquals("abc", result.key)
        val request = requests.single()
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("https://ws.audioscrobbler.com/2.0/", request.url.toString())
        val signature = "api_keykeymethodauth.getSessiontokentokensecret".encodeUtf8().md5().hex()
        assertEquals(signature, form(request)["api_sig"])
        assertEquals("json", form(request)["format"])
    }

    @Test
    fun aRefusedTokenSaysWhy() = runBlocking {
        val client = client(
            """{"message":"Unauthorized Token - This token has not been issued","error":4}""",
            HttpStatusCode.Forbidden,
        )

        assertEquals(SessionResult.Refused(4), client.session("token"))
    }

    @Test
    fun scrobblesAreNumberedAndSignedInTheOrderOfTheirNames() = runBlocking {
        val client = client("""{"scrobbles":{"@attr":{"accepted":2,"ignored":0}}}""")

        assertEquals(
            LastFmResult.Accepted,
            client.scrobble("sk", listOf(track, track.copy(album = null, duration = null))),
        )
        val form = form(requests.single())
        assertEquals("Neon Coast", form["artist[1]"])
        assertEquals("1700000000", form["timestamp[0]"])
        assertEquals("200", form["duration[0]"])
        assertEquals(null, form["album[1]"])
        val signed = form.names().filter { it != "api_sig" && it != "format" }.sorted()
            .joinToString("") { it + form[it] }
        assertEquals((signed + "secret").encodeUtf8().md5().hex(), form["api_sig"])
    }

    @Test
    fun theSongPlayingNowCarriesNoTime() = runBlocking {
        val client = client("""{"nowplaying":{}}""")

        assertEquals(LastFmResult.Accepted, client.updateNowPlaying("sk", track))
        assertTrue(form(requests.single()).names().none { it.startsWith("timestamp") })
    }

    @Test
    fun eachErrorHasItsResult() = runBlocking {
        val results = mapOf(
            9 to LastFmResult.SessionRejected,
            6 to LastFmResult.Rejected,
            29 to LastFmResult.RateLimited,
            // A suspended API key says nothing against the songs, they are kept
            26 to LastFmResult.Refused(26),
        )
        for ((code, result) in results) {
            val client = client("""{"error":$code,"message":""}""", HttpStatusCode.Forbidden)

            assertEquals(result, client.scrobble("sk", listOf(track)))
        }
    }

    @Test
    fun aPageInLastFmsPlaceIsNotAccepted() = runBlocking {
        val client = client("<html>Sign in to the Wi-Fi</html>")

        assertEquals(LastFmResult.Refused(200), client.scrobble("sk", listOf(track)))
    }

    @Test(expected = IllegalArgumentException::class)
    fun fiftyOneSongsAreTooMany() = runBlocking {
        client().scrobble("sk", List(51) { track })
        Unit
    }
}
