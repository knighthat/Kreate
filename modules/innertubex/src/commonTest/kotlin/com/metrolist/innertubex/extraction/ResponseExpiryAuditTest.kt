package com.metrolist.innertubex.extraction

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy
import com.metrolist.innertubex.extraction.strategy.ClientSelectionRequest
import com.metrolist.innertubex.extraction.strategy.ClientSelectionResult
import com.metrolist.innertubex.extraction.strategy.SelectedClient
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.PlayerResponse.StreamingData.Format
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class ResponseExpiryAuditTest {
    @Test
    fun relativeLifetimeStartsAtResponseReceiptBeforeCipherWork() =
        runBlocking {
            for ((absolute, expected) in listOf(null to 1060L, 1050L to 1050L)) {
                withDelayedCipher(lifetimeSeconds = 60, absoluteExpiry = absolute) { extractor ->
                    val stream = assertNotNull(extractor.extract("video", ContentHints(playbackClientOverrideId = "VISIONOS")))
                    assertEquals(Instant.fromEpochSeconds(expected), stream.expiresAt)
                }
            }
        }

    @Test
    fun lifetimeConsumedDuringCipherWorkCannotBecomeANewLifetime() =
        runBlocking {
            withDelayedCipher(lifetimeSeconds = 5) { extractor ->
                assertFailsWith<StreamResolveException> {
                    extractor.extract("video", ContentHints(playbackClientOverrideId = "VISIONOS"))
                }
            }
        }

    private suspend fun withDelayedCipher(
        lifetimeSeconds: Int,
        absoluteExpiry: Long? = null,
        check: suspend (InnerTubeExtractor) -> Unit,
    ) {
        var clock = Instant.fromEpochSeconds(1000)
        val engine =
            MockEngine {
                respond(
                    """{"playabilityStatus":{"status":"OK"},"streamingData":{"expiresInSeconds":$lifetimeSeconds,"adaptiveFormats":[{"itag":140,"signatureCipher":"synthetic-cipher","mimeType":"audio/mp4","bitrate":128000,"contentLength":100}]}}""",
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        val http = HttpClient(engine)
        val tube = InnerTube(http, retryDelay = {}).also { it.visitorData = "fixture-visitor" }
        val parser =
            object : YtConfigParser {
                override suspend fun fetchConfig(
                    videoId: String,
                    useLoginCookies: Boolean,
                ) = PlayerConfig("https://www.youtube.com/s/player/synthetic/base.js", 123, null, null)
            }
        val cipher =
            object : ExtractionCipherService {
                override suspend fun initialize() = Unit

                override suspend fun preloadPlayerCode(playerUrl: String) = Unit

                override suspend fun prewarmEjs() = Unit

                override suspend fun processFormats(
                    playerUrl: String,
                    formats: List<Format>,
                ): List<Format> {
                    clock += 10.seconds
                    val suffix = absoluteExpiry?.let { "?expire=$it" }.orEmpty()
                    return formats.map { it.copy(url = "https://r.googlevideo.com/videoplayback$suffix") }
                }
            }
        val director = PlayerClientDirector(tube, DIRECT_CLIENT, UnavailableTokenProvider, now = { clock })
        val bootstrapScope = CoroutineScope(SupervisorJob())
        val extractor = InnerTubeExtractor(parser, director, cipher, tube, now = { clock }, bootstrapWriteScope = bootstrapScope)
        try {
            check(extractor)
        } finally {
            bootstrapScope.cancel()
            tube.close()
            http.close()
            engine.close()
        }
    }

    private companion object {
        val DIRECT_CLIENT =
            object : ClientFallbackStrategy {
                override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS)

                override fun selectClients(request: ClientSelectionRequest) =
                    ClientSelectionResult(resolveClients(request.hints).map(::SelectedClient))
            }
    }
}
