package com.metrolist.innertubex.cipher

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RestrictedHttpNegotiationTest {
    @Test
    fun isolatedFetchOffersGzipWithoutInheritingCredentials() =
        runBlocking {
            val engine =
                MockEngine { request ->
                    assertTrue(request.headers[HttpHeaders.AcceptEncoding].orEmpty().contains("gzip"))
                    assertNull(request.headers[HttpHeaders.Authorization])
                    assertNull(request.headers[HttpHeaders.Cookie])
                    respond("synthetic-player")
                }
            val client =
                HttpClient(engine) {
                    defaultRequest {
                        header(HttpHeaders.Authorization, "synthetic-authorization")
                        header(HttpHeaders.Cookie, "synthetic=cookie")
                    }
                }
            try {
                assertEquals("synthetic-player", client.getTextWithoutRedirects(Url(PLAYER_URL), 1024).body)
                assertEquals(1, engine.requestHistory.size)
            } finally {
                client.close()
                engine.close()
            }
        }

    private companion object {
        const val PLAYER_URL = "https://www.youtube.com/s/player/synthetic/base.js"
    }
}
