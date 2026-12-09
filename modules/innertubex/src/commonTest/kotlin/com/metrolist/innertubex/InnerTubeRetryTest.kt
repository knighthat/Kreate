package com.metrolist.innertubex

import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.retry
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.util.putAll
import kotlinx.coroutines.runBlocking
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class InnerTubeRetryTest {
    @Test
    fun retriesTransientHttpStatuses() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        if (requests < 3) {
                            respond("{}", HttpStatusCode.ServiceUnavailable, JSON_HEADERS)
                        } else {
                            respond("{}", HttpStatusCode.OK, JSON_HEADERS)
                        }
                    },
                ) {
                    expectSuccess = true
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            val response = InnerTube(client, retryDelay = {}).browse(YouTubeClient.WEB_REMIX, browseId = "test")

            assertEquals(HttpStatusCode.OK, response.status)
            assertEquals(3, requests)
            client.close()
        }

    @Test
    fun doesNotRetryPermanentHttpStatuses() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("{}", HttpStatusCode.Unauthorized, JSON_HEADERS)
                    },
                ) {
                    expectSuccess = true
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            val error =
                assertFailsWith<InnerTubeHttpException> {
                    InnerTube(client, retryDelay = {}).browse(YouTubeClient.WEB_REMIX, browseId = "test")
                }

            assertEquals(HttpStatusCode.Unauthorized, error.status)
            assertEquals(1, requests)
            client.close()
        }

    @Test
    fun rateLimitIsRetriedOnlyWithShortRetryAfter() =
        runBlocking {
            var requests = 0
            val delays = mutableListOf<kotlin.time.Duration>()
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        when (requests) {
                            1 -> respond("{}", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.RetryAfter, "2"))
                            else -> respond("{}", HttpStatusCode.TooManyRequests, JSON_HEADERS)
                        }
                    },
                ) {
                    expectSuccess = true
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            assertFailsWith<InnerTubeHttpException> {
                InnerTube(client, retryDelay = { delays += it }).browse(YouTubeClient.WEB_REMIX, browseId = "test")
            }

            assertEquals(2, requests)
            assertEquals(listOf(kotlin.time.Duration.parse("2s")), delays)
            client.close()
        }

    @Test
    fun serviceUnavailableHonorsRetryAfterOnBufferedAndStreamingReads() =
        runBlocking {
            for (streaming in listOf(false, true)) {
                val delays = mutableListOf<Duration>()
                val engine =
                    MockEngine {
                        if (delays.isEmpty()) {
                            respond("{}", HttpStatusCode.ServiceUnavailable, headersOf(HttpHeaders.RetryAfter, "2"))
                        } else {
                            respond("{}", HttpStatusCode.OK, JSON_HEADERS)
                        }
                    }
                val client = HttpClient(engine)
                val innerTube = InnerTube(client, retryDelay = { delays += it })
                try {
                    if (streaming) {
                        innerTube.getTranscriptText(YouTubeClient.WEB, "video", 1024)
                    } else {
                        innerTube.browse(YouTubeClient.WEB_REMIX)
                    }
                    assertEquals(2, engine.requestHistory.size)
                    assertEquals(listOf(2.seconds), delays)
                } finally {
                    innerTube.close()
                    client.close()
                }
            }
        }

    @Test
    fun excessiveServiceBackoffIsNeverRetriedEarly() =
        runBlocking {
            for (streaming in listOf(false, true)) {
                for (backoff in listOf("6", "9223372036854775807", "999999999999999999999999", "Fri, 31 Dec 2099 23:59:59 GMT")) {
                    val engine = MockEngine { respond("{}", HttpStatusCode.ServiceUnavailable, headersOf(HttpHeaders.RetryAfter, backoff)) }
                    val client = HttpClient(engine)
                    val innerTube = InnerTube(client, retryDelay = { error("Server backoff must not be shortened") })
                    try {
                        val failure =
                            assertFailsWith<InnerTubeHttpException> {
                                if (streaming) {
                                    innerTube.getTranscriptText(YouTubeClient.WEB, "video", 1024)
                                } else {
                                    innerTube.browse(YouTubeClient.WEB_REMIX)
                                }
                            }
                        assertEquals(HttpStatusCode.ServiceUnavailable, failure.status)
                        assertEquals(1, engine.requestHistory.size)
                    } finally {
                        innerTube.close()
                        client.close()
                    }
                }
            }
        }

    @Test
    fun inheritedRetryPluginCannotRepeatAccountMutations() =
        runBlocking {
            for (transportFailure in listOf(false, true)) {
                var requests = 0
                val engine =
                    MockEngine {
                        requests++
                        if (transportFailure) throw IOException("synthetic connection failure")
                        respond("{}", HttpStatusCode.ServiceUnavailable, JSON_HEADERS)
                    }
                val client =
                    HttpClient(engine) {
                        install(ContentNegotiation) { json() }
                        install(HttpRequestRetry) {
                            retryOnExceptionOrServerErrors(maxRetries = 2)
                            delay { }
                        }
                        defaultRequest {
                            attributes.putAll(
                                HttpRequestBuilder().apply { retry { retryOnExceptionOrServerErrors(maxRetries = 2) } }.attributes,
                            )
                        }
                    }
                val innerTube = InnerTube(client).also { it.cookie = "SAPISID=library-session" }
                try {
                    if (transportFailure) {
                        assertFailsWith<IOException> { innerTube.likeVideo(YouTubeClient.WEB_REMIX, "video") }
                    } else {
                        assertEquals(HttpStatusCode.ServiceUnavailable, innerTube.likeVideo(YouTubeClient.WEB_REMIX, "video").status)
                    }
                    assertEquals(1, requests)
                    innerTube.close()
                    if (transportFailure) {
                        assertFailsWith<IOException> { client.get("https://example.test/host") }
                    } else {
                        client.get("https://example.test/host")
                    }
                    assertEquals(4, requests)
                } finally {
                    innerTube.close()
                    client.close()
                }
            }
        }

    @Test
    fun inheritedRetryPluginCannotExceedPlayerAttemptBudget() =
        runBlocking {
            for (streaming in listOf(false, true)) {
                val engine = MockEngine { respond("{}", HttpStatusCode.ServiceUnavailable, JSON_HEADERS) }
                val client =
                    HttpClient(engine) {
                        install(ContentNegotiation) { json() }
                        install(HttpRequestRetry) {
                            retryOnServerErrors(maxRetries = 2)
                            delay { }
                        }
                        defaultRequest {
                            attributes.putAll(
                                HttpRequestBuilder().apply { retry { retryOnServerErrors(maxRetries = 2) } }.attributes,
                            )
                        }
                    }
                val innerTube = InnerTube(client).also { it.cookie = "SAPISID=library-session" }
                try {
                    assertFailsWith<InnerTubeHttpException> {
                        if (streaming) {
                            innerTube.playerTextWithSessionBound(
                                YouTubeClient.WEB_REMIX,
                                "video",
                                null,
                                null,
                                innerTube.sessionSnapshot(),
                                null,
                                1024,
                            )
                        } else {
                            innerTube.playerWithSessionBound(
                                YouTubeClient.WEB_REMIX,
                                "video",
                                null,
                                null,
                                null,
                                null,
                                innerTube.sessionSnapshot(),
                                null,
                                retryTransientFailures = false,
                            )
                        }
                    }
                    assertEquals(1, engine.requestHistory.size)
                } finally {
                    innerTube.close()
                    client.close()
                }
            }
        }

    @Test
    fun neverRetriesMutations() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("{}", HttpStatusCode.ServiceUnavailable, JSON_HEADERS)
                    },
                ) {
                    expectSuccess = true
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            val response = InnerTube(client, retryDelay = {}).likeVideo(YouTubeClient.WEB_REMIX, "video")

            assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
            assertEquals(1, requests)
            client.close()
        }

    @Test
    fun neverRetriesMutationTransportFailures() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        error("connection closed after dispatch")
                    },
                ) {
                    expectSuccess = true
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            assertFailsWith<IllegalStateException> {
                InnerTube(client, retryDelay = {}).likeVideo(YouTubeClient.WEB_REMIX, "video")
            }
            assertEquals(1, requests)
            client.close()
        }

    @Test
    fun doesNotRetryDeterministicFailures() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        throw IllegalArgumentException("invalid request")
                    },
                ) { install(ContentNegotiation) { json() } }
            assertFailsWith<IllegalArgumentException> { InnerTube(client, retryDelay = {}).browse(YouTubeClient.WEB) }
            assertEquals(1, requests)
            client.close()
        }

    @Test
    fun retriesTransientTransportFailures() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        if (requests == 1) {
                            throw io.ktor.utils.io.errors
                                .IOException("connection interrupted")
                        }
                        respond("{}", HttpStatusCode.OK, JSON_HEADERS)
                    },
                ) { install(ContentNegotiation) { json() } }
            assertEquals(HttpStatusCode.OK, InnerTube(client, retryDelay = {}).browse(YouTubeClient.WEB).status)
            assertEquals(2, requests)
            client.close()
        }

    @Test
    fun permanentFailureAfterRetryIsNotLoggedAsSuccess() =
        runBlocking {
            var requests = 0
            val messages = mutableListOf<String>()
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("{}", if (requests == 1) HttpStatusCode.ServiceUnavailable else HttpStatusCode.Forbidden, JSON_HEADERS)
                    },
                ) {
                    expectSuccess = true
                    install(ContentNegotiation) { json() }
                }
            val innerTube = InnerTube(client, retryDelay = {}, logger = InnerTubeLogger { messages += it.message })
            assertFailsWith<InnerTubeHttpException> { innerTube.browse(YouTubeClient.WEB) }
            assertEquals(2, requests)
            assertTrue(messages.none { "succeeded" in it })
            client.close()
        }

    private companion object {
        val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")
    }
}
