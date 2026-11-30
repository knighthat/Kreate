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

package me.knighthat.kreate3.listenbrainz

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class ListenBrainzClientTest {

    private val requests = mutableListOf<HttpRequestData>()

    private fun client(
        answer: MockRequestHandleScope.() -> HttpResponseData,
    ): ListenBrainzClient {
        val engine = MockEngine { request ->
            requests += request
            answer()
        }
        // Retries like the app's client, which the requests turn off
        val http = HttpClient(engine) {
            install(HttpRequestRetry) {
                retryOnServerErrors(3)
                constantDelay(1)
            }
        }
        return ListenBrainzClient(http, "1.0", minInterval = Duration.ZERO)
    }

    private val listen = Listen(
        artist = "Neon Coast",
        track = "Aurora",
        release = "Tides",
        duration = 200.seconds,
        listenedAt = Instant.fromEpochSeconds(1_700_000_000),
    )

    private fun body(request: HttpRequestData) =
        Json.parseToJsonElement((request.body as TextContent).text)

    @Test
    fun aValidTokenSaysWhoseItIs() = runBlocking {
        val client = client { respond("""{"code":200,"valid":true,"user_name":"coast"}""") }

        assertEquals(TokenCheck.Valid("coast"), client.validateToken("abc-123"))
        val request = requests.single()
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("https://api.listenbrainz.org/1/validate-token", request.url.toString())
        assertEquals("Token abc-123", request.headers[HttpHeaders.Authorization])
        assertTrue(request.headers[HttpHeaders.UserAgent]!!.startsWith("Kreate/1.0 "))
    }

    @Test
    fun anUnknownTokenIsInvalid() = runBlocking {
        val client = client { respond("""{"code":200,"valid":false}""") }

        assertEquals(TokenCheck.Invalid, client.validateToken("abc"))
    }

    @Test
    fun textNoHeaderCanCarryIsInvalidWithoutAsking() = runBlocking {
        val client = client { respond("") }

        assertEquals(TokenCheck.Invalid, client.validateToken("two words"))
        assertEquals(TokenCheck.Invalid, client.validateToken(""))
        assertTrue(requests.isEmpty())
    }

    @Test
    fun aServerErrorSaysNothingAboutTheToken() = runBlocking {
        val client = client { respond("oops", HttpStatusCode.BadGateway) }

        assertEquals(TokenCheck.Refused(502), client.validateToken("abc"))
        assertEquals(1, requests.size)
    }

    @Test
    fun aSingleListenCarriesItsTimeAndDetails() = runBlocking {
        val client = client { respond("""{"status":"ok"}""") }

        assertEquals(SubmitResult.Accepted, client.submit("abc", ListenType.SINGLE, listOf(listen)))
        val expected = """
            {"listen_type":"single","payload":[{"listened_at":1700000000,"track_metadata":{
            "artist_name":"Neon Coast","track_name":"Aurora","release_name":"Tides",
            "additional_info":{"media_player":"Kreate","submission_client":"Kreate",
            "submission_client_version":"1.0","duration_ms":200000}}}]}
            """.trimIndent()
        assertEquals(Json.parseToJsonElement(expected), body(requests.single()))
    }

    @Test
    fun theSongPlayingNowCarriesNoTime() = runBlocking {
        val client = client { respond("""{"status":"ok"}""") }

        client.submit("abc", ListenType.PLAYING_NOW, listOf(listen))

        assertTrue("listened_at" !in (requests.single().body as TextContent).text)
    }

    @Test
    fun eachRefusalHasItsResult() = runBlocking {
        val answers = mapOf(
            HttpStatusCode.Unauthorized to SubmitResult.InvalidToken,
            HttpStatusCode.BadRequest to SubmitResult.Rejected,
            HttpStatusCode.InternalServerError to SubmitResult.Refused(500),
        )
        for ((status, result) in answers) {
            requests.clear()
            val client = client { respond("", status) }

            assertEquals(result, client.submit("abc", ListenType.SINGLE, listOf(listen)))
            assertEquals(1, requests.size)
        }
    }

    @Test
    fun anAccountWithoutAVerifiedEmailIsNotABadToken() = runBlocking {
        // As the server answered on 2026-11-30, for a token it calls valid
        val client = client {
            respond(
                """{"code":401,"error":"The listens were rejected because your MetaBrainz account does not have a verified email address."}""",
                HttpStatusCode.Unauthorized,
            )
        }

        assertEquals(
            SubmitResult.EmailNotVerified,
            client.submit("abc", ListenType.SINGLE, listOf(listen))
        )
    }

    @Test
    fun aPageInTheServersPlaceIsNotAccepted() = runBlocking {
        val client = client { respond("<html>Sign in to the Wi-Fi</html>") }

        assertEquals(
            SubmitResult.Refused(200),
            client.submit("abc", ListenType.SINGLE, listOf(listen))
        )
    }

    @Test
    fun noRequestIsMadeWhileTheServerAsksToBeLeftAlone() = runBlocking {
        val client = client {
            respond(
                "",
                HttpStatusCode.TooManyRequests,
                headersOf("X-RateLimit-Reset-In", "30"),
            )
        }

        repeat(2) {
            val result = client.submit("abc", ListenType.SINGLE, listOf(listen))
            assertTrue(result is SubmitResult.RateLimited)
        }
        assertEquals(1, requests.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun severalListensNeedAnImport() = runBlocking {
        client { respond("") }.submit("abc", ListenType.SINGLE, listOf(listen, listen))
        Unit
    }
}
