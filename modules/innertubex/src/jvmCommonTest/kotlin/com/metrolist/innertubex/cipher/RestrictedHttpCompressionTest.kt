package com.metrolist.innertubex.cipher

import com.metrolist.innertubex.ResponseTooLargeException
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Ktor delegates Darwin decoding to its engine; MockEngine only decompresses through the JVM plugin.
class RestrictedHttpCompressionTest {
    @Test
    fun isolatedFetchNegotiatesGzipWithoutInheritingCredentials() =
        runBlocking {
            val engine =
                MockEngine { request ->
                    assertTrue(request.headers[HttpHeaders.AcceptEncoding].orEmpty().contains("gzip"))
                    assertNull(request.headers[HttpHeaders.Authorization])
                    assertNull(request.headers[HttpHeaders.Cookie])
                    respond(
                        GZIP_4096_X,
                        headers =
                            headersOf(
                                HttpHeaders.ContentEncoding to listOf("gzip"),
                                HttpHeaders.ContentLength to listOf(GZIP_4096_X.size.toString()),
                            ),
                    )
                }
            val client =
                HttpClient(engine) {
                    defaultRequest {
                        header(HttpHeaders.Authorization, "synthetic-authorization")
                        header(HttpHeaders.Cookie, "synthetic=cookie")
                    }
                }
            try {
                val response = client.getTextWithoutRedirects(Url(PLAYER_URL), 8192)
                assertEquals("x".repeat(4096), response.body)
                assertEquals(1, engine.requestHistory.size)
            } finally {
                client.close()
                engine.close()
            }
        }

    @Test
    fun decodedBodyStillObeysTheByteLimit() =
        runBlocking<Unit> {
            val engine =
                MockEngine {
                    respond(
                        GZIP_4096_X,
                        headers =
                            headersOf(
                                HttpHeaders.ContentEncoding to listOf("gzip"),
                                HttpHeaders.ContentLength to listOf(GZIP_4096_X.size.toString()),
                            ),
                    )
                }
            val client = HttpClient(engine)
            try {
                assertFailsWith<ResponseTooLargeException> {
                    client.getTextWithoutRedirects(Url(PLAYER_URL), 1024)
                }
            } finally {
                client.close()
                engine.close()
            }
        }

    private companion object {
        const val PLAYER_URL = "https://www.youtube.com/s/player/synthetic/base.js"
        val GZIP_4096_X =
            byteArrayOf(
                31,
                -117,
                8,
                0,
                0,
                0,
                0,
                0,
                2,
                -1,
                -19,
                -63,
                1,
                13,
                0,
                0,
                0,
                -62,
                -96,
                -38,
                -113,
                111,
                15,
                7,
                20,
                0,
                0,
                0,
                -16,
                110,
                -63,
                119,
                16,
                62,
                0,
                16,
                0,
                0,
            )
    }
}
