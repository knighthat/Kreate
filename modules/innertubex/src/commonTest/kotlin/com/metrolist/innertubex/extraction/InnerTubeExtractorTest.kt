package com.metrolist.innertubex.extraction

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.strategy.ClientFailureKind
import com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy
import com.metrolist.innertubex.extraction.strategy.ClientHealthMonitor
import com.metrolist.innertubex.extraction.strategy.ClientHealthScope
import com.metrolist.innertubex.extraction.strategy.ClientSelectionRequest
import com.metrolist.innertubex.extraction.strategy.ClientSelectionResult
import com.metrolist.innertubex.extraction.strategy.ContentAwareFallbackStrategy
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.innertubex.extraction.strategy.PlaybackTransport
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import com.metrolist.innertubex.extraction.strategy.SelectedClient
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.response.PlayerResponse
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

class InnerTubeExtractorTest {
    @Test
    fun failedCipherInitializationLeavesConfigAndTokenWarmupsRunning() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val tube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=fixture"
                    it.visitorData = "visitor"
                }
            val tokenStarted = CompletableDeferred<Unit>()
            val publicStarted = CompletableDeferred<Unit>()
            val authenticatedStarted = CompletableDeferred<Unit>()
            var completedConfigs = 0
            var tokenCompleted = false
            var ejsWarmups = 0
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        (if (useLoginCookies) authenticatedStarted else publicStarted).complete(Unit)
                        delay(50)
                        completedConfigs++
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? {
                        tokenStarted.complete(Unit)
                        delay(50)
                        tokenCompleted = true
                        return null
                    }
                }
            val cipher =
                object : ExtractionCipherService by AudioOnlyCipherService {
                    override suspend fun initialize() {
                        tokenStarted.await()
                        publicStarted.await()
                        authenticatedStarted.await()
                        error("Fixture initialization failure")
                    }

                    override suspend fun prewarmEjs() {
                        ejsWarmups++
                    }

                    override suspend fun preloadPlayerCode(playerUrl: String) = error("Initialization failed")
                }
            try {
                val extractor =
                    InnerTubeExtractor(
                        parser,
                        PlayerClientDirector(tube, DirectFallback, provider),
                        cipher,
                        tube,
                        tokenProvider = provider,
                    )
                withTimeout(2_000) { extractor.prewarm() }
                assertEquals(2, completedConfigs)
                assertTrue(tokenCompleted)
                assertEquals(1, ejsWarmups)
            } finally {
                client.close()
            }
        }

    @Test
    fun cipherInitializationCancellationStillCancelsPrewarm() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val cipher =
                object : ExtractionCipherService by AudioOnlyCipherService {
                    override suspend fun initialize(): Unit = throw CancellationException("Fixture cancellation")

                    override suspend fun prewarmEjs() = error("Cancellation must propagate")
                }
            try {
                assertFailsWith<CancellationException> {
                    makeExtractor(client, InnerTube(client, retryDelay = {}), CountingParser(), cipherService = cipher).prewarm()
                }
            } finally {
                client.close()
            }
            Unit
        }

    @Test
    fun prewarmPropagatesPlayerWarmupCancellationAndSessionChanges() =
        runBlocking {
            for (changeSession in listOf(false, true)) {
                val client = jsonClient(DIRECT_RESPONSE)
                val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=fixture" }
                val cipher =
                    object : ExtractionCipherService by NTransformCipherService {
                        override suspend fun preloadPlayerCode(playerUrl: String) {
                            if (changeSession) {
                                innerTube.cookie = "SAPISID=replacement"
                            } else {
                                throw CancellationException("Fixture warmup cancellation")
                            }
                        }
                    }
                try {
                    assertFailsWith<CancellationException> {
                        makeExtractor(client, innerTube, CountingParser(), cipherService = cipher).prewarm()
                    }
                } finally {
                    client.close()
                }
            }
        }

    @Test
    fun nativeVideoNeedingNTransformFetchesWatchConfigAndReusesResponse() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            SABR_RESPONSE.replace("?sabr=1", "?n=source&sabr=1"),
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
            val parser = CountingParser()
            try {
                val stream =
                    assertNotNull(
                        makeExtractor(client, innerTube, parser, ContentAwareFallbackStrategy(), NTransformCipherService)
                            .extract("video", ContentHints(wantVideo = true)),
                    )
                assertTrue(checkNotNull(stream.sabrBootstrap).serverAbrStreamingUrl.contains("n=solved"))
                assertEquals(1, parser.calls)
                assertEquals(1, requests)
            } finally {
                client.close()
            }
        }

    @Test
    fun unusedCipherPreparationDoesNotDelayOrFailDirectPlayback() =
        runBlocking {
            for (failPreparation in listOf(false, true)) {
                val started = CompletableDeferred<Unit>()
                val finished = CompletableDeferred<Unit>()
                val cipher =
                    object : ExtractionCipherService {
                        override suspend fun initialize() {}

                        override suspend fun prewarmEjs() {}

                        override suspend fun preloadPlayerCode(playerUrl: String) {
                            started.complete(Unit)
                            try {
                                if (failPreparation) error("Fixture preparation failure")
                                awaitCancellation()
                            } finally {
                                finished.complete(Unit)
                            }
                        }

                        override suspend fun processFormats(
                            playerUrl: String,
                            formats: List<PlayerResponse.StreamingData.Format>,
                        ): List<PlayerResponse.StreamingData.Format> = error("Direct playback needs no cipher")
                    }
                val client =
                    HttpClient(
                        MockEngine {
                            started.await()
                            respond(DIRECT_RESPONSE, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                        },
                    ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
                val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=fixture" }
                try {
                    withTimeout(2_000) {
                        assertNotNull(
                            makeExtractor(client, innerTube, CountingParser(), WebRemixFallback, cipher)
                                .extract("video", ContentHints(isUploaded = true)),
                        )
                        finished.await()
                    }
                } finally {
                    client.close()
                }
            }
        }

    @Test
    fun visitorPublicationDuringCipherKeepsCapturedUploadHeaders() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE.replace("?expire=", "?n=source&expire="))
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=original" }
            val initial = innerTube.sessionSnapshot()
            val cipher =
                object : ExtractionCipherService {
                    override suspend fun initialize() {}

                    override suspend fun preloadPlayerCode(playerUrl: String) {}

                    override suspend fun prewarmEjs() {}

                    override suspend fun processFormats(
                        playerUrl: String,
                        formats: List<PlayerResponse.StreamingData.Format>,
                    ): List<PlayerResponse.StreamingData.Format> {
                        innerTube.visitorData = "published-visitor"
                        return formats.map { it.copy(url = it.url?.replace("n=source", "n=solved")) }
                    }
                }
            try {
                val stream =
                    makeExtractor(client, innerTube, CountingParser(), WebRemixFallback, cipher)
                        .extract("video", ContentHints(isUploaded = true))
                assertEquals(initial.cookie, checkNotNull(stream).headers["Cookie"])
                assertEquals(initial.locale.acceptLanguageHeader(), stream.headers["Accept-Language"])
            } finally {
                client.close()
            }
        }

    @Test
    fun unusableUntokenizedProfileCanRetryWithToken() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            if (requests == 1) DIRECT_RESPONSE.replace("/videoplayback", "/invalid") else DIRECT_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            val innerTube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=session"
                    it.visitorData = "visitor"
                }
            var tokens = 0
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        tokens++
                        return PoTokenResult("player", "stream", visitorData)
                    }
                }
            try {
                val extractor =
                    InnerTubeExtractor(
                        CountingParser(),
                        PlayerClientDirector(innerTube, WebRemixFallback, provider),
                        AudioOnlyCipherService,
                        innerTube,
                    )
                val stream = extractor.extract("video", ContentHints(isUploaded = true))
                assertTrue(checkNotNull(stream).profileId.endsWith("_po"))
                assertEquals(1, tokens)
                assertEquals(2, requests)
            } finally {
                client.close()
            }
        }

    @Test
    fun accountOrLocaleChangeDuringCipherCancelsOrdinaryUploadExtraction() =
        runBlocking {
            for (changeCookie in listOf(true, false)) {
                val client = jsonClient(DIRECT_RESPONSE.replace("?expire=", "?n=source&expire="))
                val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=original" }
                val cipher =
                    object : ExtractionCipherService {
                        override suspend fun initialize() {}

                        override suspend fun preloadPlayerCode(playerUrl: String) {}

                        override suspend fun prewarmEjs() {}

                        override suspend fun processFormats(
                            playerUrl: String,
                            formats: List<PlayerResponse.StreamingData.Format>,
                        ): List<PlayerResponse.StreamingData.Format> {
                            if (changeCookie) {
                                innerTube.cookie = "SAPISID=replacement"
                            } else {
                                innerTube.locale = innerTube.locale.copy(hl = innerTube.locale.hl + "-x")
                            }
                            return formats.map { it.copy(url = it.url?.replace("n=source", "n=solved")) }
                        }
                    }
                try {
                    assertFailsWith<CancellationException> {
                        makeExtractor(client, innerTube, CountingParser(), WebRemixFallback, cipher)
                            .extract("video", ContentHints(isUploaded = true))
                    }
                } finally {
                    client.close()
                }
            }
        }

    @Test
    fun accountChangeDuringGvsOnlyMintCancelsReusedResponse() =
        runBlocking {
            var playerRequests = 0
            val client =
                HttpClient(
                    MockEngine {
                        playerRequests++
                        respond(DIRECT_RESPONSE, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            val innerTube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=original"
                    it.visitorData = "visitor"
                }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))
            val fallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                    override fun selectClients(request: ClientSelectionRequest) =
                        ClientSelectionResult(listOf(SelectedClient(manifest.client, manifest)))
                }
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        innerTube.cookie = "SAPISID=replacement"
                        return PoTokenResult("", "stream", visitorData)
                    }
                }
            try {
                val extractor =
                    InnerTubeExtractor(
                        CountingParser(),
                        PlayerClientDirector(innerTube, fallback, provider),
                        AudioOnlyCipherService,
                        innerTube,
                    )
                assertFailsWith<CancellationException> { extractor.extract("video", ContentHints(isUploaded = true)) }
                // The mint can win the race and cancel extraction before the player request.
                assertTrue(playerRequests <= 1)
            } finally {
                client.close()
            }
        }

    @Test
    fun authenticatedCacheInvalidatesCookieChangesButKeepsVisitorChanges() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=original" }
            val parser = CountingParser()
            val extractor = makeExtractor(client, innerTube, parser, WebRemixFallback, AudioOnlyCipherService)
            try {
                assertNotNull(extractor.extract("video", ContentHints(isUploaded = true)))
                innerTube.visitorData = "new-visitor"
                assertNotNull(extractor.extract("video", ContentHints(isUploaded = true)))
                assertEquals(1, parser.calls)
                innerTube.cookie = "SAPISID=replacement"
                assertNotNull(extractor.extract("video", ContentHints(isUploaded = true)))
                assertEquals(2, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun prewarmStartsKnownVisitorTokenAndBothConfigsConcurrently() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=session"
                    it.visitorData = "visitor"
                }
            val tokenStarted = CompletableDeferred<Unit>()
            val anonymousStarted = CompletableDeferred<Unit>()
            val authenticatedStarted = CompletableDeferred<Unit>()
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        tokenStarted.complete(Unit)
                        anonymousStarted.await()
                        authenticatedStarted.await()
                        return PoTokenResult("", "stream", visitorData)
                    }
                }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        (if (useLoginCookies) authenticatedStarted else anonymousStarted).complete(Unit)
                        tokenStarted.await()
                        (if (useLoginCookies) anonymousStarted else authenticatedStarted).await()
                        return PlayerConfig("", 123, null, null)
                    }
                }
            try {
                val extractor =
                    InnerTubeExtractor(
                        parser,
                        PlayerClientDirector(innerTube, DirectFallback, provider),
                        AudioOnlyCipherService,
                        innerTube,
                        tokenProvider = provider,
                    )
                withTimeout(2_000) { extractor.prewarm() }
                assertTrue(tokenStarted.isCompleted && anonymousStarted.isCompleted && authenticatedStarted.isCompleted)
            } finally {
                client.close()
            }
        }

    @Test
    fun restoredPlayerBootstrapSkipsTheWatchPageAndFreshConfigsArePersisted() =
        runBlocking {
            val playerUrl = "https://www.youtube.com/s/player/abcdef12/player_ias.vflset/en_US/base.js"
            for (restored in listOf(true, false)) {
                val client = jsonClient(DIRECT_RESPONSE)
                val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
                var watchPageFetches = 0
                val parser =
                    object : YtConfigParser {
                        override suspend fun fetchConfig(
                            videoId: String,
                            useLoginCookies: Boolean,
                        ): PlayerConfig {
                            watchPageFetches++
                            return PlayerConfig(playerUrl, 123, "page-visitor", "1.20260101")
                        }
                    }
                val stored =
                    PlayerBootstrapSnapshot(
                        playerUrl = playerUrl,
                        signatureTimestamp = 456,
                        hl = innerTube.locale.hl,
                        gl = innerTube.locale.gl,
                        savedAtMs = Clock.System.now().toEpochMilliseconds(),
                    ).encode().takeIf { restored }
                val written = CompletableDeferred<String>()
                val extractor = makeExtractor(client, innerTube, parser, cipherService = AudioOnlyCipherService)
                try {
                    extractor.setPlayerBootstrapCache({ stored }) { written.complete(it) }
                    assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
                    if (restored) {
                        assertEquals(0, watchPageFetches)
                    } else {
                        assertEquals(1, watchPageFetches)
                        val persisted = withTimeout(2_000) { written.await() }
                        assertTrue(playerUrl in persisted)
                        // Only public bootstrap fields are stored, never the page's visitor data.
                        assertFalse("page-visitor" in persisted)
                    }
                } finally {
                    client.close()
                }
            }
        }

    @Test
    fun authenticatedConfigFetchDoesNotBlockAnonymousCacheHit() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {})
            val authenticatedStarted = CompletableDeferred<Unit>()
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        if (useLoginCookies) {
                            authenticatedStarted.complete(Unit)
                            awaitCancellation()
                        }
                        return PlayerConfig("", 123, null, null)
                    }
                }
            val extractor = makeExtractor(client, innerTube, parser, cipherService = AudioOnlyCipherService)
            try {
                assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
                innerTube.cookie = "SAPISID=session"
                val prewarm = launch { extractor.prewarm() }
                try {
                    withTimeout(2_000) {
                        authenticatedStarted.await()
                        assertNotNull(extractor.extract("video", ContentHints(playbackClientOverrideId = "VISIONOS")))
                        Unit
                    }
                } finally {
                    prewarm.cancelAndJoin()
                }
            } finally {
                client.close()
            }
        }

    @Test
    fun sameKeyConfigFetchIsSharedAndCancellationAllowsRetry() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val started = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            var calls = 0
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        calls++
                        started.complete(Unit)
                        release.await()
                        return PlayerConfig("", 123, null, null)
                    }
                }
            val extractor = makeExtractor(client, InnerTube(client, retryDelay = {}), parser, cipherService = AudioOnlyCipherService)
            try {
                val cancelled = launch { extractor.extract("cancelled", ContentHints(isAgeRestricted = true)) }
                started.await()
                cancelled.cancelAndJoin()
                withTimeout(2_000) {
                    val first =
                        async(start = CoroutineStart.UNDISPATCHED) { extractor.extract("video", ContentHints(isAgeRestricted = true)) }
                    val second =
                        async(start = CoroutineStart.UNDISPATCHED) { extractor.extract("video", ContentHints(isAgeRestricted = true)) }
                    release.complete(Unit)
                    assertNotNull(first.await())
                    assertNotNull(second.await())
                }
                assertEquals(2, calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun signedOutWatchFailureStillTriesEmbeddedVideo() =
        runBlocking {
            val client = jsonClient(VIDEO_RESPONSE)
            var embedCalls = 0
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig = error("watch unavailable")

                    override suspend fun fetchEmbeddedConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        embedCalls++
                        return PlayerConfig("", 123, "visitor", null, encryptedHostFlags = "flags")
                    }
                }
            try {
                val stream =
                    makeExtractor(client, InnerTube(client, retryDelay = {}), parser, cipherService = AudioOnlyCipherService)
                        .extract("video", ContentHints(wantVideo = true))
                assertNotNull(stream?.videoUrl)
                assertEquals(1, embedCalls)
            } finally {
                client.close()
            }
        }

    @Test
    fun sameItagDubDoesNotBypassCipheredDefaultTrack() =
        runBlocking {
            val response =
                """
                {"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[
                {"itag":140,"url":"https://r.googlevideo.com/videoplayback?track=dub","mimeType":"audio/mp4","bitrate":128000,"audioTrack":{"id":"dub","audioIsDefault":false}},
                {"itag":140,"signatureCipher":"encrypted","mimeType":"audio/mp4","bitrate":128000,"audioTrack":{"id":"original","audioIsDefault":true}}]}}
                """.trimIndent()
            val client = jsonClient(response)
            val cipher = RecordingCipherService("&track=original")
            try {
                val stream =
                    makeExtractor(client, InnerTube(client, retryDelay = {}), CountingParser(), cipherService = cipher)
                        .extract("video", ContentHints(isExplicit = true))
                assertTrue(checkNotNull(stream).audioUrl.contains("track=original"))
                assertEquals(listOf(listOf(140)), cipher.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun unusableDirectProfileDoesNotExcludeSameNameSabrProfile() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            if (requests == 1) DIRECT_RESPONSE.replace("/videoplayback", "/invalid") else SABR_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            val sabr = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX_SABR"))
            val direct =
                sabr.copy(
                    id = "WEB_REMIX_DIRECT_TEST",
                    client = sabr.client.copy(useSabr = false),
                    transports = setOf(PlaybackTransport.DIRECT),
                )
            val candidates = listOf(SelectedClient(direct.client, direct), SelectedClient(sabr.client, sabr))
            val fallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = candidates.map { it.client }

                    override fun selectClients(request: ClientSelectionRequest) = ClientSelectionResult(candidates)
                }
            try {
                val stream =
                    makeExtractor(client, InnerTube(client, retryDelay = {}), CountingParser(), fallback, AudioOnlyCipherService)
                        .extract("video", ContentHints(isExplicit = true))
                assertEquals("WEB_REMIX_SABR__nopo", stream?.profileId)
                assertTrue(checkNotNull(stream).streamDiagnostics!!.attempts.any { it.profileId == "WEB_REMIX_DIRECT_TEST__nopo" })
            } finally {
                client.close()
            }
        }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun hlsSelectionAndFallbackPreserveEarliestKnownExpiry() =
        runBlocking {
            val clock = Instant.fromEpochSeconds(1_000)
            val cases =
                listOf(
                    Triple("https://www.youtube.com/api/manifest/hls.m3u8", "\"expiresInSeconds\":60,", clock + 60.seconds),
                    Triple("https://www.youtube.com/api/manifest/hls.m3u8?expire=1030", "\"expiresInSeconds\":60,", clock + 30.seconds),
                    Triple("https://www.youtube.com/api/manifest/hls/expire/1020/file.m3u8", "", clock + 20.seconds),
                    Triple("https://www.youtube.com/api/manifest/hls.m3u8?expire=invalid", "", null),
                )
            for ((url, lifetime, expected) in cases) {
                for (live in listOf(true, false)) {
                    val response = """{"playabilityStatus":{"status":"OK"},"streamingData":{$lifetime"hlsManifestUrl":"$url","adaptiveFormats":[{"itag":140,"url":"https://r.googlevideo.com/invalid","mimeType":"audio/mp4","bitrate":128000}]}}"""
                    val client = jsonClient(response)
                    try {
                        val stream =
                            makeExtractor(
                                client,
                                InnerTube(client, retryDelay = {}),
                                CountingParser(),
                                cipherService = AudioOnlyCipherService,
                                now = { clock },
                            ).extract("video", ContentHints(isExplicit = true, isLive = live))
                        assertEquals(expected, checkNotNull(stream).expiresAt)
                    } finally {
                        client.close()
                    }
                }
            }
        }

    @Test
    fun authenticatedTvDiscoveryIsOptionalAndBearerIsIsolated() =
        runBlocking {
            var bearerRequests = 0
            var bearerVisitor: String? = null
            val bearerResponse =
                DIRECT_RESPONSE
                    .replace(
                        "\"playerConfig\":",
                        "\"playbackTracking\":{\"videostatsPlaybackUrl\":{\"baseUrl\":\"https://s.youtube.com/api/stats/playback?synthetic=1\"}},\"playerConfig\":",
                    ).replace("128000", "256000")
            val client =
                HttpClient(
                    MockEngine { request ->
                        val authorization = request.headers[HttpHeaders.Authorization]
                        if (authorization != null) {
                            bearerRequests++
                            bearerVisitor = request.headers["X-Goog-Visitor-Id"]
                            assertEquals("Bearer synthetic-bearer", authorization)
                            assertNull(request.headers[HttpHeaders.Cookie])
                            respond(bearerResponse, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                        } else {
                            respond(DIRECT_RESPONSE, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                        }
                    },
                )
            val innerTube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=synthetic-cookie"
                    it.visitorData = "session-visitor"
                }
            val extractor = makeExtractor(client, innerTube, CountingParser(), DirectFallback, AudioOnlyCipherService)
            val generation = innerTube.sessionSnapshot().generation
            var currentChecks = 0
            val provider =
                object : TvBearerCredentialProvider {
                    override suspend fun getCredential(
                        videoId: String,
                        sessionGeneration: Long,
                    ) = TvBearerCredential(
                        value = "synthetic-bearer",
                        profileId = "TVHTML5",
                        expiresAt = Clock.System.now().plus(1.hours),
                        sessionGeneration = sessionGeneration,
                        visitorData = "bearer-visitor",
                    )

                    override suspend fun isCredentialCurrent(credential: TvBearerCredential): Boolean {
                        currentChecks++
                        return true
                    }
                }

            val stream =
                extractor.extractWithAuthenticatedTvDiscovery(
                    videoId = "video",
                    confirmedPremium = true,
                    credentialProvider = provider,
                    hints = ContentHints(isExplicit = true),
                )

            assertEquals(generation, innerTube.sessionSnapshot().generation)
            assertNotNull(stream)
            assertEquals(256000, stream.bitrate)
            assertEquals(1, bearerRequests)
            assertEquals(2, currentChecks)
            assertEquals("bearer-visitor", bearerVisitor)
            assertNull(stream.headers[HttpHeaders.Cookie])
            assertNull(stream.playbackTracking)
            client.close()
        }

    @Test
    fun unauthenticatedTvDiscoveryDoesNotCallCredentialProvider() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            var providerCalls = 0
            val provider =
                object : TvBearerCredentialProvider {
                    override suspend fun getCredential(
                        videoId: String,
                        sessionGeneration: Long,
                    ): TvBearerCredential? {
                        providerCalls++
                        return null
                    }

                    override suspend fun isCredentialCurrent(credential: TvBearerCredential) = true
                }

            val stream = extractor(client).extractWithAuthenticatedTvDiscovery("video", false, provider)

            assertNotNull(stream)
            assertEquals(0, providerCalls)
            client.close()
        }

    @Test
    fun tvBearerProviderTimeoutFallsBackToBaseline() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {})
            val extractor =
                makeExtractor(
                    client,
                    innerTube,
                    CountingParser(),
                    DirectFallback,
                    AudioOnlyCipherService,
                    tvBearerProviderTimeoutMs = 10,
                )
            var providerCalls = 0
            var providerCancelled = false
            val provider =
                object : TvBearerCredentialProvider {
                    override suspend fun getCredential(
                        videoId: String,
                        sessionGeneration: Long,
                    ): TvBearerCredential? {
                        providerCalls++
                        try {
                            awaitCancellation()
                        } finally {
                            providerCancelled = true
                        }
                    }

                    override suspend fun isCredentialCurrent(credential: TvBearerCredential) = true
                }

            val stream =
                withTimeout(2_000) {
                    extractor.extractWithAuthenticatedTvDiscovery(
                        "video",
                        confirmedPremium = true,
                        credentialProvider = provider,
                        hints = ContentHints(isExplicit = true),
                    )
                }

            assertNotNull(stream)
            assertTrue(providerCancelled)
            assertEquals(1, providerCalls)
            client.close()
        }

    @Test
    fun sessionChangeDuringBaselineNeverReturnsOldStream() =
        runBlocking {
            val client = jsonClient(HIGH_QUALITY_CIPHER_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {})
            var providerCalls = 0
            val cipher =
                object : ExtractionCipherService {
                    override suspend fun initialize() {}

                    override suspend fun preloadPlayerCode(playerUrl: String) {}

                    override suspend fun prewarmEjs() {}

                    override suspend fun processFormats(
                        playerUrl: String,
                        formats: List<PlayerResponse.StreamingData.Format>,
                    ): List<PlayerResponse.StreamingData.Format> {
                        innerTube.cookie = "SAPISID=changed-session"
                        return formats.map { it.copy(url = "https://r.googlevideo.com/videoplayback") }
                    }
                }
            val provider =
                object : TvBearerCredentialProvider {
                    override suspend fun getCredential(
                        videoId: String,
                        sessionGeneration: Long,
                    ): TvBearerCredential? {
                        providerCalls++
                        return null
                    }

                    override suspend fun isCredentialCurrent(credential: TvBearerCredential) = true
                }
            val extractor = makeExtractor(client, innerTube, CountingParser(), DirectFallback, cipher)

            assertFailsWith<CancellationException> {
                extractor.extractWithAuthenticatedTvDiscovery(
                    "video",
                    confirmedPremium = true,
                    credentialProvider = provider,
                    hints = ContentHints(isExplicit = true),
                )
            }
            assertEquals(0, providerCalls)
            client.close()
        }

    @Test
    fun expiredTvCredentialAfterCandidateKeepsBaseline() =
        runBlocking {
            var bearerRequests = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        if (request.headers[HttpHeaders.Authorization] != null) {
                            bearerRequests++
                            respond(
                                DIRECT_RESPONSE.replace("128000", "256000"),
                                HttpStatusCode.OK,
                                headersOf("Content-Type", "application/json"),
                            )
                        } else {
                            respond(DIRECT_RESPONSE, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                        }
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {})
            var fakeNow = Clock.System.now()
            val expiresAt = fakeNow.plus(9.seconds)
            var currentChecks = 0
            val provider =
                object : TvBearerCredentialProvider {
                    override suspend fun getCredential(
                        videoId: String,
                        sessionGeneration: Long,
                    ) = TvBearerCredential("synthetic-bearer", "TVHTML5", expiresAt, sessionGeneration)

                    override suspend fun isCredentialCurrent(credential: TvBearerCredential): Boolean {
                        currentChecks++
                        if (currentChecks == 2) fakeNow = expiresAt.plus(1.seconds)
                        return true
                    }
                }
            val extractor =
                makeExtractor(
                    client,
                    innerTube,
                    CountingParser(),
                    DirectFallback,
                    AudioOnlyCipherService,
                    now = { fakeNow },
                )

            val stream =
                extractor.extractWithAuthenticatedTvDiscovery(
                    "video",
                    confirmedPremium = true,
                    credentialProvider = provider,
                    hints = ContentHints(isExplicit = true),
                )

            assertNotNull(stream)
            assertEquals(128000, stream.bitrate)
            assertEquals(1, bearerRequests)
            assertEquals(2, currentChecks)
            client.close()
        }

    @Test
    fun authenticatedTvDiscoveryDelegatesVideoRequests() =
        runBlocking {
            val client = jsonClient(VIDEO_RESPONSE)
            var providerCalls = 0
            val provider =
                object : TvBearerCredentialProvider {
                    override suspend fun getCredential(
                        videoId: String,
                        sessionGeneration: Long,
                    ): TvBearerCredential? {
                        providerCalls++
                        return null
                    }

                    override suspend fun isCredentialCurrent(credential: TvBearerCredential) = true
                }

            val stream =
                extractor(client).extractWithAuthenticatedTvDiscovery(
                    videoId = "video",
                    confirmedPremium = true,
                    credentialProvider = provider,
                    hints = ContentHints(wantVideo = true),
                )

            assertNotNull(stream)
            assertEquals(0, providerCalls)
            client.close()
        }

    @Test
    fun directAudioPathSelectsFormatWithoutRecursiveSelectorWrapper() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val extractor = extractor(client)
            val stream =
                extractor.extract(
                    "video",
                    ContentHints(isExplicit = true),
                    audioQuality = AudioQuality.AUTO,
                    clientPlaybackNonce = "abcdefghijklmnop",
                )

            assertNotNull(stream)
            assertEquals(251, stream.itag)
            assertEquals("audio/webm", stream.mimeType)
            assertTrue(stream.audioUrl.contains("cpn=abcdefghijklmnop"))
            assertEquals("Track title", stream.mediaMetadata?.title)
            assertEquals(60L, stream.mediaMetadata?.durationSeconds)
            assertEquals(-8.5, stream.perceptualLoudnessDb)
            assertTrue(!stream.toString().contains("Track title"))
            client.close()
        }

    @Test
    fun directAudioPathIgnoresUnresolvableHigherRankedAudio() =
        runBlocking {
            val response =
                DIRECT_RESPONSE.replace(
                    "\"bitrate\":128000}]}}",
                    "\"bitrate\":128000},{\"itag\":141,\"mimeType\":\"audio/mp4\",\"bitrate\":256000}]}}",
                )
            val client = jsonClient(response)
            val parser = CountingParser()
            try {
                val stream =
                    makeExtractor(
                        client,
                        InnerTube(client, retryDelay = {}),
                        parser,
                    ).extract("video", ContentHints(), audioQuality = AudioQuality.HIGH)

                assertNotNull(stream)
                assertEquals(251, stream.itag)
                assertEquals(0, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun progressiveFallbackReturnsMuxedAudioOnlyWhenTheHostAllowsIt() =
        runBlocking {
            val client = jsonClient(PROGRESSIVE_RESPONSE)
            try {
                val stream =
                    assertNotNull(
                        extractor(client, ProgressiveFallback)
                            .extract("video", ContentHints().withStreamCapabilities(allowProgressive = true)),
                    )
                assertEquals(18, stream.itag)
                assertEquals("video/mp4", stream.mimeType)
                assertEquals(44100, stream.sampleRate)
                assertEquals("IOS_PRODUCER__nopo", stream.profileId)

                assertNull(runCatching { extractor(client, ProgressiveFallback).extract("video", ContentHints()) }.getOrNull())
            } finally {
                client.close()
            }
        }

    @Test
    fun transformedNParameterRemainsUsable() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE.replace("expire=9999999999", "expire=9999999999&n=source"))
            val innerTube = InnerTube(client, retryDelay = {})
            val stream =
                makeExtractor(
                    client,
                    innerTube,
                    CountingParser(),
                    cipherService = NTransformCipherService,
                ).extract("video", ContentHints(isExplicit = true))

            assertNotNull(stream)
            assertTrue(stream.audioUrl.contains("n=solved"))
            client.close()
        }

    @Test
    fun maxVideoHeightIsPassedToDirectSelection() =
        runBlocking {
            val client = jsonClient(VIDEO_RESPONSE)
            val extractor = extractor(client)
            val stream = extractor.extract("video", ContentHints(isExplicit = true, wantVideo = true, maxVideoHeight = 720))

            assertNotNull(stream)
            assertEquals(720, stream.videoHeight)
            assertEquals(136, stream.videoItag)
            client.close()
        }

    @Test
    fun defaultVideoHeightAllows2160p() =
        runBlocking {
            val client = jsonClient(VIDEO_RESPONSE)
            val stream = extractor(client).extract("video", ContentHints(isExplicit = true, wantVideo = true))

            assertNotNull(stream)
            assertEquals(2160, stream.videoHeight)
            assertEquals(313, stream.videoItag)
            client.close()
        }

    @Test
    fun webmVideoIsSkippedWhenTheHostCannotPlayIt() =
        runBlocking {
            val client = jsonClient(VIDEO_RESPONSE)
            val hints = ContentHints(isExplicit = true, wantVideo = true).withStreamCapabilities(allowWebmVideo = false)
            val stream = extractor(client).extract("video", hints)

            assertNotNull(stream)
            assertEquals(136, stream.videoItag)
            assertEquals("video/mp4", stream.videoMimeType?.substringBefore(';'))
            assertEquals(listOf(720), stream.availableVideoHeights)
            client.close()
        }

    @Test
    fun adaptiveVideoIsPreferredOverHigherBitrateProgressiveVideo() =
        runBlocking {
            val client = jsonClient(PROGRESSIVE_AND_ADAPTIVE_VIDEO_RESPONSE)
            val stream = extractor(client).extract("video", ContentHints(isExplicit = true, wantVideo = true))

            assertNotNull(stream)
            assertEquals(136, stream.videoItag)
            client.close()
        }

    @Test
    fun progressiveVideoStillProvidesResolutionsMissingFromAdaptiveVideo() =
        runBlocking {
            val response =
                PROGRESSIVE_AND_ADAPTIVE_VIDEO_RESPONSE.replace(
                    "\"bitrate\":5000000,\"width\":1280,\"height\":720",
                    "\"bitrate\":5000000,\"width\":1920,\"height\":1080",
                )
            val client = jsonClient(response)
            val stream = extractor(client).extract("video", ContentHints(isExplicit = true, wantVideo = true, maxVideoHeight = 1080))
            assertNotNull(stream)
            assertEquals(22, stream.videoItag)
            client.close()
        }

    @Test
    fun adaptivePreferenceDoesNotExceedTheRequestedResolution() =
        runBlocking {
            val response =
                PROGRESSIVE_AND_ADAPTIVE_VIDEO_RESPONSE.replace(
                    "\"bitrate\":1000000,\"width\":1280,\"height\":720",
                    "\"bitrate\":1000000,\"width\":1920,\"height\":1080",
                )
            val client = jsonClient(response)
            val stream = extractor(client).extract("video", ContentHints(isExplicit = true, wantVideo = true, maxVideoHeight = 720))
            assertNotNull(stream)
            assertEquals(22, stream.videoItag)
            client.close()
        }

    @Test
    fun readyProgressiveVideoDoesNotTriggerCipherWorkForAdaptiveVideo() =
        runBlocking {
            val response =
                PROGRESSIVE_AND_ADAPTIVE_VIDEO_RESPONSE.replace(
                    "\"url\":\"https://r.googlevideo.com/videoplayback?stream=adaptive\"",
                    "\"signatureCipher\":\"url=https%3A%2F%2Fr.googlevideo.com%2Fvideoplayback&sp=sig&s=encrypted\"",
                )
            val client = jsonClient(response)
            val cipher = RecordingCipherService()
            val stream =
                makeExtractor(
                    client = client,
                    innerTube = InnerTube(client, retryDelay = {}),
                    parser = CountingParser(),
                    cipherService = cipher,
                ).extract("video", ContentHints(isExplicit = true, wantVideo = true))
            assertNotNull(stream)
            assertEquals(22, stream.videoItag)
            assertTrue(cipher.calls.isEmpty())
            client.close()
        }

    @Test
    fun readyProgressiveVideoSurvivesUnresolvedAdaptiveNParameter() =
        runBlocking {
            val response =
                PROGRESSIVE_AND_ADAPTIVE_VIDEO_RESPONSE.replace(
                    "stream=adaptive",
                    "stream=adaptive&n=source",
                )
            val client = jsonClient(response)
            val cipher = RecordingCipherService()
            val stream =
                makeExtractor(
                    client = client,
                    innerTube = InnerTube(client, retryDelay = {}),
                    parser = CountingParser(),
                    cipherService = cipher,
                ).extract("video", ContentHints(isExplicit = true, wantVideo = true))

            assertNotNull(stream)
            assertEquals(22, stream.videoItag)
            assertTrue(cipher.calls.isEmpty())
            client.close()
        }

    @Test
    fun progressiveVideoRemainsFallbackWhenAdaptiveTransformFails() =
        runBlocking {
            val response =
                PROGRESSIVE_AND_ADAPTIVE_VIDEO_RESPONSE
                    .replace("stream=audio", "stream=audio&n=source")
                    .replace("stream=adaptive", "stream=adaptive&n=source")
            val client = jsonClient(response)
            val cipher = RejectingVideoNTransformCipherService()
            val stream =
                makeExtractor(
                    client = client,
                    innerTube = InnerTube(client, retryDelay = {}),
                    parser = CountingParser(),
                    cipherService = cipher,
                ).extract("video", ContentHints(isExplicit = true, wantVideo = true))

            assertNotNull(stream)
            assertEquals(22, stream.videoItag)
            assertEquals(listOf(251, 136, 22), cipher.itags)
            client.close()
        }

    @Test
    fun progressiveVideoRemainsFallbackWhenAdaptiveVideoIsMissing() =
        runBlocking {
            val client = jsonClient(PROGRESSIVE_VIDEO_FALLBACK_RESPONSE)
            val stream = extractor(client).extract("video", ContentHints(isExplicit = true, wantVideo = true))

            assertNotNull(stream)
            assertEquals(22, stream.videoItag)
            client.close()
        }

    @Test
    fun selectedAudioAndVideoAreProcessedInOneCipherBatch() =
        runBlocking {
            val client = jsonClient(CIPHERED_VIDEO_RESPONSE)
            val cipherService = RecordingCipherService()
            val stream =
                makeExtractor(
                    client = client,
                    innerTube = InnerTube(client, retryDelay = {}),
                    parser = CountingParser(),
                    cipherService = cipherService,
                ).extract("video", ContentHints(isExplicit = true, wantVideo = true))

            assertNotNull(stream)
            assertEquals(136, stream.videoItag)
            assertEquals(listOf(listOf(251, 136)), cipherService.calls)
            client.close()
        }

    @Test
    fun cipheredVideoWithSolvedNParameterIsSelected() =
        runBlocking {
            val client = jsonClient(CIPHERED_VIDEO_RESPONSE)
            val stream =
                makeExtractor(
                    client = client,
                    innerTube = InnerTube(client, retryDelay = {}),
                    parser = CountingParser(),
                    cipherService = RecordingCipherService(solvedQuery = "&n=solved"),
                ).extract("video", ContentHints(isExplicit = true, wantVideo = true))

            assertNotNull(stream)
            assertEquals(136, stream.videoItag)
            client.close()
        }

    @Test
    fun normalDirectPlaybackSkipsWatchPageAndCipherSetup() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val parser = CountingParser()
            try {
                val extractor = makeExtractor(client, InnerTube(client, retryDelay = {}), parser)
                assertNotNull(extractor.extract("video", ContentHints()))
                assertEquals(0, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun failedWatchConfigFallsBackToVisitorlessConfigFreeClient() =
        runBlocking {
            val client = jsonClient(SABR_RESPONSE)
            val parser =
                object : YtConfigParser {
                    var calls = 0

                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        calls++
                        throw IllegalStateException("Watch config unavailable")
                    }
                }
            try {
                val stream =
                    makeExtractor(client, InnerTube(client, retryDelay = {}), parser, fallback = ContentAwareFallbackStrategy())
                        .extract("video", ContentHints())
                assertEquals("VISIONOS_SABR__nopo", assertNotNull(stream).profileId)
                assertEquals(1, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun excludedLegacyClientDoesNotForceWatchConfig() =
        runBlocking {
            val client = jsonClient(SABR_RESPONSE)
            val parser = CountingParser()
            try {
                val stream =
                    makeExtractor(client, InnerTube(client, retryDelay = {}), parser, fallback = ContentAwareFallbackStrategy())
                        .extract("video", ContentHints(), excludedClients = setOf("VISIONOS_0_1"))
                assertEquals("VISIONOS_SABR__nopo", assertNotNull(stream).profileId)
                assertEquals(0, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun existingVisitorUsesLegacyDirectFastPathWithoutWatchConfig() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "session-visitor" }
            val parser = CountingParser()
            try {
                listOf(ContentHints(), ContentHints(isExplicit = true)).forEach { hints ->
                    val stream =
                        makeExtractor(
                            client,
                            innerTube,
                            parser,
                            fallback = ContentAwareFallbackStrategy(),
                        ).extract("video", hints)
                    assertEquals("VISIONOS_0_1__nopo", assertNotNull(stream).profileId)
                }
                assertEquals(0, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun missingVisitorDoesNotPoisonLegacyHealthAndWatchConfigEnablesDirectAudio() =
        runBlocking {
            val visitors = mutableListOf<String?>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        val visitor = request.headers["X-Goog-Visitor-Id"]
                        visitors += visitor
                        respond(
                            if (visitor == "config-visitor" && request.headers["X-YouTube-Client-Version"] == "0.1") {
                                DIRECT_RESPONSE
                            } else {
                                UNPLAYABLE_RESPONSE
                            },
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {})
            val health =
                object : ClientHealthMonitor {
                    var failures = 0

                    override fun recordFailure(
                        clientId: String,
                        kind: ClientFailureKind,
                        scope: ClientHealthScope?,
                    ) {
                        if (clientId == "VISIONOS_0_1") failures++
                    }
                }
            val director = PlayerClientDirector(innerTube, ContentAwareFallbackStrategy(), NoTokenProvider, health)
            val parser =
                object : YtConfigParser {
                    var calls = 0

                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        calls++
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, "config-visitor", null)
                    }
                }
            try {
                val preliminary =
                    director.fetchPlayerResponses(
                        "video",
                        PlayerConfig("", null, null, null),
                        ContentHints(playbackClientOverrideId = "VISIONOS_0_1"),
                    )
                assertTrue(preliminary.playableResponses.isEmpty())
                assertEquals(0, health.failures)

                val stream =
                    InnerTubeExtractor(parser, director, AudioOnlyCipherService, innerTube)
                        .extract("video", ContentHints())
                assertEquals("VISIONOS_0_1__nopo", assertNotNull(stream).profileId)
                assertEquals(1, parser.calls)
                assertEquals(listOf(null, "config-visitor"), visitors)
                assertEquals(0, health.failures)
            } finally {
                client.close()
            }
        }

    @Test
    fun authenticatedNonPremiumNormalPlaybackKeepsVisionosSabrFastPath() =
        runBlocking {
            val client = jsonClient(SABR_RESPONSE)
            val innerTube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=synthetic-session"
                    it.visitorData = "synthetic-visitor"
                }
            val parser = CountingParser()
            try {
                val stream =
                    makeExtractor(client, innerTube, parser, fallback = ContentAwareFallbackStrategy())
                        .extract("video", ContentHints())

                assertNotNull(stream)
                assertEquals("VISIONOS", stream.clientName)
                assertEquals("VISIONOS_SABR__nopo", stream.profileId)
                assertEquals(0, parser.calls)
                assertEquals(null, stream.headers["Cookie"])
            } finally {
                client.close()
            }
        }

    @Test
    fun signedOutPremiumHintStillKeepsVisionosSabrFastPath() =
        runBlocking {
            val client = jsonClient(SABR_RESPONSE)
            val parser = CountingParser()
            try {
                val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "synthetic-visitor" }
                val stream =
                    makeExtractor(client, innerTube, parser, fallback = ContentAwareFallbackStrategy())
                        .extract("video", ContentHints().withPremium())

                assertNotNull(stream)
                assertEquals("VISIONOS", stream.clientName)
                assertEquals("VISIONOS_SABR__nopo", stream.profileId)
                assertEquals(0, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun explicitAudioUsesVisionosSabrWithWatchConfigRatherThanNormalFastPath() =
        runBlocking {
            val client = jsonClient(SABR_RESPONSE)
            val parser = CountingParser()
            try {
                val stream =
                    makeExtractor(client, InnerTube(client, retryDelay = {}), parser, fallback = ContentAwareFallbackStrategy())
                        .extract("video", ContentHints(isExplicit = true))

                assertEquals("VISIONOS_SABR__nopo", assertNotNull(stream).profileId)
                assertEquals(1, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun normalFastPathFailureTriesAnonymousWatchConfigBeforeAuthenticated() =
        runBlocking {
            val configModes = mutableListOf<Boolean>()
            var playerRequests = 0
            val client =
                HttpClient(
                    MockEngine {
                        playerRequests++
                        respond(
                            if (playerRequests <= 2) UNPLAYABLE_RESPONSE else SABR_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=synthetic-session"
                    it.visitorData = "synthetic-visitor"
                }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        configModes += useLoginCookies
                        if (!useLoginCookies) throw IllegalStateException("Synthetic anonymous config failure")
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            try {
                val stream =
                    makeExtractor(
                        client,
                        innerTube,
                        parser,
                        fallback = ContentAwareFallbackStrategy(),
                        cipherService = AudioOnlyCipherService,
                    ).extract("video", ContentHints())

                assertNotNull(stream)
                assertEquals(listOf(false, true), configModes)
                // The authenticated pass reuses the identical unplayable response instead of resending it.
                assertEquals(3, playerRequests)
            } finally {
                client.close()
            }
        }

    @Test
    fun authenticatedConfigFailureFallsBackToSignedOutWatchConfig() =
        runBlocking {
            val configModes = mutableListOf<Boolean>()
            val playerCookies = mutableListOf<String?>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        playerCookies += request.headers["Cookie"]
                        respond(DIRECT_RESPONSE, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=synthetic-session" }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        configModes += useLoginCookies
                        if (useLoginCookies) throw IllegalStateException("Synthetic authenticated config failure")
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            try {
                val stream =
                    makeExtractor(client, innerTube, parser, fallback = WebRemixFallback, cipherService = AudioOnlyCipherService)
                        .extract("video", ContentHints(isExplicit = true))

                assertNotNull(stream)
                assertEquals(listOf(true, false), configModes)
                assertEquals(1, playerCookies.size)
                assertTrue(playerCookies.single()?.contains("synthetic-session") == true)
            } finally {
                client.close()
            }
        }

    @Test
    fun authenticatedNoStreamRetriesSignedOutWatchConfigWithoutDroppingPlayerAuth() =
        runBlocking {
            val configModes = mutableListOf<Boolean>()
            val playerCookies = mutableListOf<String?>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        playerCookies += request.headers["Cookie"]
                        respond(
                            if (playerCookies.size == 1) UNPLAYABLE_RESPONSE else DIRECT_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=synthetic-session" }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        configModes += useLoginCookies
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, "watch-visitor-$useLoginCookies", null)
                    }
                }
            try {
                val stream =
                    makeExtractor(client, innerTube, parser, fallback = WebRemixFallback, cipherService = AudioOnlyCipherService)
                        .extract("video", ContentHints(isExplicit = true))

                assertNotNull(stream)
                assertEquals(listOf(true, false), configModes)
                assertEquals(2, playerCookies.size)
                assertTrue(playerCookies.all { it?.contains("synthetic-session") == true })
            } finally {
                client.close()
            }
        }

    @Test
    fun authenticatedConfigCancellationDoesNotFallback() =
        runBlocking {
            val configModes = mutableListOf<Boolean>()
            var playerRequests = 0
            val client =
                HttpClient(
                    MockEngine {
                        playerRequests++
                        respond(DIRECT_RESPONSE, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=synthetic-session" }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        configModes += useLoginCookies
                        if (useLoginCookies) throw CancellationException("Synthetic cancellation")
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            try {
                assertFailsWith<CancellationException> {
                    makeExtractor(client, innerTube, parser, fallback = WebRemixFallback)
                        .extract("video", ContentHints(isExplicit = true))
                }
                assertEquals(listOf(true), configModes)
                assertEquals(0, playerRequests)
            } finally {
                client.close()
            }
        }

    @Test
    fun authenticatedPremiumHighQualityInspectsAuthenticatedFormats() =
        runBlocking {
            val configModes = mutableListOf<Boolean>()
            var playerRequests = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        playerRequests++
                        val response =
                            if (request.headers["Cookie"]?.contains("synthetic-session") == true) {
                                HIGH_QUALITY_CIPHER_RESPONSE
                            } else {
                                DIRECT_RESPONSE
                            }
                        respond(response, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=synthetic-session" }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        configModes += useLoginCookies
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            try {
                val stream =
                    makeExtractor(
                        client,
                        innerTube,
                        parser,
                        fallback = ContentAwareFallbackStrategy(),
                        cipherService = RecordingCipherService(),
                    ).extract("video", ContentHints().withPremium(), audioQuality = AudioQuality.HIGH)

                assertNotNull(stream)
                assertTrue(stream.clientName != YouTubeClient.VISIONOS.clientName)
                assertEquals(141, stream.itag)
                assertEquals(listOf(true), configModes)
                assertEquals(1, playerRequests)
            } finally {
                client.close()
            }
        }

    @Test
    fun highQualityDoesNotFastPathPastHigherCipherFormat() =
        runBlocking {
            var playerRequests = 0
            val client =
                HttpClient(
                    MockEngine {
                        playerRequests++
                        respond(
                            HIGH_QUALITY_CIPHER_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val parser = CountingParser()
            val cipher = RecordingCipherService()
            try {
                val stream =
                    makeExtractor(
                        client,
                        InnerTube(client, retryDelay = {}),
                        parser,
                        cipherService = cipher,
                    ).extract("video", ContentHints(), audioQuality = AudioQuality.HIGH)

                assertNotNull(stream)
                assertEquals(141, stream.itag)
                assertEquals(1, parser.calls)
                // The config-free response is reused once the watch config enables the cipher pass.
                assertEquals(1, playerRequests)
                assertEquals(listOf(listOf(141)), cipher.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun configFreeResponseNeedingCipherFallsBackToWatchConfig() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE.replace("expire=9999999999", "expire=9999999999&n=source"))
            val parser = CountingParser()
            try {
                val extractor = makeExtractor(client, InnerTube(client, retryDelay = {}), parser, cipherService = NTransformCipherService)
                val stream = assertNotNull(extractor.extract("video", ContentHints()))
                assertTrue(stream.audioUrl.contains("n=solved"))
                assertEquals(1, parser.calls)
            } finally {
                client.close()
            }
        }

    @Test
    fun defaultStrategyScoresClientsWithTheSuppliedHealthMonitor() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val health =
                object : ClientHealthMonitor {
                    var scored = 0

                    override fun scoreAdjustment(
                        clientId: String,
                        scope: ClientHealthScope?,
                    ): Int {
                        scored++
                        return 0
                    }
                }
            try {
                val innerTube = InnerTube(client, retryDelay = {})
                InnerTubeExtractor(CountingParser(), YouTubeCipherService(client), innerTube, clientHealthMonitor = health)
                    .extract("video", ContentHints())
                assertTrue(health.scored > 0)
            } finally {
                client.close()
            }
        }

    @Test
    fun configFetchIsSharedAndLocaleChangeInvalidatesIt() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {})
            val parser = CountingParser()
            val extractor = makeExtractor(client, innerTube, parser)
            assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
            assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
            assertEquals(1, parser.calls)
            innerTube.visitorData = "new-session"
            assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
            assertEquals(1, parser.calls)
            innerTube.locale = innerTube.locale.copy(hl = innerTube.locale.hl + "-x")
            assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
            assertEquals(2, parser.calls)
            client.close()
        }

    @Test
    fun unusableCachedConfigIsRefreshedBeforeRetry() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            if (requests == 2) UNPLAYABLE_RESPONSE else DIRECT_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val parser = CountingParser(freshVisitorPerFetch = true)
            val extractor = makeExtractor(client, InnerTube(client, retryDelay = {}), parser)
            try {
                assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
                assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
                assertEquals(2, parser.calls)
                assertEquals(3, requests)
            } finally {
                client.close()
            }
        }

    @Test
    fun refreshedConfigRetainsBudgetAfterNativeAndCachedFailures() =
        runBlocking {
            val parser = CountingParser(freshVisitorPerFetch = true)
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            if (requests == 1 || parser.calls >= 2) DIRECT_RESPONSE else UNPLAYABLE_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            val fallback =
                object : com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) =
                        List(PlaybackClientCatalog.automaticManifests.size * 2) { YouTubeClient.VISIONOS }

                    override fun selectClients(request: ClientSelectionRequest) =
                        ClientSelectionResult(resolveClients(request.hints).map(::SelectedClient))
                }
            try {
                val extractor = makeExtractor(client, InnerTube(client, retryDelay = {}), parser, fallback)
                assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
                assertNotNull(extractor.extract("video", ContentHints()))
                assertEquals(2, parser.calls)
                // Repeated identical candidates are sent once per distinct config: native, cached and refreshed.
                assertEquals(4, requests)
            } finally {
                client.close()
            }
        }

    @Test
    fun explicitTokenMintingWaitsForCandidateSelection() =
        runBlocking {
            val started = CompletableDeferred<Unit>()
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
            var tokenCalls = 0
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(providers = setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        tokenCalls++
                        started.complete(Unit)
                        return PoTokenResult("player-token", "AQID", visitorData)
                    }
                }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        assertFalse(started.isCompleted)
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, "visitor", null)
                    }
                }
            try {
                val extractor =
                    InnerTubeExtractor(
                        parser,
                        PlayerClientDirector(innerTube, WebRemixFallback, provider),
                        AudioOnlyCipherService,
                        innerTube,
                        provider,
                    )
                assertNotNull(withTimeout(1_000) { extractor.extract("video", ContentHints(isExplicit = true)) })
                assertEquals(1, tokenCalls)
            } finally {
                client.close()
            }
        }

    @Test
    fun directPlaybackDoesNotStartUnusedTokenPrefetch() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
            var tokenCalls = 0
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(providers = setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? {
                        tokenCalls++
                        awaitCancellation()
                    }
                }
            val parser = CountingParser()
            val extractor =
                InnerTubeExtractor(
                    parser,
                    PlayerClientDirector(innerTube, DirectFallback, tokenProvider),
                    AudioOnlyCipherService,
                    innerTube,
                    tokenProvider,
                )
            try {
                assertNotNull(withTimeout(1_000) { extractor.extract("video", ContentHints(isExplicit = true)) })
                assertEquals(0, tokenCalls)
            } finally {
                client.close()
            }
        }

    @Test
    fun anonymousAndAuthenticatedPlayerConfigsAreCachedSeparately() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=session-cookie" }
            val modes = mutableListOf<Boolean>()
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        modes += useLoginCookies
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            val extractor = makeExtractor(client, innerTube, parser)

            assertNotNull(extractor.extract("video", ContentHints(playbackClientOverrideId = "VISIONOS_0_1")))
            assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
            assertNotNull(extractor.extract("video", ContentHints(playbackClientOverrideId = "VISIONOS_0_1")))
            assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))

            assertEquals(listOf(false, true), modes)
            client.close()
        }

    @Test
    fun invalidPlayerResponseProducesBoundedFailure() =
        runBlocking {
            val client = jsonClient("{\"playabilityStatus\":{\"status\":\"UNPLAYABLE\",\"reason\":\"missing\"}}")
            val failure =
                assertFailsWith<StreamResolveException> {
                    extractor(client).extract("video", ContentHints(isExplicit = true))
                }
            assertEquals(StreamResolveException.Reason.UNAVAILABLE, failure.reason)
            client.close()
        }

    @Test
    fun unavailableReleasedTrackPlaysUnderItsCurrentMusicId() =
        runBlocking {
            val playerIds = mutableListOf<String>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        val body =
                            Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                        val payload =
                            if (request.url.encodedPath.endsWith("navigation/resolve_url")) {
                                assertEquals("https://music.youtube.com/watch?v=wxI-VHJFDdo", body["url"]?.jsonPrimitive?.content)
                                """{"endpoint":{"watchEndpoint":{"videoId":"1-Tw5KX2Pb4"}}}"""
                            } else {
                                val videoId = body["videoId"]!!.jsonPrimitive.content
                                playerIds += videoId
                                if (videoId == "1-Tw5KX2Pb4") {
                                    DIRECT_RESPONSE.replace("\"videoId\":\"video\"", "\"videoId\":\"1-Tw5KX2Pb4\"")
                                } else {
                                    """{"playabilityStatus":{"status":"UNPLAYABLE","reason":"Video unavailable"}}"""
                                }
                            }
                        respond(payload, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            try {
                assertNotNull(extractor(client).extract("wxI-VHJFDdo", ContentHints()))
                assertEquals("1-Tw5KX2Pb4", playerIds.last())
                assertTrue("wxI-VHJFDdo" in playerIds)
            } finally {
                client.close()
            }
        }

    @Test
    fun configFetchedBeforeSessionChangeIsNotCached() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {})
            var calls = 0
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        calls++
                        if (calls == 1) innerTube.locale = innerTube.locale.copy(hl = innerTube.locale.hl + "-x")
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            val extractor = makeExtractor(client, innerTube, parser)

            assertFailsWith<CancellationException> {
                extractor.extract("video", ContentHints(isAgeRestricted = true))
            }
            assertNotNull(extractor.extract("video", ContentHints(isAgeRestricted = true)))
            assertEquals(2, calls)
            client.close()
        }

    @Test
    fun unapprovedMediaUrlIsRejected() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE.replace("https://r.googlevideo.com", "https://evil.test"))

            assertFailsWith<StreamResolveException> {
                extractor(client).extract("video", ContentHints(isExplicit = true))
            }
            client.close()
        }

    @Test
    fun uploadedYoutubeMediaUsesLoginCookie() =
        runBlocking {
            val response = DIRECT_RESPONSE.replace("https://r.googlevideo.com", "https://rr1.c.youtube.com")
            val client = jsonClient(response)
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=test-cookie" }
            val stream =
                makeExtractor(client, innerTube, CountingParser(), WebRemixFallback)
                    .extract("video", ContentHints(isUploaded = true))

            assertNotNull(stream)
            assertEquals("SAPISID=test-cookie", stream.headers["Cookie"])
            client.close()
        }

    @Test
    fun uploadedYoutubeMediaRejectsNonPlaybackPath() =
        runBlocking {
            val response = DIRECT_RESPONSE.replace("https://r.googlevideo.com/videoplayback", "https://rr1.c.youtube.com/watch")
            val client = jsonClient(response)

            assertFailsWith<StreamResolveException> {
                extractor(client, WebRemixFallback).extract("video", ContentHints(isUploaded = true))
            }
            client.close()
        }

    @Test
    fun unapprovedVideoUrlIsRejected() =
        runBlocking {
            val response =
                VIDEO_RESPONSE
                    .replace(
                        "{\"itag\":136,\"url\":\"https://r.googlevideo.com",
                        "{\"itag\":136,\"url\":\"https://evil.test",
                    ).replace(
                        "{\"itag\":247,\"url\":\"https://r.googlevideo.com",
                        "{\"itag\":247,\"url\":\"https://evil.test",
                    ).replace(
                        "{\"itag\":313,\"url\":\"https://r.googlevideo.com",
                        "{\"itag\":313,\"url\":\"https://evil.test",
                    )
            val client = jsonClient(response)

            assertFailsWith<StreamResolveException> {
                extractor(client).extract("video", ContentHints(isExplicit = true, wantVideo = true, maxVideoHeight = 720))
            }
            client.close()
        }

    @Test
    fun videoRequestFailsWhenCipherCannotProduceVideoUrl() =
        runBlocking {
            val client = jsonClient(CIPHERED_VIDEO_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {})

            assertFailsWith<StreamResolveException> {
                makeExtractor(
                    client,
                    innerTube,
                    CountingParser(playerUrl = ""),
                    cipherService = AudioOnlyCipherService,
                ).extract("video", ContentHints(isExplicit = true, wantVideo = true))
            }
            client.close()
        }

    @Test
    fun boundedClientRequiresVideoContentLength() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine { request ->
                        if (request.url.host.endsWith("googlevideo.com")) {
                            respond("", HttpStatusCode.OK)
                        } else {
                            respond(BOUNDED_VIDEO_RESPONSE, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
                        }
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            assertFailsWith<StreamResolveException> {
                extractor(client, IosFallback).extract("video", ContentHints(isExplicit = true, wantVideo = true))
            }
            client.close()
        }

    @Test
    fun hlsManifestIsSelectedOnlyFromApprovedEndpoint() =
        runBlocking {
            val response =
                "{\"playabilityStatus\":{\"status\":\"OK\"},\"streamingData\":{\"hlsManifestUrl\":\"https://www.youtube.com/api/manifest/hls.m3u8\"}}"
            val client = jsonClient(response)
            val stream = extractor(client).extract("video", ContentHints(isExplicit = true, isLive = true))

            assertNotNull(stream)
            assertEquals("https://www.youtube.com/api/manifest/hls.m3u8", stream.audioUrl.substringBefore('?'))
            client.close()
        }

    @Test
    fun hlsManifestCanBeDisabledByCaller() {
        runBlocking {
            val response =
                "{\"playabilityStatus\":{\"status\":\"OK\"},\"streamingData\":{\"hlsManifestUrl\":\"https://www.youtube.com/api/manifest/hls.m3u8\"}}"
            val client = jsonClient(response)
            val innerTube = InnerTube(client, retryDelay = {})
            val extractor =
                makeExtractor(
                    client = client,
                    innerTube = innerTube,
                    parser = CountingParser(),
                    cipherService = AudioOnlyCipherService,
                )

            assertFailsWith<StreamResolveException> {
                extractor.extract(
                    "video",
                    ContentHints(isExplicit = true, isLive = true).withStreamCapabilities(allowHls = false),
                )
            }
            client.close()
        }
    }

    @Test
    fun disablingBoundedRangesStillAllowsHlsFromMixedClient() =
        runBlocking {
            val response =
                DIRECT_RESPONSE.replace(
                    "\"streamingData\":{",
                    "\"streamingData\":{\"hlsManifestUrl\":\"https://www.youtube.com/api/manifest/hls.m3u8\",",
                )
            val client = jsonClient(response)
            val stream =
                extractor(client, IosFallback).extract(
                    "video",
                    ContentHints(isExplicit = true).withStreamCapabilities(allowBoundedRange = false),
                )
            assertNotNull(stream)
            assertEquals("https://www.youtube.com/api/manifest/hls.m3u8", stream.audioUrl.substringBefore('?'))
            assertFalse(stream.requireBoundedRange)
            client.close()
        }

    @Test
    fun directStreamIsHeldBackUntilThePreRollAdEnds() =
        runBlocking {
            val response =
                DIRECT_RESPONSE.replaceFirst(
                    "\"streamingData\":{",
                    "\"adPlacements\":[{\"adPlacementRenderer\":{\"config\":{\"adPlacementConfig\":" +
                        "{\"kind\":\"AD_PLACEMENT_KIND_START\"}},\"renderer\":{\"instreamVideoAdRenderer\":" +
                        "{\"skipOffsetMilliseconds\":300}}}}],\"streamingData\":{",
                )
            val client = jsonClient(response)
            val started = TimeSource.Monotonic.markNow()
            val stream =
                extractor(client, ContentAwareFallbackStrategy())
                    .extract("video", ContentHints(isExplicit = true, playbackClientOverrideId = "TVHTML5_SAMSUNG"))
            assertNotNull(stream)
            assertEquals("TVHTML5_SAMSUNG__nopo", stream.profileId)
            assertTrue(started.elapsedNow() >= 300.milliseconds)
            client.close()
        }

    @Test
    fun nonTvDirectStreamsIgnoreUnmaskedPreRollMetadata() =
        runBlocking {
            val response =
                DIRECT_RESPONSE.replaceFirst(
                    "\"streamingData\":{",
                    "\"adPlacements\":[{\"adPlacementRenderer\":{\"config\":{\"adPlacementConfig\":" +
                        "{\"kind\":\"AD_PLACEMENT_KIND_START\"}},\"renderer\":{\"instreamVideoAdRenderer\":" +
                        "{\"skipOffsetMilliseconds\":9223372036854775807}}}}],\"streamingData\":{",
                )
            val client = jsonClient(response)
            try {
                assertNotNull(withTimeout(2_000) { extractor(client).extract("video", ContentHints(isExplicit = true)) })
            } finally {
                client.close()
            }
            Unit
        }

    @Test
    fun boundedRangeClientCanBeDisabledByCaller() {
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)

            assertFailsWith<StreamResolveException> {
                extractor(client, IosFallback).extract(
                    "video",
                    ContentHints(isExplicit = true).withStreamCapabilities(allowBoundedRange = false),
                )
            }
            client.close()
        }
    }

    @Test
    fun automaticFallbackReachesSabrAfterDirectClientsFail() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            if (requests <= 4) UNPLAYABLE_RESPONSE else SABR_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf("Content-Type", "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val sabrManifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX_SABR"))
            val selectedClients =
                listOf(
                    YouTubeClient.VISIONOS,
                    YouTubeClient.VISIONOS_0_1,
                    YouTubeClient.ANDROID_VR_1_65_10,
                    YouTubeClient.TVHTML5_SIMPLY,
                ).map(::SelectedClient) + SelectedClient(sabrManifest.client, sabrManifest)
            val fallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = selectedClients.map(SelectedClient::client)

                    override fun selectClients(request: ClientSelectionRequest) = ClientSelectionResult(selectedClients)
                }

            val stream = extractor(client, fallback).extract("video", ContentHints(isExplicit = true))

            assertNotNull(stream)
            assertEquals("WEB_REMIX_SABR__nopo", stream.profileId)
            client.close()
        }

    @Test
    fun requiredClientMintsTokenOnlyAfterConfigIsReady() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
            var configReady = false
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        configReady = true
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            var tokenCalls = 0
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(providers = setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        tokenCalls++
                        assertTrue(configReady)
                        return PoTokenResult("player-token", "AQID", visitorData)
                    }
                }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))
            val fallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                    override fun selectClients(request: ClientSelectionRequest) =
                        ClientSelectionResult(listOf(SelectedClient(manifest.client, manifest)))
                }
            val extractor =
                InnerTubeExtractor(
                    configParser = parser,
                    cipherService = YouTubeCipherService(client),
                    innerTube = innerTube,
                    fallbackStrategy = fallback,
                    tokenProvider = tokenProvider,
                )

            assertNotNull(withTimeout(5_000) { extractor.extract("video", ContentHints(isAgeRestricted = true)) })
            assertEquals(1, tokenCalls)
            client.close()
        }

    @Test
    fun prewarmMintsPoTokenForCachedVisitor() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE)
            val innerTube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=session-cookie"
                    it.visitorData = "visitor"
                }
            val configModes = mutableListOf<Boolean>()
            var tokenRequest: Triple<String, String, String?>? = null
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(providers = setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        tokenRequest = Triple(videoId, visitorData, cookie)
                        return PoTokenResult("player-token", "video-token", visitorData)
                    }
                }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        configModes += useLoginCookies
                        return PlayerConfig("", 123, null, null)
                    }
                }
            val extractor =
                InnerTubeExtractor(
                    parser,
                    PlayerClientDirector(innerTube, DirectFallback, tokenProvider),
                    AudioOnlyCipherService,
                    innerTube,
                    tokenProvider = tokenProvider,
                )

            extractor.prewarm()

            assertEquals(listOf(false, true), configModes)
            assertEquals(Triple("dQw4w9WgXcQ", "visitor", "SAPISID=session-cookie"), tokenRequest)
            client.close()
        }

    @Test
    fun sabrResponseBuildsAudioBootstrap() =
        runBlocking {
            val client = jsonClient(SABR_RESPONSE)
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
            val manifest =
                checkNotNull(
                    PlaybackClientCatalog.findManifest("WEB_SABR"),
                )
            val fallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                    override fun selectClients(request: ClientSelectionRequest) =
                        ClientSelectionResult(
                            listOf(
                                SelectedClient(manifest.client, manifest),
                            ),
                        )
                }
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(
                            providers = PoTokenProviderKind.entries.toSet(),
                        )

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ) = PoTokenResult("player-token", "AQID", visitorData)
                }
            val extractor =
                InnerTubeExtractor(
                    CountingParser(),
                    PlayerClientDirector(innerTube, fallback, tokenProvider),
                    YouTubeCipherService(client),
                    innerTube,
                )

            val stream = extractor.extract("video", ContentHints(playbackClientOverrideId = "WEB_SABR"))

            assertNotNull(stream)
            assertEquals("sabr://video", stream.audioUrl)
            assertEquals(140, stream.itag)
            assertNotNull(stream.sabrBootstrap)
            client.close()
        }

    @Test
    fun poTokenIsEncodedBeforeFragmentAndNonceIsPreserved() =
        runBlocking {
            val client = jsonClient(DIRECT_RESPONSE.replace("?expire=9999999999", "?expire=9999999999#fragment"))
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
            val manifest =
                checkNotNull(
                    com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
                        .findManifest("WEB_REMIX"),
                )
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(
                            providers = setOf(com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind.WEB_BOTGUARD),
                        )

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ) = PoTokenResult("player", "a+b&c", visitorData)
                }
            val fallback =
                object : com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                    override fun selectClients(request: com.metrolist.innertubex.extraction.strategy.ClientSelectionRequest) =
                        com.metrolist.innertubex.extraction.strategy.ClientSelectionResult(
                            listOf(
                                com.metrolist.innertubex.extraction.strategy
                                    .SelectedClient(manifest.client, manifest),
                            ),
                        )
                }
            val extractor =
                InnerTubeExtractor(
                    CountingParser(),
                    PlayerClientDirector(innerTube, fallback, tokenProvider),
                    YouTubeCipherService(client),
                    innerTube,
                )

            val stream =
                extractor.extract(
                    "video",
                    ContentHints(playbackClientOverrideId = "WEB_REMIX"),
                    clientPlaybackNonce = "abcdefghijklmnop",
                )

            assertNotNull(stream)
            assertTrue(stream.audioUrl.contains("pot=a%2Bb%26c"))
            assertTrue(stream.audioUrl.contains("#fragment"))
            assertTrue(stream.audioUrl.contains("cpn=abcdefghijklmnop"))
            client.close()
        }

    @Test
    fun stageDiagnosticsExcludeProviderAndConfigExceptionMessages() =
        runBlocking {
            for (stage in listOf("cipher", "config")) {
                val marker = "fixture-sensitive-cookie-and-signed-url"
                val client =
                    jsonClient(
                        HIGH_QUALITY_CIPHER_RESPONSE.replace(
                            "\"url\":\"https://r.googlevideo.com/videoplayback\"",
                            "\"signatureCipher\":\"encrypted\"",
                        ),
                    )
                val parser =
                    if (stage == "config") {
                        object : YtConfigParser {
                            override suspend fun fetchConfig(
                                videoId: String,
                                useLoginCookies: Boolean,
                            ): PlayerConfig = throw IllegalStateException(marker)
                        }
                    } else {
                        CountingParser()
                    }
                val cipher =
                    object : ExtractionCipherService by AudioOnlyCipherService {
                        override suspend fun processFormats(
                            playerUrl: String,
                            formats: List<PlayerResponse.StreamingData.Format>,
                        ): List<PlayerResponse.StreamingData.Format> = throw IllegalStateException(marker)
                    }
                val tube = InnerTube(client, retryDelay = {})
                try {
                    val failure =
                        assertFailsWith<StreamResolveException> {
                            makeExtractor(client, tube, parser, cipherService = cipher)
                                .extract(
                                    "video",
                                    ContentHints(playbackClientOverrideId = "VISIONOS"),
                                    audioQuality = AudioQuality.HIGH,
                                )
                        }
                    val diagnostics = assertNotNull(failure.diagnostics)
                    assertTrue(diagnostics.attempts.any { it.outcome == "$stage:IllegalStateException" })
                    assertFalse(marker in diagnostics.toString())
                } finally {
                    tube.close()
                    client.close()
                }
            }
        }

    @Test
    fun replacementLookupUsesTheOriginalExtractionDeadline() =
        runBlocking {
            val lookupStarted = CompletableDeferred<Unit>()
            val lookupCancelled = CompletableDeferred<Unit>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        if (request.url.encodedPath.endsWith("navigation/resolve_url")) {
                            lookupStarted.complete(Unit)
                            try {
                                awaitCancellation()
                            } finally {
                                lookupCancelled.complete(Unit)
                            }
                        } else {
                            respond(UNPLAYABLE_RESPONSE, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                        }
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            val tube = InnerTube(client, retryDelay = {})
            try {
                val extractor =
                    makeExtractor(client, tube, CountingParser(), cipherService = AudioOnlyCipherService, extractionTimeBudgetMs = 1_500)
                val failure =
                    withTimeout(5_000) {
                        val result = assertFailsWith<StreamResolveException> { extractor.extract("wxI-VHJFDdo", ContentHints()) }
                        assertTrue(lookupStarted.isCompleted, "Replacement lookup did not start before the extraction deadline")
                        lookupCancelled.await()
                        result
                    }
                assertTrue(failure.cause is PlayerRequestBudgetExhaustedException)
            } finally {
                tube.close()
                client.close()
            }
        }

    @Test
    fun replacementVideoKeepsAOneRequestLimitWithinTheSharedBudget() =
        runBlocking {
            val replacementClients = mutableListOf<String>()
            val engine =
                MockEngine { request ->
                    val payload =
                        if (request.url.encodedPath.endsWith("navigation/resolve_url")) {
                            """{"endpoint":{"watchEndpoint":{"videoId":"1-Tw5KX2Pb4"}}}"""
                        } else {
                            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                            val clientName =
                                body["context"]!!
                                    .jsonObject["client"]!!
                                    .jsonObject["clientName"]!!
                                    .jsonPrimitive.content
                            if (body["videoId"]!!.jsonPrimitive.content == "1-Tw5KX2Pb4") {
                                replacementClients += clientName
                                if (clientName == YouTubeClient.IOS.clientName) DIRECT_RESPONSE else UNPLAYABLE_RESPONSE
                            } else {
                                UNPLAYABLE_RESPONSE
                            }
                        }
                    respond(payload, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            val client = HttpClient(engine)
            val tube = InnerTube(client, retryDelay = {}).also { it.visitorData = "fixture-visitor" }
            val fallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS, YouTubeClient.IOS)

                    override fun selectClients(request: ClientSelectionRequest) =
                        ClientSelectionResult(resolveClients(request.hints).map(::SelectedClient))
                }
            try {
                val outcome =
                    runCatching {
                        makeExtractor(client, tube, CountingParser(), fallback, AudioOnlyCipherService)
                            .extract("wxI-VHJFDdo", ContentHints(isExplicit = true, isKidsContent = false))
                    }
                assertEquals(listOf(YouTubeClient.VISIONOS.clientName), replacementClients)
                assertTrue(outcome.exceptionOrNull() is StreamResolveException)
            } finally {
                tube.close()
                client.close()
                engine.close()
            }
        }

    @Test
    fun replacementLookupStillCancelsWhenTheSessionChanges() =
        runBlocking {
            lateinit var tube: InnerTube
            val client =
                HttpClient(
                    MockEngine { request ->
                        val payload =
                            if (request.url.encodedPath.endsWith("navigation/resolve_url")) {
                                tube.cookie = "SAPISID=changed"
                                """{"endpoint":{"watchEndpoint":{"videoId":"1-Tw5KX2Pb4"}}}"""
                            } else {
                                UNPLAYABLE_RESPONSE
                            }
                        respond(payload, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            tube = InnerTube(client, retryDelay = {})
            try {
                assertFailsWith<CancellationException> {
                    makeExtractor(client, tube, CountingParser(), cipherService = AudioOnlyCipherService)
                        .extract("wxI-VHJFDdo", ContentHints())
                }
            } finally {
                tube.close()
                client.close()
            }
            Unit
        }

    @Test
    fun eitherFailedLengthProbeCancelsItsStalledSibling() =
        runBlocking {
            for (failedStream in listOf("audio", "video")) {
                val stalledStarted = CompletableDeferred<Unit>()
                val stalledCancelled = CompletableDeferred<Unit>()
                val response =
                    BOUNDED_VIDEO_RESPONSE.replace(
                        "\"bitrate\":128000,\"contentLength\":1234",
                        "\"bitrate\":128000",
                    )
                val client =
                    HttpClient(
                        MockEngine { request ->
                            when {
                                request.method != HttpMethod.Head -> {
                                    respond(response, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                                }

                                request.url.parameters["stream"] == failedStream -> {
                                    stalledStarted.await()
                                    respond("", HttpStatusCode.Forbidden)
                                }

                                else -> {
                                    stalledStarted.complete(Unit)
                                    try {
                                        awaitCancellation()
                                    } finally {
                                        stalledCancelled.complete(Unit)
                                    }
                                }
                            }
                        },
                    ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
                val tube = InnerTube(client, retryDelay = {})
                try {
                    withTimeout(2_000) {
                        assertFailsWith<StreamResolveException> {
                            makeExtractor(client, tube, CountingParser(), IosFallback, AudioOnlyCipherService)
                                .extract("video", ContentHints(wantVideo = true, playbackClientOverrideId = "IOS"))
                        }
                        stalledCancelled.await()
                    }
                } finally {
                    tube.close()
                    client.close()
                }
            }
        }

    @Test
    fun coldPrewarmStartsCipherAndConfigBeforeVisitorBootstrapCompletes() =
        runBlocking {
            val cipherStarted = CompletableDeferred<Unit>()
            val configStarted = CompletableDeferred<Unit>()
            val visitorStarted = CompletableDeferred<Unit>()
            val releaseVisitor = CompletableDeferred<Unit>()
            var tokenCalls = 0
            var preloads = 0
            val fields = MutableList<String?>(14) { null }.also { it[13] = "visitor" }
            val visitorResponse =
                fields.joinToString(prefix = ")]}'\n\n[[\"yt.sw.adr\",null,[[[", postfix = "]]]]]") { it?.let { "\"$it\"" } ?: "null" }
            val client =
                HttpClient(
                    MockEngine {
                        visitorStarted.complete(Unit)
                        releaseVisitor.await()
                        respond(visitorResponse, HttpStatusCode.OK)
                    },
                )
            val tube = InnerTube(client, retryDelay = {})
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? {
                        assertEquals("visitor", visitorData)
                        tokenCalls++
                        return null
                    }
                }
            val parser =
                object : YtConfigParser {
                    override suspend fun fetchConfig(
                        videoId: String,
                        useLoginCookies: Boolean,
                    ): PlayerConfig {
                        configStarted.complete(Unit)
                        return PlayerConfig("https://www.youtube.com/s/player/test/base.js", 123, null, null)
                    }
                }
            val cipher =
                object : ExtractionCipherService by AudioOnlyCipherService {
                    override suspend fun initialize() {
                        cipherStarted.complete(Unit)
                    }

                    override suspend fun preloadPlayerCode(playerUrl: String) {
                        preloads++
                    }
                }
            val extractor = InnerTubeExtractor(parser, PlayerClientDirector(tube, DirectFallback, provider), cipher, tube, provider)
            val prewarm = async { extractor.prewarm() }
            try {
                withTimeout(2_000) {
                    visitorStarted.await()
                    cipherStarted.await()
                    configStarted.await()
                }
                assertEquals(0, tokenCalls)
                releaseVisitor.complete(Unit)
                withTimeout(2_000) { prewarm.await() }
                assertEquals(1, tokenCalls)
                assertEquals(1, preloads)
            } finally {
                prewarm.cancelAndJoin()
                tube.close()
                client.close()
            }
        }

    @Test
    fun audioFallbackKeepsAUsableOriginalAheadOfADirectDub() =
        runBlocking {
            val response =
                """
                {"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[
                {"itag":141,"signatureCipher":"best-original","mimeType":"audio/mp4","bitrate":256000,
                 "audioTrack":{"id":"original","audioIsDefault":true}},
                {"itag":140,"signatureCipher":"other-original","mimeType":"audio/mp4","bitrate":128000,
                 "audioTrack":{"id":"original","audioIsDefault":true}},
                {"itag":139,"url":"https://r.googlevideo.com/videoplayback?track=dub","mimeType":"audio/mp4","bitrate":64000,
                 "audioTrack":{"id":"dub","audioIsDefault":false}}]}}
                """.trimIndent()
            val client = jsonClient(response)
            val tube = InnerTube(client, retryDelay = {})
            val cipher =
                object : ExtractionCipherService by AudioOnlyCipherService {
                    override suspend fun processFormats(
                        playerUrl: String,
                        formats: List<PlayerResponse.StreamingData.Format>,
                    ) = formats.map {
                        when (it.itag) {
                            141 -> it.copy(url = null)
                            140 -> it.copy(url = "https://r.googlevideo.com/videoplayback?track=original")
                            else -> it
                        }
                    }
                }
            try {
                val stream =
                    makeExtractor(client, tube, CountingParser(), cipherService = cipher)
                        .extract("video", ContentHints(), audioQuality = AudioQuality.HIGH)
                assertEquals(140, stream?.itag)
                assertTrue(assertNotNull(stream).audioUrl.contains("track=original"))
            } finally {
                tube.close()
                client.close()
            }
        }

    @Test
    fun directVideoWaitsForHigherCipheredQualityAndRemainsAFallback() =
        runBlocking {
            for (mode in listOf("solve", "reject", "throw")) {
                val response =
                    VIDEO_RESPONSE.replace(
                        "\"itag\":247,\"url\":\"https://r.googlevideo.com/videoplayback\"",
                        "\"itag\":247,\"signatureCipher\":\"encrypted\"",
                    )
                val client = jsonClient(response)
                val tube = InnerTube(client, retryDelay = {})
                val attemptedItags = mutableListOf<Int>()
                val cipher =
                    object : ExtractionCipherService by AudioOnlyCipherService {
                        override suspend fun processFormats(
                            playerUrl: String,
                            formats: List<PlayerResponse.StreamingData.Format>,
                        ): List<PlayerResponse.StreamingData.Format> {
                            attemptedItags += formats.map { it.itag }
                            if (mode == "throw") throw IllegalStateException("Fixture cipher failure")
                            return formats.map {
                                if (it.itag == 247) {
                                    it.copy(url = "https://r.googlevideo.com/videoplayback?quality=1080".takeIf { mode == "solve" })
                                } else {
                                    it
                                }
                            }
                        }
                    }
                try {
                    val stream =
                        makeExtractor(client, tube, CountingParser(), cipherService = cipher)
                            .extract("video", ContentHints(wantVideo = true, maxVideoHeight = 1080))
                    assertEquals(if (mode == "solve") 1080 else 720, stream?.videoHeight)
                    assertTrue(247 in attemptedItags)
                    assertFalse(313 in attemptedItags)
                } finally {
                    tube.close()
                    client.close()
                }
            }
        }

    @Test
    fun videoExpiringDuringAudioFallbackUsesTheRetainedReadyVideo() =
        runBlocking {
            var currentTime = Instant.fromEpochSeconds(1000)
            var requests = 0
            var cipherCalls = 0
            val response =
                """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[
                {"itag":141,"signatureCipher":"best-audio","mimeType":"audio/mp4","bitrate":256000},
                {"itag":140,"signatureCipher":"other-audio","mimeType":"audio/mp4","bitrate":128000,"contentLength":100},
                {"itag":247,"signatureCipher":"best-video","mimeType":"video/webm","width":1920,"height":1080},
                {"itag":136,"url":"https://r.googlevideo.com/videoplayback?expire=1100","mimeType":"video/mp4","width":1280,"height":720}]}}"""
            val engine =
                MockEngine {
                    requests++
                    respond(response, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            val client = HttpClient(engine)
            val tube = InnerTube(client, retryDelay = {}).also { it.visitorData = "fixture-visitor" }
            val cipher =
                object : ExtractionCipherService by AudioOnlyCipherService {
                    override suspend fun processFormats(
                        playerUrl: String,
                        formats: List<PlayerResponse.StreamingData.Format>,
                    ): List<PlayerResponse.StreamingData.Format> {
                        cipherCalls++
                        if (formats.any { it.itag == 140 }) currentTime = Instant.fromEpochSeconds(1002)
                        return formats.map {
                            when (it.itag) {
                                141 -> it.copy(url = null)
                                140 -> it.copy(url = "https://r.googlevideo.com/videoplayback?expire=1100")
                                247 -> it.copy(url = "https://r.googlevideo.com/videoplayback?expire=1001")
                                else -> it
                            }
                        }
                    }
                }
            try {
                val stream =
                    makeExtractor(client, tube, CountingParser(), cipherService = cipher, now = { currentTime })
                        .extract(
                            "video",
                            ContentHints(wantVideo = true, maxVideoHeight = 1080),
                            audioQuality = AudioQuality.HIGH,
                        )
                assertEquals(140, stream?.itag)
                assertEquals(136, stream?.videoItag)
                assertEquals(Instant.fromEpochSeconds(1100), stream?.expiresAt)
                assertEquals(1, requests)
                assertEquals(2, cipherCalls)
            } finally {
                tube.close()
                client.close()
                engine.close()
            }
        }

    @Test
    fun malformedPreferredAudioStillUsesAValidAlternative() =
        runBlocking {
            for (ciphered in listOf(false, true)) {
                val badLocation =
                    if (ciphered) "\"signatureCipher\":\"encrypted\"" else "\"url\":\"https://r.googlevideo.com/invalid\""
                val response =
                    """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[
                    {"itag":141,$badLocation,"mimeType":"audio/mp4","bitrate":256000},
                    {"itag":140,"url":"https://r.googlevideo.com/videoplayback","mimeType":"audio/mp4","bitrate":128000}]}}"""
                val client = jsonClient(response)
                val tube = InnerTube(client, retryDelay = {})
                val cipher =
                    object : ExtractionCipherService by AudioOnlyCipherService {
                        override suspend fun processFormats(
                            playerUrl: String,
                            formats: List<PlayerResponse.StreamingData.Format>,
                        ) = formats.map { if (it.itag == 141) it.copy(url = "https://r.googlevideo.com/invalid") else it }
                    }
                try {
                    val stream =
                        makeExtractor(client, tube, CountingParser(), cipherService = cipher)
                            .extract("video", ContentHints(), audioQuality = AudioQuality.HIGH)
                    assertEquals(140, stream?.itag)
                } finally {
                    tube.close()
                    client.close()
                }
            }
        }

    @Test
    fun malformedPreferredVideoStillUsesALowerCipheredAlternative() =
        runBlocking {
            val response =
                VIDEO_RESPONSE.replace(
                    "\"url\":\"https://r.googlevideo.com/videoplayback\"",
                    "\"signatureCipher\":\"encrypted\"",
                )
            val client = jsonClient(response)
            val tube = InnerTube(client, retryDelay = {})
            val cipher =
                object : ExtractionCipherService by AudioOnlyCipherService {
                    override suspend fun processFormats(
                        playerUrl: String,
                        formats: List<PlayerResponse.StreamingData.Format>,
                    ) = formats.map {
                        it.copy(url = "https://r.googlevideo.com/" + if (it.itag == 247) "invalid" else "videoplayback")
                    }
                }
            try {
                val stream =
                    makeExtractor(client, tube, CountingParser(), cipherService = cipher)
                        .extract("video", ContentHints(wantVideo = true, maxVideoHeight = 1080))
                assertEquals(720, stream?.videoHeight)
            } finally {
                tube.close()
                client.close()
            }
        }

    @Test
    fun expiredPreferredAudioStillUsesALiveAlternative() =
        runBlocking {
            val response =
                """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[
                {"itag":141,"url":"https://r.googlevideo.com/videoplayback?expire=900","mimeType":"audio/mp4","bitrate":256000},
                {"itag":140,"url":"https://r.googlevideo.com/videoplayback?expire=1100","mimeType":"audio/mp4","bitrate":128000}]}}"""
            val client = jsonClient(response)
            val tube = InnerTube(client, retryDelay = {})
            try {
                val stream =
                    makeExtractor(
                        client,
                        tube,
                        CountingParser(),
                        cipherService = AudioOnlyCipherService,
                        now = { Instant.fromEpochSeconds(1000) },
                    ).extract("video", ContentHints(), audioQuality = AudioQuality.HIGH)
                assertEquals(140, stream?.itag)
                assertEquals(Instant.fromEpochSeconds(1100), stream?.expiresAt)
            } finally {
                tube.close()
                client.close()
            }
        }

    @Test
    fun allTransportReturnPathsRejectExpiredUrls() =
        runBlocking {
            val hls =
                """{"playabilityStatus":{"status":"OK"},"streamingData":{
                "hlsManifestUrl":"https://www.youtube.com/api/manifest/hls/expire/900/file.m3u8"}}"""
            val sabrManifest = assertNotNull(PlaybackClientCatalog.findManifest("VISIONOS_SABR"))
            val sabrFallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = listOf(sabrManifest.client)

                    override fun selectClients(request: ClientSelectionRequest) =
                        ClientSelectionResult(listOf(SelectedClient(sabrManifest.client, sabrManifest)))
                }
            val cases =
                listOf(
                    Triple(DIRECT_RESPONSE.replace("expire=9999999999", "expire=900"), DirectFallback, ContentHints()),
                    Triple(hls, DirectFallback, ContentHints(isLive = true)),
                    Triple(
                        hls.replace(
                            "\"streamingData\":{",
                            "\"streamingData\":{\"adaptiveFormats\":[{\"itag\":140,\"url\":\"https://r.googlevideo.com/invalid\"," +
                                "\"mimeType\":\"audio/mp4\",\"bitrate\":128000}],",
                        ),
                        DirectFallback,
                        ContentHints(),
                    ),
                    Triple(PROGRESSIVE_RESPONSE.replace("expire=9999999999", "expire=900"), ProgressiveFallback, ContentHints()),
                    Triple(
                        SABR_RESPONSE.replace("videoplayback?sabr=1", "videoplayback?sabr=1&expire=900"),
                        sabrFallback,
                        ContentHints(),
                    ),
                    Triple(
                        HIGH_QUALITY_CIPHER_RESPONSE.replace("\"streamingData\":{", "\"streamingData\":{\"expiresInSeconds\":60,"),
                        DirectFallback,
                        ContentHints(),
                    ),
                )
            for ((index, case) in cases.withIndex()) {
                val (response, fallback, hints) = case
                val client = jsonClient(response)
                val tube = InnerTube(client, retryDelay = {})
                val cipher =
                    object : ExtractionCipherService by AudioOnlyCipherService {
                        override suspend fun processFormats(
                            playerUrl: String,
                            formats: List<PlayerResponse.StreamingData.Format>,
                        ) = formats.map { it.copy(url = "https://r.googlevideo.com/videoplayback?expire=900") }
                    }
                try {
                    assertFailsWith<StreamResolveException>("transport case $index") {
                        makeExtractor(client, tube, CountingParser(), fallback, cipher, now = { Instant.fromEpochSeconds(1000) })
                            .extract("video", hints, audioQuality = AudioQuality.HIGH)
                    }
                } finally {
                    tube.close()
                    client.close()
                }
            }
        }

    @Test
    fun boundedProbeCannotReturnAStreamThatExpiredWhileItWaited() =
        runBlocking {
            var currentTime = Instant.fromEpochSeconds(1000)
            val response = DIRECT_RESPONSE.replace("expire=9999999999", "expire=1001")
            var probes = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        if (request.method == HttpMethod.Head) {
                            probes++
                            currentTime = Instant.fromEpochSeconds(1002)
                            respond("", HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, "1234"))
                        } else {
                            respond(response, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                        }
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            val tube = InnerTube(client, retryDelay = {})
            try {
                assertFailsWith<StreamResolveException> {
                    makeExtractor(client, tube, CountingParser(), IosFallback, AudioOnlyCipherService, now = { currentTime })
                        .extract("video", ContentHints(playbackClientOverrideId = "IOS"))
                }
                assertEquals(1, probes)
            } finally {
                tube.close()
                client.close()
            }
        }

    @Test
    fun preRollWaitCannotReturnAnExpiredDirectOrCipheredStream() =
        runBlocking {
            for (ciphered in listOf(false, true)) {
                val response =
                    DIRECT_RESPONSE
                        .replace("expire=9999999999", "expire=1001")
                        .replaceFirst(
                            "\"streamingData\":{",
                            "\"adPlacements\":[{\"adPlacementRenderer\":{\"config\":{\"adPlacementConfig\":" +
                                "{\"kind\":\"AD_PLACEMENT_KIND_START\"}},\"renderer\":{\"instreamVideoAdRenderer\":" +
                                "{\"skipOffsetMilliseconds\":300}}}}],\"streamingData\":{",
                        ).let {
                            if (ciphered) {
                                it.replace(
                                    "\"url\":\"https://r.googlevideo.com/videoplayback?expire=1001\"",
                                    "\"signatureCipher\":\"encrypted\"",
                                )
                            } else {
                                it
                            }
                        }
                val client = jsonClient(response)
                val tube = InnerTube(client, retryDelay = {})
                val cipher =
                    object : ExtractionCipherService by AudioOnlyCipherService {
                        override suspend fun processFormats(
                            playerUrl: String,
                            formats: List<PlayerResponse.StreamingData.Format>,
                        ) = formats.map { it.copy(url = "https://r.googlevideo.com/videoplayback?expire=1001") }
                    }
                var currentTime = Instant.fromEpochSeconds(1000)
                val preRollSelected = CompletableDeferred<Unit>()
                val extractor =
                    makeExtractor(
                        client,
                        tube,
                        CountingParser(),
                        ContentAwareFallbackStrategy(),
                        cipher,
                        now = { currentTime },
                        logger =
                            InnerTubeLogger { event ->
                                if (event.message == "direct stream selected" || event.message == "stream selected") {
                                    preRollSelected.complete(Unit)
                                }
                            },
                    )
                val advanceClock =
                    launch {
                        preRollSelected.await()
                        currentTime = Instant.fromEpochSeconds(1002)
                    }
                try {
                    assertFailsWith<StreamResolveException> {
                        extractor.extract("video", ContentHints(isExplicit = true, playbackClientOverrideId = "TVHTML5_SAMSUNG"))
                    }
                    assertTrue(preRollSelected.isCompleted)
                    assertEquals(Instant.fromEpochSeconds(1002), currentTime)
                } finally {
                    advanceClock.cancelAndJoin()
                    tube.close()
                    client.close()
                }
            }
        }

    @Test
    fun tvDiscoveryRejectsABaselineThatExpiresDuringCredentialLookup() =
        runBlocking {
            var currentTime = Instant.fromEpochSeconds(1000)
            val client = jsonClient(DIRECT_RESPONSE.replace("expire=9999999999", "expire=1001"))
            val tube = InnerTube(client, retryDelay = {})
            val provider =
                object : TvBearerCredentialProvider {
                    override suspend fun getCredential(
                        videoId: String,
                        sessionGeneration: Long,
                    ): TvBearerCredential? {
                        currentTime = Instant.fromEpochSeconds(1002)
                        return null
                    }

                    override suspend fun isCredentialCurrent(credential: TvBearerCredential) = true
                }
            try {
                val extractor =
                    makeExtractor(client, tube, CountingParser(), cipherService = AudioOnlyCipherService, now = { currentTime })
                val failure =
                    assertFailsWith<StreamResolveException> {
                        extractor.extractWithAuthenticatedTvDiscovery("video", true, provider)
                    }
                assertEquals(StreamResolveException.Reason.NO_PLAYABLE_STREAM, failure.reason)
            } finally {
                tube.close()
                client.close()
            }
        }

    @Test
    fun expiryDuringAProbeReselectsALiveFormatInTheSameResponse() =
        runBlocking {
            for (ciphered in listOf(false, true)) {
                var currentTime = Instant.fromEpochSeconds(1000)
                val location =
                    if (ciphered) "\"signatureCipher\":\"synthetic\"" else "\"url\":\"https://r.googlevideo.com/videoplayback?expire=1001\""
                val response =
                    """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[
                    {"itag":141,$location,"mimeType":"audio/mp4","bitrate":256000},
                    {"itag":140,"url":"https://r.googlevideo.com/videoplayback?expire=1100","mimeType":"audio/mp4","bitrate":128000,"contentLength":100}]}}"""
                var probes = 0
                val engine =
                    MockEngine { request ->
                        if (request.method == HttpMethod.Head) {
                            probes++
                            currentTime = Instant.fromEpochSeconds(1002)
                            respond("", HttpStatusCode.OK, headersOf(HttpHeaders.ContentLength, "1234"))
                        } else {
                            respond(response, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                        }
                    }
                val client = HttpClient(engine)
                val tube = InnerTube(client, retryDelay = {})
                val cipher =
                    object : ExtractionCipherService by AudioOnlyCipherService {
                        override suspend fun processFormats(
                            playerUrl: String,
                            formats: List<PlayerResponse.StreamingData.Format>,
                        ) = formats.map {
                            if (it.itag == 141) it.copy(url = "https://r.googlevideo.com/videoplayback?expire=1001") else it
                        }
                    }
                try {
                    val stream =
                        makeExtractor(client, tube, CountingParser(), IosFallback, cipher, now = { currentTime })
                            .extract(
                                "video",
                                ContentHints(playbackClientOverrideId = "IOS".takeUnless { ciphered }),
                                audioQuality = AudioQuality.HIGH,
                            )
                    assertEquals(140, stream?.itag)
                    assertEquals(Instant.fromEpochSeconds(1100), stream?.expiresAt)
                    assertEquals(1, probes)
                } finally {
                    tube.close()
                    client.close()
                    engine.close()
                }
            }
        }

    @Test
    fun rejectedFirstResponseStillRequestsTheNextClient() =
        runBlocking {
            for (firstUrl in listOf("https://r.googlevideo.com/videoplayback?expire=900", "https://r.googlevideo.com/invalid")) {
                val requests = mutableListOf<String>()
                val engine =
                    MockEngine { request ->
                        val clientName =
                            Json
                                .parseToJsonElement((request.body as TextContent).text)
                                .jsonObject["context"]!!
                                .jsonObject["client"]!!
                                .jsonObject["clientName"]!!
                                .jsonPrimitive.content
                        requests += clientName
                        val url =
                            if (clientName ==
                                YouTubeClient.VISIONOS.clientName
                            ) {
                                firstUrl
                            } else {
                                "https://r.googlevideo.com/videoplayback?expire=1100"
                            }
                        respond(
                            """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[{"itag":140,"url":"$url","mimeType":"audio/mp4","bitrate":128000,"contentLength":100}]}}""",
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                val client = HttpClient(engine)
                val tube = InnerTube(client, retryDelay = {}).also { it.visitorData = "fixture-visitor" }
                val fallback =
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS, YouTubeClient.IOS)

                        override fun selectClients(request: ClientSelectionRequest) =
                            ClientSelectionResult(resolveClients(request.hints).map(::SelectedClient))
                    }
                try {
                    val stream =
                        makeExtractor(
                            client,
                            tube,
                            CountingParser(),
                            fallback,
                            AudioOnlyCipherService,
                            now = { Instant.fromEpochSeconds(1000) },
                        ).extract("video", ContentHints())
                    assertEquals(YouTubeClient.IOS.clientName, stream?.clientName)
                    assertEquals(listOf(YouTubeClient.VISIONOS.clientName, YouTubeClient.IOS.clientName), requests.distinct())
                } finally {
                    tube.close()
                    client.close()
                    engine.close()
                }
            }
        }

    @Test
    fun tvDiscoveryComparesQualityOnlyAgainstALiveBaseline() =
        runBlocking {
            for (baselineExpiry in listOf(1001L, 1100L)) {
                for (candidateBitrate in listOf(128000, 96000)) {
                    var currentTime = Instant.fromEpochSeconds(1000)
                    var bearerRequests = 0
                    val engine =
                        MockEngine { request ->
                            val bearer = request.headers[HttpHeaders.Authorization]?.startsWith("Bearer ") == true
                            if (bearer) bearerRequests++
                            val response =
                                if (bearer) {
                                    DIRECT_RESPONSE
                                        .replace(
                                            "expire=9999999999",
                                            "expire=1200",
                                        ).replace("128000", candidateBitrate.toString())
                                } else {
                                    DIRECT_RESPONSE.replace("expire=9999999999", "expire=$baselineExpiry")
                                }
                            respond(response, headers = headersOf(HttpHeaders.ContentType, "application/json"))
                        }
                    val client = HttpClient(engine)
                    val tube =
                        InnerTube(client, retryDelay = {}).also {
                            it.cookie = "SAPISID=synthetic-cookie"
                            it.visitorData = "fixture-visitor"
                        }
                    val provider =
                        object : TvBearerCredentialProvider {
                            override suspend fun getCredential(
                                videoId: String,
                                sessionGeneration: Long,
                            ): TvBearerCredential {
                                currentTime = Instant.fromEpochSeconds(1002)
                                return TvBearerCredential("synthetic-bearer", "TVHTML5", Clock.System.now() + 1.hours, sessionGeneration)
                            }

                            override suspend fun isCredentialCurrent(credential: TvBearerCredential) = true
                        }
                    try {
                        val stream =
                            makeExtractor(client, tube, CountingParser(), cipherService = AudioOnlyCipherService, now = { currentTime })
                                .extractWithAuthenticatedTvDiscovery("video", true, provider)
                        val expiredBaseline = baselineExpiry == 1001L
                        assertEquals(if (expiredBaseline) candidateBitrate else 128000, stream?.bitrate)
                        assertEquals(Instant.fromEpochSeconds(if (expiredBaseline) 1200 else baselineExpiry), stream?.expiresAt)
                        assertEquals(1, bearerRequests)
                    } finally {
                        tube.close()
                        client.close()
                        engine.close()
                    }
                }
            }
        }

    private fun extractor(
        client: HttpClient,
        fallback: com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy = DirectFallback,
    ): InnerTubeExtractor = makeExtractor(client, InnerTube(client, retryDelay = {}), CountingParser(), fallback)

    private fun makeExtractor(
        client: HttpClient,
        innerTube: InnerTube,
        parser: YtConfigParser,
        fallback: com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy = DirectFallback,
        cipherService: ExtractionCipherService = YouTubeCipherService(client),
        tvBearerProviderTimeoutMs: Long = 8_000,
        now: () -> Instant = { Clock.System.now() },
        extractionTimeBudgetMs: Long = 30_000,
        logger: InnerTubeLogger = InnerTubeLogger.NONE,
    ): InnerTubeExtractor =
        InnerTubeExtractor(
            configParser = parser,
            clientDirector = PlayerClientDirector(innerTube, fallback, NoTokenProvider, now = now),
            cipherService = cipherService,
            innerTube = innerTube,
            tvBearerProviderTimeoutMs = tvBearerProviderTimeoutMs,
            now = now,
            extractionTimeBudgetMs = extractionTimeBudgetMs,
            logger = logger,
        )

    private fun jsonClient(body: String) =
        HttpClient(
            MockEngine {
                respond(body, HttpStatusCode.OK, headersOf("Content-Type", "application/json"))
            },
        ) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }

    private class CountingParser(
        private val playerUrl: String = "https://www.youtube.com/s/player/test/base.js",
        /** A real signed-out watch page issues a new visitor, which makes a refreshed config's player request differ. */
        private val freshVisitorPerFetch: Boolean = false,
    ) : YtConfigParser {
        var calls = 0

        override suspend fun fetchConfig(
            videoId: String,
            useLoginCookies: Boolean,
        ): PlayerConfig {
            calls++
            delay(1)
            return PlayerConfig(playerUrl, 123, "watch-visitor-$calls".takeIf { freshVisitorPerFetch }, null)
        }
    }

    private object DirectFallback : com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS)

        // These transport fixtures choose clients without catalog capability or token policy.
        override fun selectClients(request: ClientSelectionRequest) =
            ClientSelectionResult(resolveClients(request.hints).map(::SelectedClient))
    }

    private object ProgressiveFallback : ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.IOS_PRODUCER)

        override fun selectClients(request: ClientSelectionRequest) =
            ClientSelectionResult(
                listOf(SelectedClient(YouTubeClient.IOS_PRODUCER, PlaybackClientCatalog.findManifest("IOS_PRODUCER"))),
            )
    }

    private object WebRemixFallback : com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.WEB_REMIX)

        // Like the catalog, keep the token-minting client out of the config-free fast path.
        override fun selectClients(request: com.metrolist.innertubex.extraction.strategy.ClientSelectionRequest) =
            if (request.fastPathOnly) {
                com.metrolist.innertubex.extraction.strategy
                    .ClientSelectionResult(emptyList())
            } else {
                ClientSelectionResult(resolveClients(request.hints).map(::SelectedClient))
            }
    }

    private object IosFallback : com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.IOS)

        // These transport fixtures choose clients without catalog capability or token policy.
        override fun selectClients(request: ClientSelectionRequest) =
            ClientSelectionResult(resolveClients(request.hints).map(::SelectedClient))
    }

    private object NoTokenProvider : TokenProvider {
        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ) = null
    }

    private object NTransformCipherService : ExtractionCipherService {
        override suspend fun initialize() {}

        override suspend fun preloadPlayerCode(playerUrl: String) {}

        override suspend fun prewarmEjs() {}

        override suspend fun processFormats(
            playerUrl: String,
            formats: List<PlayerResponse.StreamingData.Format>,
        ): List<PlayerResponse.StreamingData.Format> =
            formats.map { format -> format.copy(url = format.url?.replace("n=source", "n=solved")) }
    }

    private class RejectingVideoNTransformCipherService : ExtractionCipherService {
        var itags = emptyList<Int>()

        override suspend fun initialize() {}

        override suspend fun preloadPlayerCode(playerUrl: String) {}

        override suspend fun prewarmEjs() {}

        override suspend fun processFormats(
            playerUrl: String,
            formats: List<PlayerResponse.StreamingData.Format>,
        ): List<PlayerResponse.StreamingData.Format> {
            itags = formats.map { it.itag }
            return formats.map { format ->
                when {
                    format.isAudio -> format.copy(url = format.url?.replace("n=source", "n=solved"))
                    format.url?.contains("n=source") == true -> format.copy(url = null)
                    else -> format
                }
            }
        }
    }

    private object AudioOnlyCipherService : ExtractionCipherService {
        override suspend fun initialize() {}

        override suspend fun preloadPlayerCode(playerUrl: String) {}

        override suspend fun prewarmEjs() {}

        override suspend fun processFormats(
            playerUrl: String,
            formats: List<PlayerResponse.StreamingData.Format>,
        ): List<PlayerResponse.StreamingData.Format> = formats.filter(PlayerResponse.StreamingData.Format::isAudio)
    }

    private class RecordingCipherService(
        private val solvedQuery: String = "",
    ) : ExtractionCipherService {
        val calls = mutableListOf<List<Int>>()

        override suspend fun initialize() {}

        override suspend fun preloadPlayerCode(playerUrl: String) {}

        override suspend fun prewarmEjs() {}

        override suspend fun processFormats(
            playerUrl: String,
            formats: List<PlayerResponse.StreamingData.Format>,
        ): List<PlayerResponse.StreamingData.Format> {
            calls += formats.map { it.itag }
            return formats.map { format ->
                format.copy(url = format.url ?: "https://r.googlevideo.com/videoplayback?itag=${format.itag}$solvedQuery")
            }
        }
    }

    private companion object {
        val DIRECT_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"video","title":"Track title","author":"Artist","channelId":"channel","lengthSeconds":"60","musicVideoType":"MUSIC_VIDEO_TYPE_ATV","viewCount":"42","thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/vi/video/default.jpg","width":120,"height":90}]}},"playerConfig":{"audioConfig":{"loudnessDb":-5.0,"perceptualLoudnessDb":-8.5}},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback?expire=9999999999","mimeType":"audio/webm; codecs=\"opus\"","bitrate":128000}]}}
            """.trimIndent()
        val PROGRESSIVE_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"streamingData":{"formats":[{"itag":18,"url":"https://r.googlevideo.com/videoplayback?expire=9999999999","mimeType":"video/mp4; codecs=\"avc1.42001E, mp4a.40.2\"","bitrate":312854,"width":640,"height":360,"audioSampleRate":44100,"audioQuality":"AUDIO_QUALITY_LOW"}]}}
            """.trimIndent()
        val VIDEO_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback","mimeType":"audio/webm","bitrate":128000},{"itag":136,"url":"https://r.googlevideo.com/videoplayback","mimeType":"video/mp4; codecs=\"avc1\"","bitrate":1000000,"width":1280,"height":720},{"itag":247,"url":"https://r.googlevideo.com/videoplayback","mimeType":"video/webm; codecs=\"vp9\"","bitrate":2000000,"width":1920,"height":1080},{"itag":313,"url":"https://r.googlevideo.com/videoplayback","mimeType":"video/webm; codecs=\"vp9\"","bitrate":10000000,"width":3840,"height":2160}]}}
            """.trimIndent()
        val HIGH_QUALITY_CIPHER_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback","mimeType":"audio/webm; codecs=\"opus\"","bitrate":128000,"audioChannels":2},{"itag":141,"signatureCipher":"url=https%3A%2F%2Fr.googlevideo.com%2Fvideoplayback&sp=sig&s=encrypted","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","bitrate":256000,"audioChannels":2}]}}
            """.trimIndent()
        val CIPHERED_VIDEO_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback","mimeType":"audio/webm","bitrate":128000},{"itag":136,"signatureCipher":"url=https%3A%2F%2Fr.googlevideo.com%2Fvideoplayback&sp=sig&s=encrypted","mimeType":"video/mp4; codecs=\"avc1\"","bitrate":1000000,"width":1280,"height":720}]}}
            """.trimIndent()
        val PROGRESSIVE_AND_ADAPTIVE_VIDEO_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"streamingData":{"formats":[{"itag":22,"url":"https://r.googlevideo.com/videoplayback?stream=progressive","mimeType":"video/mp4; codecs=\"avc1\"","bitrate":5000000,"width":1280,"height":720}],"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback?stream=audio","mimeType":"audio/webm","bitrate":128000},{"itag":136,"url":"https://r.googlevideo.com/videoplayback?stream=adaptive","mimeType":"video/mp4; codecs=\"avc1\"","bitrate":1000000,"width":1280,"height":720}]}}
            """.trimIndent()
        val PROGRESSIVE_VIDEO_FALLBACK_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"streamingData":{"formats":[{"itag":22,"url":"https://r.googlevideo.com/videoplayback?stream=progressive","mimeType":"video/mp4; codecs=\"avc1\"","bitrate":5000000,"width":1280,"height":720}],"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback?stream=audio","mimeType":"audio/webm","bitrate":128000}]}}
            """.trimIndent()
        val BOUNDED_VIDEO_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback?stream=audio","mimeType":"audio/webm","bitrate":128000,"contentLength":1234},{"itag":136,"url":"https://r.googlevideo.com/videoplayback?stream=video","mimeType":"video/mp4; codecs=\"avc1\"","bitrate":1000000,"width":1280,"height":720}]}}
            """.trimIndent()

        val UNPLAYABLE_RESPONSE =
            """
            {"playabilityStatus":{"status":"UNPLAYABLE","reason":"unavailable"}}
            """.trimIndent()

        val SABR_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"video","lengthSeconds":"60"},"streamingData":{"serverAbrStreamingUrl":"https://r.googlevideo.com/videoplayback?sabr=1","adaptiveFormats":[{"itag":140,"mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","bitrate":128000,"contentLength":1234,"lastModified":"100","approxDurationMs":"60000"},{"itag":160,"mimeType":"video/mp4; codecs=\"avc1\"","bitrate":100000,"width":256,"height":144,"contentLength":2345,"lastModified":"200"}]},"playerConfig":{"mediaCommonConfig":{"mediaUstreamerRequestConfig":{"videoPlaybackUstreamerConfig":"AQID"}}}}
            """.trimIndent()
    }
}
