package com.metrolist.innertubex

import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CaptionsTest {
    @Test
    fun transcriptSkipsNegativeAndOverflowingTiming() =
        runBlocking {
            val timings =
                listOf(
                    "\"startOffsetMs\":-1,\"durationMs\":1",
                    "\"startOffsetMs\":1,\"durationMs\":-1",
                    "\"startOffsetMs\":${Long.MAX_VALUE},\"durationMs\":1",
                    "\"startOffsetMs\":${Long.MIN_VALUE},\"durationMs\":0",
                    "\"durationMs\":1",
                    "\"startOffsetMs\":${Long.MAX_VALUE},\"durationMs\":0",
                    "\"startOffsetMs\":0,\"durationMs\":${Long.MAX_VALUE}",
                    "\"startOffsetMs\":${Long.MAX_VALUE - 1},\"durationMs\":1",
                    "\"startOffsetMs\":0",
                )
            val cues =
                timings.joinToString(",") { timing ->
                    """{"transcriptCueRenderer":{"cue":{"simpleText":"cue"},$timing}}"""
                }
            val body =
                """{"actions":[{"updateEngagementPanelAction":{"content":{"transcriptRenderer":{"body":{ """ +
                    """"transcriptBodyRenderer":{"cueGroups":[{"transcriptCueGroupRenderer":{"cues":[$cues]}}]}}}}}}]}"""
            val client =
                HttpClient(MockEngine { respond(body, headers = headersOf(HttpHeaders.ContentType, "application/json")) }) {
                    install(ContentNegotiation) { json() }
                }
            val innerTube = InnerTube(client)
            try {
                assertEquals(
                    listOf(
                        TranscriptCue("cue", Long.MAX_VALUE, 0),
                        TranscriptCue("cue", 0, Long.MAX_VALUE),
                        TranscriptCue("cue", Long.MAX_VALUE - 1, 1),
                        TranscriptCue("cue", 0, 0),
                    ),
                    innerTube.transcriptCues(YouTubeClient.WEB, "video"),
                )
            } finally {
                innerTube.close()
                client.close()
            }
        }

    @Test
    fun captionTransportCancellationRemainsCancellation() =
        runBlocking {
            val engine = MockEngine { throw kotlinx.coroutines.CancellationException("Request cancelled") }
            val client = HttpClient(engine)
            try {
                assertFailsWith<kotlinx.coroutines.CancellationException> {
                    InnerTube(client).fetchCaptionText("https://www.youtube.com/api/timedtext?v=abcdefghijk")
                }
            } finally {
                client.close()
            }
            Unit
        }

    @Test
    fun captionTransportFailureDoesNotExposeUrl() =
        runBlocking {
            val engine =
                MockEngine { request ->
                    throw io.ktor.client.plugins
                        .HttpRequestTimeoutException(request)
                }
            val error =
                assertFailsWith<IllegalStateException> {
                    InnerTube(HttpClient(engine)).fetchCaptionText("https://www.youtube.com/api/timedtext?v=abcdefghijk")
                }
            assertEquals("Caption request failed", error.message)
            assertEquals(null, error.cause)
        }

    @Test
    fun captionFetchAcceptsOnlyBoundedApprovedEndpoints() {
        runBlocking {
            val engine =
                MockEngine { request ->
                    assertEquals("www.youtube.com", request.url.host)
                    respond("caption", HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, "7"))
                }
            val innerTube = InnerTube(HttpClient(engine))

            assertEquals("caption", innerTube.fetchCaptionText("https://www.youtube.com/api/timedtext?v=abcdefghijk"))
            assertFailsWith<IllegalArgumentException> {
                innerTube.fetchCaptionText("https://example.com/api/timedtext?v=abcdefghijk")
            }
            assertFailsWith<IllegalArgumentException> {
                innerTube.fetchCaptionText("https://www.youtube.com:8443/api/timedtext?v=abcdefghijk")
            }
        }
    }

    @Test
    fun captionFetchRejectsOversizedBody() {
        runBlocking {
            val innerTube =
                InnerTube(
                    HttpClient(
                        MockEngine {
                            respond("x", HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, (5 * 1024 * 1024).toString()))
                        },
                    ),
                )

            assertFailsWith<IllegalStateException> {
                innerTube.fetchCaptionText("https://www.youtube.com/api/timedtext?v=abcdefghijk")
            }
        }
    }

    @Test
    fun captionFetchDoesNotFollowRedirects() {
        runBlocking {
            var requests = 0
            val innerTube =
                InnerTube(
                    HttpClient(
                        MockEngine {
                            requests++
                            respond(
                                "",
                                HttpStatusCode.Found,
                                headersOf(HttpHeaders.Location, "https://example.com/api/timedtext"),
                            )
                        },
                    ),
                )

            assertFailsWith<InnerTubeHttpException> {
                innerTube.fetchCaptionText("https://www.youtube.com/api/timedtext?v=abcdefghijk")
            }
            assertEquals(1, requests)
        }
    }
}
