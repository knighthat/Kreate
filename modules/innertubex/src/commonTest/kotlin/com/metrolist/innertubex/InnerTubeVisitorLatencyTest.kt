package com.metrolist.innertubex

import com.metrolist.innertubex.models.YouTubeLocale
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InnerTubeVisitorLatencyTest {
    @Test
    fun callerHoldingThePrePublicationSnapshotReusesThePublishedVisitor() =
        runBlocking {
            val engine = MockEngine { respond(serviceWorkerResponse("published"), HttpStatusCode.OK) }
            val innerTube = InnerTube(HttpClient(engine))
            val before = innerTube.sessionSnapshot()
            assertEquals("published", innerTube.fetchFreshVisitorData(before))
            // Publication bumped the generation; the stale snapshot must still hit the cache.
            assertEquals("published", innerTube.fetchFreshVisitorData(before))
            assertEquals(1, engine.requestHistory.size)
            innerTube.close()
        }

    @Test
    fun failedBootstrapIsNotRepeatedImmediatelyUnlessForced() =
        runBlocking {
            val engine = MockEngine { respond("unavailable", HttpStatusCode.ServiceUnavailable) }
            val innerTube = InnerTube(HttpClient(engine), retryDelay = {})
            val session = innerTube.sessionSnapshot()
            assertNull(innerTube.fetchFreshVisitorData(session))
            val firstAttemptRequests = engine.requestHistory.size
            assertNull(innerTube.fetchFreshVisitorData(session))
            assertEquals(firstAttemptRequests, engine.requestHistory.size)
            assertNull(innerTube.fetchFreshVisitorData())
            assertEquals(firstAttemptRequests * 2, engine.requestHistory.size)
            innerTube.close()
        }

    @Test
    fun stalledServiceWorkerStillLeavesTimeForTheHomepage() =
        runBlocking {
            val engine =
                MockEngine { request ->
                    if (request.url.host == "www.youtube.com") CompletableDeferred<Unit>().await()
                    respond("""<script>ytcfg.set({"VISITOR_DATA":"homepage"})</script>""", HttpStatusCode.OK)
                }
            val innerTube = InnerTube(HttpClient(engine), retryDelay = {})
            assertEquals("homepage", withTimeout(8_000) { innerTube.fetchFreshVisitorData() })
            innerTube.close()
        }

    @Test
    fun staleSnapshotsCannotDisplaceTheCurrentVisitorFlight() =
        runBlocking {
            val started = Channel<String>(Channel.UNLIMITED)
            val releaseOld = CompletableDeferred<Unit>()
            val releaseCurrent = CompletableDeferred<Unit>()
            val engine =
                MockEngine { request ->
                    val language = request.headers["Accept-Language"].orEmpty()
                    started.send(language)
                    if (language.startsWith("en")) {
                        releaseOld.await()
                        respond(serviceWorkerResponse("old-visitor"))
                    } else {
                        releaseCurrent.await()
                        respond(serviceWorkerResponse("current-visitor"))
                    }
                }
            val client = HttpClient(engine)
            val innerTube = InnerTube(client)
            try {
                innerTube.locale = YouTubeLocale("US", "en")
                val oldSession = innerTube.sessionSnapshot()
                val oldFlight = async(start = CoroutineStart.UNDISPATCHED) { innerTube.fetchFreshVisitorData(oldSession) }
                withTimeout(2_000) { started.receive() }

                innerTube.locale = YouTubeLocale("PL", "pl")
                val currentSession = innerTube.sessionSnapshot()
                val currentFlight = async(start = CoroutineStart.UNDISPATCHED) { innerTube.fetchFreshVisitorData(currentSession) }
                withTimeout(2_000) { started.receive() }

                assertFailsWith<CancellationException> { innerTube.fetchFreshVisitorData(oldSession) }
                assertFailsWith<CancellationException> { innerTube.fetchFreshVisitorData(oldSession, forceRefresh = true) }
                val secondWaiter = async(start = CoroutineStart.UNDISPATCHED) { innerTube.fetchFreshVisitorData(currentSession) }
                releaseCurrent.complete(Unit)
                assertEquals("current-visitor", withTimeout(2_000) { currentFlight.await() })
                assertEquals("current-visitor", withTimeout(2_000) { secondWaiter.await() })
                releaseOld.complete(Unit)
                assertEquals("old-visitor", withTimeout(2_000) { oldFlight.await() })
                assertEquals("current-visitor", innerTube.visitorData)
                assertEquals(2, engine.requestHistory.size)
                assertTrue(started.tryReceive().isFailure)
            } finally {
                releaseOld.complete(Unit)
                releaseCurrent.complete(Unit)
                innerTube.close()
                client.close()
                started.close()
            }
        }

    private fun serviceWorkerResponse(visitorData: String): String {
        val visitorFields = MutableList<String?>(14) { null }.also { it[13] = visitorData }
        return visitorFields.joinToString(prefix = ")]}'\n\n[[\"yt.sw.adr\",null,[[[", postfix = "]]]]]") { value ->
            value?.let { "\"$it\"" } ?: "null"
        }
    }
}
