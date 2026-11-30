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

package me.knighthat.kreate3.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PatreonUpdatesTest {

    private val requests = mutableListOf<HttpRequestData>()

    private fun updates(status: HttpStatusCode, body: String): PatreonUpdates {
        val engine = MockEngine { request ->
            requests += request
            respond(body, status)
        }
        return PatreonUpdates(HttpClient(engine), "https://files.example")
    }

    private fun fails(status: HttpStatusCode, body: String): Throwable =
        assertThrows(Exception::class.java) {
            runBlocking { updates(status, body).latest("jwt", "stable") }
        }

    @Test
    fun latestReleaseAndItsLinks() = runBlocking {
        val release = updates(
            HttpStatusCode.OK,
            """
            {
              "tag": "v1.2.3",
              "title": "Kreate 1.2.3",
              "notes": "### Added\n- One",
              "files": ["kreate-universal.apk", "kreate-arm64.apk"],
              "download": { "url": "https://files.example/api/download?release=v1.2.3&exp=17&sig=ab" }
            }
            """,
        ).latest("jwt", "beta")!!

        assertEquals("v1.2.3", release.tag)
        assertEquals("### Added\n- One", release.notes)
        assertEquals(listOf("kreate-universal.apk", "kreate-arm64.apk"), release.files)
        val link = Url(release.linkTo("kreate-arm64.apk"))
        assertEquals("v1.2.3", link.parameters["release"])
        assertEquals("ab", link.parameters["sig"])
        assertEquals("kreate-arm64.apk", link.parameters["name"])
        assertEquals(
            "https://files.example/api/latest?channel=beta",
            requests.single().url.toString()
        )
        assertEquals("Bearer jwt", requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun noReleaseYet() = runBlocking {
        assertNull(
            updates(HttpStatusCode.NotFound, """{"error":"no_release"}""").latest(
                "jwt",
                "stable"
            )
        )
    }

    @Test
    fun refusalsAreToldApart() {
        assertTrue(
            fails(HttpStatusCode.Unauthorized, """{"error":"invalid_token"}""")
                    is PatreonTokenRefusedException
        )
        val tier = fails(
            HttpStatusCode.Forbidden,
            """{"error":"tier_too_low","patronStatus":"former_patron","message":"Ended"}""",
        )
        assertEquals(PatronStatus.FORMER_PATRON, (tier as PatreonTierException).patronStatus)
        // A path that isn't there isn't a missing release
        assertEquals(
            404,
            (fails(HttpStatusCode.NotFound, """{"error":"not_found"}""") as ApiException).status
        )
    }

    @Test
    fun withoutAnAddressNothingIsAsked() {
        val updates = PatreonUpdates(HttpClient(MockEngine { respond("") }), "")

        assertThrows(ApiUnavailableException::class.java) {
            runBlocking { updates.latest("jwt", "stable") }
        }
    }
}
