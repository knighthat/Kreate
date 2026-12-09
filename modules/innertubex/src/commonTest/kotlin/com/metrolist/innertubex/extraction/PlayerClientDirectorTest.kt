package com.metrolist.innertubex.extraction

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.extraction.strategy.AuthenticationPolicy
import com.metrolist.innertubex.extraction.strategy.ClientFailureKind
import com.metrolist.innertubex.extraction.strategy.ClientFallbackStrategy
import com.metrolist.innertubex.extraction.strategy.ClientHealthMonitor
import com.metrolist.innertubex.extraction.strategy.ClientHealthScope
import com.metrolist.innertubex.extraction.strategy.ClientSelectionRequest
import com.metrolist.innertubex.extraction.strategy.ClientSelectionResult
import com.metrolist.innertubex.extraction.strategy.ContentAwareFallbackStrategy
import com.metrolist.innertubex.extraction.strategy.InMemoryClientHealthMonitor
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.innertubex.extraction.strategy.PlaybackTransportPreference
import com.metrolist.innertubex.extraction.strategy.PoTokenProviderKind
import com.metrolist.innertubex.extraction.strategy.PoTokenRequirement
import com.metrolist.innertubex.extraction.strategy.SelectedClient
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class PlayerClientDirectorTest {
    @Test
    fun remixSabrAudioPrecedesWebForNormalAndExplicitTracks() {
        for (explicit in listOf(false, true)) {
            val selection =
                ContentAwareFallbackStrategy()
                    .selectClients(
                        ClientSelectionRequest(
                            hints = ContentHints(isExplicit = explicit, sabrFirst = true),
                            authenticated = true,
                            availablePoTokenProviders = PoTokenProviderKind.entries.toSet(),
                            webViewAvailable = true,
                            transportPreference = PlaybackTransportPreference.SABR,
                        ),
                    ).candidates
                    .map { it.manifest?.id }
            assertTrue(selection.indexOf("WEB_REMIX_SABR") >= 0)
            assertTrue(selection.indexOf("WEB_REMIX_SABR") < selection.indexOf("WEB_SABR"), selection.toString())
        }
    }

    @Test
    fun automaticRemixSabrTriesTokenizedThenUntokenizedProfiles() =
        runBlocking {
            for (tokenAvailable in listOf(true, false)) {
                for (excluded in listOf(emptySet(), setOf("WEB_REMIX_SABR__po"))) {
                    var mints = 0
                    val client = client { TOKEN_PLAYER_RESPONSE }
                    val tube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
                    val tokens =
                        object : TokenProvider {
                            override val capabilities = TokenProviderCapabilities(PoTokenProviderKind.entries.toSet(), usesWebView = true)

                            override suspend fun getPoToken(
                                videoId: String,
                                visitorData: String,
                                cookie: String?,
                            ): PoTokenResult? {
                                mints++
                                return if (tokenAvailable) PoTokenResult("", "fixture-gvs", visitorData) else null
                            }
                        }
                    try {
                        val director =
                            PlayerClientDirector(tube, fixed(checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX_SABR"))), tokens)
                        val response =
                            director
                                .fetchPlayerResponses(
                                    "video",
                                    PlayerConfig("player.js", null, null, null),
                                    ContentHints(),
                                    excludedClients = excluded,
                                ).playableResponses
                                .single()
                        val expectsToken = tokenAvailable && excluded.isEmpty()
                        assertEquals(if (expectsToken) "WEB_REMIX_SABR__po" else "WEB_REMIX_SABR__nopo", response.profileId)
                        assertEquals(if (excluded.isEmpty()) 1 else 0, mints)
                    } finally {
                        client.close()
                    }
                }
            }
        }

    @Test
    fun forcedGvsOnlyMintOverlapsPlayerAndRejectsInvalidBindings() =
        runBlocking {
            for (outcome in listOf("valid", "missing", "wrong-visitor", "empty-gvs")) {
                val playerStarted = CompletableDeferred<Unit>()
                val tokenStarted = CompletableDeferred<Unit>()
                val client =
                    HttpClient(
                        MockEngine {
                            playerStarted.complete(Unit)
                            tokenStarted.await()
                            respond(PLAYER_RESPONSE, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                        },
                    ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
                val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
                val provider =
                    object : TokenProvider {
                        override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                        override suspend fun getPoToken(
                            videoId: String,
                            visitorData: String,
                            cookie: String?,
                        ): PoTokenResult? {
                            tokenStarted.complete(Unit)
                            playerStarted.await()
                            return when (outcome) {
                                "missing" -> null
                                "wrong-visitor" -> PoTokenResult("", "fixture-gvs", "other-visitor")
                                "empty-gvs" -> PoTokenResult("fixture-player", "", visitorData)
                                else -> PoTokenResult("", "fixture-gvs", visitorData)
                            }
                        }
                    }
                try {
                    val director =
                        PlayerClientDirector(innerTube, fixed(checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))), provider)
                    val batch =
                        withTimeout(2_000) {
                            director.fetchPlayerResponses(
                                "video",
                                PlayerConfig("player.js", null, null, null),
                                ContentHints(playbackClientOverrideId = "WEB_REMIX"),
                            )
                        }
                    if (outcome == "valid") {
                        assertEquals("fixture-gvs", batch.playableResponses.single().streamingDataPoToken)
                    } else {
                        assertTrue(batch.playableResponses.isEmpty())
                        assertEquals("po_token_unavailable", batch.attempts.single().outcome)
                    }
                    assertEquals(1, (client.engine as MockEngine).requestHistory.size)
                } finally {
                    client.close()
                }
            }
        }

    @Test
    fun disabledAutomaticTransportsDoNotRequestPlayersOrTokens() =
        runBlocking {
            var requests = 0
            var tokenRequests = 0
            val client =
                client {
                    requests++
                    PLAYER_RESPONSE
                }
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(PoTokenProviderKind.entries.toSet(), usesWebView = true)

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? {
                        tokenRequests++
                        return null
                    }
                }
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" },
                    ContentAwareFallbackStrategy(),
                    provider,
                )
            val excluded =
                PlaybackClientCatalog.manifests
                    .filterNot {
                        it.client.useSabr || requiresBoundedMediaRange(it.client.clientName)
                    }.map { it.id }
                    .toSet()
            val batch =
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("player.js", null, null, null),
                    ContentHints().withStreamCapabilities(allowHls = false, allowSabr = false, allowBoundedRange = false),
                    excludedClients = excluded,
                )
            assertTrue(batch.playableResponses.isEmpty())
            assertTrue(batch.attempts.isNotEmpty())
            assertEquals(0, requests)
            assertEquals(0, tokenRequests)
            client.close()
        }

    @Test
    fun exhaustedRetryBudgetDoesNotPenalizeClientHealth() =
        runBlocking {
            var requests = 0
            val client =
                client {
                    requests++
                    PLAYER_RESPONSE
                }
            val original = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))
            val manifest =
                original.copy(
                    poTokens =
                        original.poTokens.copy(
                            player = original.poTokens.gvs.copy(requirement = PoTokenRequirement.OPTIONAL),
                        ),
                )
            val failures = mutableListOf<ClientFailureKind>()
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ) = PoTokenResult("player-token", "stream-token", visitorData)
                }
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" },
                    fixed(manifest),
                    provider,
                    clientHealthMonitor =
                        object : ClientHealthMonitor {
                            override fun recordFailure(
                                clientId: String,
                                kind: ClientFailureKind,
                                scope: ClientHealthScope?,
                            ) {
                                failures += kind
                            }
                        },
                )
            val budget = PlayerRequestBudget(1)
            val batch =
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("player.js", null, null, null),
                    ContentHints(),
                    requestBudget = budget,
                )
            assertEquals(1, requests)
            assertEquals(0, budget.remaining)
            assertTrue(batch.playableResponses.isEmpty())
            assertTrue(batch.requestFailures.isEmpty())
            assertTrue(batch.failures.isEmpty())
            assertTrue(failures.isEmpty())
            assertEquals("request_budget_exhausted", batch.attempts.single().outcome)
            client.close()
        }

    @Test
    fun videoSpecificFailuresDoNotDemoteClientsAcrossVideos() =
        runBlocking {
            for (status in listOf("ERROR", "VIDEO_UNAVAILABLE", "LIVE_STREAM_OFFLINE", "UNPLAYABLE")) {
                var response = """{"playabilityStatus":{"status":"$status"}}"""
                val client = client { response }
                try {
                    val health = InMemoryClientHealthMonitor(nowMs = { 0L })
                    val manifest = checkNotNull(PlaybackClientCatalog.findManifest("VISIONOS"))
                    val hints = ContentHints(isLive = status == "LIVE_STREAM_OFFLINE")
                    val scope = ClientHealthScope.from(hints, authenticated = false)
                    val director = PlayerClientDirector(InnerTube(client), fixed(manifest), NoTokenProvider, health)
                    repeat(2) {
                        val batch = director.fetchPlayerResponses("unavailable-$it", PlayerConfig("player.js", null, null, null), hints)
                        assertEquals(status, batch.failures.single().status)
                    }
                    val adjustment = health.scoreAdjustment(manifest.id, scope)
                    assertEquals(0, adjustment, status)
                    response = PLAYER_RESPONSE
                    val next = director.fetchPlayerResponses("available", PlayerConfig("player.js", null, null, null), hints)
                    assertEquals(1, next.playableResponses.size)
                    assertEquals(adjustment, health.scoreAdjustment(manifest.id, scope), "only the host clears media cooldowns")
                } finally {
                    client.close()
                }
            }
        }

    @Test
    fun contentSpecificUnplayableReasonsDoNotDemoteUnrelatedPlayback() =
        runBlocking {
            for (reason in listOf("Not available in your country", "Private video", "Requires a paid membership")) {
                var response = """{"playabilityStatus":{"status":"UNPLAYABLE","reason":"$reason"}}"""
                val client = client { response }
                val innerTube = InnerTube(client, retryDelay = {})
                try {
                    val health = InMemoryClientHealthMonitor(nowMs = { 0L })
                    val manifest = checkNotNull(PlaybackClientCatalog.findManifest("VISIONOS"))
                    val scope = ClientHealthScope.from(ContentHints(), authenticated = false)
                    val director = PlayerClientDirector(innerTube, fixed(manifest), NoTokenProvider, health)
                    repeat(2) {
                        val batch = director.fetchPlayerResponses("denied-$it", PlayerConfig("player.js", null, null, null), ContentHints())
                        assertEquals(reason, batch.failures.single().reason)
                    }
                    assertEquals(0, health.scoreAdjustment(manifest.id, scope), reason)
                    response = PLAYER_RESPONSE
                    assertEquals(
                        1,
                        director
                            .fetchPlayerResponses("available", PlayerConfig("player.js", null, null, null), ContentHints())
                            .playableResponses
                            .size,
                    )
                } finally {
                    innerTube.close()
                    client.close()
                }
            }
        }

    @Test
    fun transportFailuresAndCdnCooldownsStillDemoteClients() =
        runBlocking {
            var status = HttpStatusCode.ServiceUnavailable
            val client =
                HttpClient(
                    MockEngine {
                        respond(PLAYER_RESPONSE, status, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {})
            try {
                val health = InMemoryClientHealthMonitor(nowMs = { 0L })
                val manifest = checkNotNull(PlaybackClientCatalog.findManifest("VISIONOS"))
                val scope = ClientHealthScope.from(ContentHints(), authenticated = false)
                val director = PlayerClientDirector(innerTube, fixed(manifest), NoTokenProvider, health)
                repeat(2) {
                    val batch = director.fetchPlayerResponses("failed-$it", PlayerConfig("player.js", null, null, null), ContentHints())
                    assertEquals(1, batch.requestFailures.size)
                }
                assertTrue(health.scoreAdjustment(manifest.id, scope) < -1_000)
                health.recordFailure(manifest.id, ClientFailureKind.MEDIA_FORBIDDEN, scope)
                val cooldown = health.scoreAdjustment(manifest.id, scope)
                status = HttpStatusCode.OK
                val batch = director.fetchPlayerResponses("available", PlayerConfig("player.js", null, null, null), ContentHints())
                assertEquals(1, batch.playableResponses.size)
                assertEquals(cooldown, health.scoreAdjustment(manifest.id, scope))
            } finally {
                innerTube.close()
                client.close()
            }
        }

    @Test
    fun bootstrappedVisitorIsRetainedForTokenizedResponse() =
        runBlocking {
            for (forced in listOf(false, true)) {
                val sentVisitors = mutableListOf<String?>()
                val client =
                    HttpClient(
                        MockEngine { request ->
                            val body =
                                if (request.url.encodedPath == "/sw.js_data") {
                                    ")]}'\n[[\"x\",0,[[[0,1,2,3,4,5,6,7,8,9,10,11,12,\"fresh-visitor\"]]]]]"
                                } else {
                                    sentVisitors += request.headers["X-Goog-Visitor-Id"]
                                    TOKEN_PLAYER_RESPONSE
                                }
                            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                        },
                    ) {
                        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                    }
                val innerTube = InnerTube(client, retryDelay = {})
                try {
                    val provider =
                        object : TokenProvider {
                            override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION))

                            override suspend fun getPoToken(
                                videoId: String,
                                visitorData: String,
                                cookie: String?,
                            ): PoTokenResult {
                                assertEquals("fresh-visitor", visitorData)
                                return PoTokenResult("fixture-player", "fixture-gvs", visitorData)
                            }
                        }
                    val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_SABR"))
                    val director =
                        PlayerClientDirector(
                            innerTube,
                            fixed(manifest),
                            provider,
                            now = { Instant.fromEpochSeconds(1_000) },
                        )
                    val result =
                        director
                            .fetchPlayerResponses(
                                "video",
                                PlayerConfig("player.js", null, null, null),
                                ContentHints(playbackClientOverrideId = manifest.id.takeIf { forced }),
                            ).playableResponses
                            .single()

                    assertEquals(if (forced) listOf("fresh-visitor") else listOf(null, "fresh-visitor"), sentVisitors)
                    assertEquals(sentVisitors.last(), result.visitorData)
                    assertEquals(1_000L, result.responseReceivedAtEpochSeconds)
                    assertEquals("fixture-gvs", result.streamingDataPoToken)
                } finally {
                    innerTube.close()
                    client.close()
                }
            }
        }

    @Test
    fun responseReceiptSurvivesTokenMintAndCachedReplay() =
        runBlocking {
            var requests = 0
            var tokenRequests = 0
            var clock = Instant.fromEpochSeconds(1_000)
            val decoded = CompletableDeferred<Unit>()
            val client =
                client {
                    requests++
                    PLAYER_RESPONSE
                }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "fixture-visitor" }
            try {
                val provider =
                    object : TokenProvider {
                        override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                        override suspend fun getPoToken(
                            videoId: String,
                            visitorData: String,
                            cookie: String?,
                        ): PoTokenResult {
                            tokenRequests++
                            decoded.await()
                            clock = Instant.fromEpochSeconds(1_020)
                            return PoTokenResult("", "fixture-gvs", visitorData)
                        }
                    }
                val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))
                val director =
                    PlayerClientDirector(
                        innerTube,
                        fixed(manifest),
                        provider,
                        logger =
                            InnerTubeLogger { event ->
                                if (event.message == "player response decoded") {
                                    clock = Instant.fromEpochSeconds(1_010)
                                    decoded.complete(Unit)
                                }
                            },
                        now = { clock },
                    )
                val budget = PlayerRequestBudget(3)

                suspend fun fetch() =
                    director
                        .fetchPlayerResponses(
                            "video",
                            PlayerConfig("player.js", null, null, null),
                            ContentHints(playbackClientOverrideId = manifest.id),
                            requestBudget = budget,
                        ).playableResponses
                        .single()

                val initial = fetch()
                assertEquals(1_020L, clock.epochSeconds)
                assertEquals(1_000L, initial.responseReceivedAtEpochSeconds)
                clock = Instant.fromEpochSeconds(2_000)
                val replay = fetch()
                assertEquals(1_000L, replay.responseReceivedAtEpochSeconds)
                assertEquals(initial.visitorData, replay.visitorData)
                assertEquals("fixture-visitor", replay.visitorData)
                assertEquals("fixture-gvs", replay.streamingDataPoToken)
                assertEquals(1, requests)
                assertEquals(1, tokenRequests)
                assertEquals(2, budget.remaining)
            } finally {
                innerTube.close()
                client.close()
            }
        }

    @Test
    fun embeddedConfigVisitorOverridesSessionVisitor() =
        runBlocking {
            val sentVisitors = mutableListOf<String?>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        sentVisitors += request.headers["X-Goog-Visitor-Id"]
                        respond(PLAYER_RESPONSE, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "session-visitor" }
            val embedded = fixed(checkNotNull(PlaybackClientCatalog.findManifest("WEB_EMBEDDED_PLAYER")))

            PlayerClientDirector(innerTube, embedded, NoTokenProvider)
                .fetchPlayerResponses("video", PlayerConfig("player.js", 1, "embed-visitor", null, "flags"), ContentHints())
            PlayerClientDirector(innerTube, embedded, NoTokenProvider)
                .fetchPlayerResponses("video", PlayerConfig("player.js", 1, "page-visitor", null), ContentHints())

            assertEquals(listOf<String?>("embed-visitor", "session-visitor"), sentVisitors)
            client.close()
        }

    @Test
    fun videoRequestsPreferSabrTransport() =
        runBlocking {
            val client = client { PLAYER_RESPONSE }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("VISIONOS"))
            val preferences = mutableListOf<PlaybackTransportPreference>()
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" },
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                        override fun selectClients(request: ClientSelectionRequest): ClientSelectionResult {
                            preferences += request.transportPreference
                            return ClientSelectionResult(listOf(SelectedClient(manifest.client, manifest)))
                        }
                    },
                    NoTokenProvider,
                )

            listOf(ContentHints(wantVideo = true), ContentHints()).forEach {
                director.fetchPlayerResponses("video", PlayerConfig("player.js", null, null, null), it)
            }

            assertEquals(listOf(PlaybackTransportPreference.SABR, PlaybackTransportPreference.AUTO), preferences)
            client.close()
        }

    @Test
    fun authenticatedPremiumManualOverrideSkipsTokenMinting() =
        runBlocking {
            val client = client { PLAYER_RESPONSE }
            val innerTube =
                InnerTube(client, retryDelay = {}).also {
                    it.cookie = "SAPISID=synthetic-session"
                    it.visitorData = "synthetic-visitor"
                }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))
            var selectionRequest: ClientSelectionRequest? = null
            var tokenRequests = 0
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? {
                        tokenRequests++
                        return null
                    }
                }
            val director =
                PlayerClientDirector(
                    innerTube,
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                        override fun selectClients(request: ClientSelectionRequest): ClientSelectionResult {
                            selectionRequest = request
                            return ClientSelectionResult(listOf(SelectedClient(manifest.client, manifest)))
                        }
                    },
                    tokenProvider,
                )

            val result =
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("player.js", null, null, null),
                    ContentHints(playbackClientOverrideId = "WEB_REMIX").withPremium(),
                )

            assertTrue(selectionRequest?.premium == true)
            assertEquals(0, tokenRequests)
            assertEquals("WEB_REMIX", result.playableResponses.single().clientName)
            client.close()
        }

    @Test
    fun signedOutPremiumHintStillRequiresPoToken() =
        runBlocking {
            val client = client { PLAYER_RESPONSE }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))
            val director = PlayerClientDirector(InnerTube(client, retryDelay = {}), fixed(manifest), NoTokenProvider)

            val result =
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("player.js", null, null, null),
                    ContentHints(playbackClientOverrideId = "WEB_REMIX").withPremium(),
                )

            assertTrue(result.playableResponses.isEmpty())
            client.close()
        }

    @Test
    fun premiumHintDoesNotBypassTokensForAnonymousOnlyClient() =
        runBlocking {
            val client = client { PLAYER_RESPONSE }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.cookie = "SAPISID=synthetic-session" }
            val anonymousClient = YouTubeClient.VISIONOS_0_1
            val sourceManifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))
            val manifest =
                sourceManifest.copy(
                    id = "SYNTHETIC_ANONYMOUS",
                    client = anonymousClient,
                    authentication = AuthenticationPolicy.UNSUPPORTED,
                    request = sourceManifest.request.copy(signatureTimestamp = anonymousClient.useSignatureTimestamp, cookies = false),
                )
            val director = PlayerClientDirector(innerTube, fixed(manifest), NoTokenProvider)

            val result =
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("player.js", null, null, null),
                    ContentHints().withPremium(),
                )

            assertTrue(result.playableResponses.isEmpty())
            client.close()
        }

    @Test
    fun requiredPoTokenIsBoundToTheCorrectVisitorAndBinding() =
        runBlocking {
            val client = client { TOKEN_PLAYER_RESPONSE }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
            var receivedVisitor = ""
            val provider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(
                            setOf(PoTokenProviderKind.WEB_BOTGUARD, PoTokenProviderKind.WEBPAGE_ATTESTATION),
                            usesWebView = true,
                        )

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        receivedVisitor = visitorData
                        return PoTokenResult("player-token", "stream-token", visitorData)
                    }
                }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_SABR"))
            val director = PlayerClientDirector(innerTube, fixed(manifest), provider)
            val result =
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("https://www.youtube.com/s/player/x/base.js", null, null, null),
                    ContentHints(playbackClientOverrideId = "WEB_SABR"),
                )

            assertEquals("visitor", receivedVisitor)
            assertEquals("stream-token", result.playableResponses.single().streamingDataPoToken)
            client.close()
        }

    @Test
    fun incompatibleProviderDoesNotStartAnUnusedOverlappedMint() =
        runBlocking {
            var tokenRequests = 0
            val client = client { TOKEN_PLAYER_RESPONSE }
            try {
                val provider =
                    object : TokenProvider {
                        override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                        override suspend fun getPoToken(
                            videoId: String,
                            visitorData: String,
                            cookie: String?,
                        ): PoTokenResult? {
                            tokenRequests++
                            return null
                        }
                    }
                val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_SABR"))
                val innerTube = InnerTube(client).also { it.visitorData = "visitor" }
                val budget = PlayerRequestBudget(2)
                val batch =
                    PlayerClientDirector(innerTube, fixed(manifest), provider)
                        .fetchPlayerResponses("video", PlayerConfig("player.js", null, null, null), ContentHints(), requestBudget = budget)

                assertEquals(0, tokenRequests)
                assertEquals(1, budget.remaining)
                assertTrue(batch.playableResponses.isEmpty())
                assertTrue(batch.requestFailures.isEmpty())
                assertEquals("po_token_unavailable", batch.attempts.single().outcome)
                assertFalse(budget.isTokenUnavailable(PoTokenRequestKey("video", "visitor", null)))
            } finally {
                client.close()
            }
        }

    @Test
    fun tokenVisitorChangeCancelsOverlappedRequestBeforeAcceptingResponse() =
        runBlocking {
            for (responseDecodedBeforeVisitorChange in listOf(false, true)) {
                val playerReadyForVisitorChange = CompletableDeferred<Unit>()
                val visitorChanged = CompletableDeferred<Unit>()
                var requests = 0
                val client =
                    HttpClient(
                        MockEngine {
                            requests++
                            if (!responseDecodedBeforeVisitorChange) {
                                playerReadyForVisitorChange.complete(Unit)
                                visitorChanged.await()
                            }
                            respond(PLAYER_RESPONSE, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                        },
                    ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
                try {
                    val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "old-visitor" }
                    val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))
                    val provider =
                        object : TokenProvider {
                            override val capabilities =
                                TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD), usesWebView = true)

                            override suspend fun getPoToken(
                                videoId: String,
                                visitorData: String,
                                cookie: String?,
                            ): PoTokenResult {
                                playerReadyForVisitorChange.await()
                                innerTube.visitorData = "new-visitor"
                                visitorChanged.complete(Unit)
                                return PoTokenResult("player", "stream", visitorData)
                            }
                        }
                    val director =
                        PlayerClientDirector(
                            innerTube,
                            fixed(manifest),
                            provider,
                            logger =
                                InnerTubeLogger { event ->
                                    if (responseDecodedBeforeVisitorChange && event.message == "player response decoded") {
                                        playerReadyForVisitorChange.complete(Unit)
                                    }
                                },
                        )
                    withTimeout(5_000) {
                        assertFailsWith<CancellationException>("responseDecodedBeforeVisitorChange=$responseDecodedBeforeVisitorChange") {
                            director.fetchPlayerResponses(
                                "video",
                                PlayerConfig("player.js", null, null, null),
                                ContentHints(playbackClientOverrideId = "WEB_REMIX"),
                            )
                        }
                    }
                    assertEquals(1, requests)
                } finally {
                    client.close()
                }
            }
        }

    @Test
    fun visitorFetchedForOneClientDoesNotAbortTheRestOfTheBatch() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine { request ->
                        val body =
                            when {
                                request.url.encodedPath == "/sw.js_data" -> {
                                    ")]}'\n[[\"x\",0,[[[0,1,2,3,4,5,6,7,8,9,10,11,12,\"fresh-visitor\"]]]]]"
                                }

                                // A playable Web SABR response still needs a GVS token, which triggers the visitor fetch.
                                request.headers["X-YouTube-Client-Name"] == YouTubeClient.WEB_SABR.clientId -> {
                                    TOKEN_PLAYER_RESPONSE
                                }

                                else -> {
                                    PLAYER_RESPONSE
                                }
                            }
                        respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(client, retryDelay = {})
            val provider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(
                            setOf(PoTokenProviderKind.WEB_BOTGUARD, PoTokenProviderKind.WEBPAGE_ATTESTATION),
                            usesWebView = true,
                        )

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? = null
                }
            val manifests = listOf("WEB_SABR", "VISIONOS").map { checkNotNull(PlaybackClientCatalog.findManifest(it)) }
            val director =
                PlayerClientDirector(
                    innerTube,
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = manifests.map { it.client }

                        override fun selectClients(request: ClientSelectionRequest) =
                            ClientSelectionResult(manifests.map { SelectedClient(it.client, it) })
                    },
                    provider,
                )

            val result = director.fetchPlayerResponses("video", PlayerConfig("player.js", null, null, null), ContentHints())

            assertEquals("fresh-visitor", innerTube.visitorData)
            assertEquals(YouTubeClient.VISIONOS.clientName, result.playableResponses.single().clientName)
            client.close()
        }

    @Test
    fun unavailablePoTokenIsRequestedOnlyOncePerIdentityAcrossBatches() =
        runBlocking {
            for (throwFromProvider in listOf(false, true)) {
                val client = client { PLAYER_RESPONSE }
                val innerTube =
                    InnerTube(client, retryDelay = {}).also {
                        it.visitorData = "visitor"
                        it.cookie = "SAPISID=test"
                    }
                var tokenRequests = 0
                val provider =
                    object : TokenProvider {
                        override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD), usesWebView = true)

                        override suspend fun getPoToken(
                            videoId: String,
                            visitorData: String,
                            cookie: String?,
                        ): PoTokenResult? {
                            tokenRequests++
                            if (throwFromProvider) error("Provider unavailable")
                            return null
                        }
                    }
                val manifests = listOf("WEB_REMIX", "WEB_CREATOR").map { checkNotNull(PlaybackClientCatalog.findManifest(it)) }
                val failures = mutableListOf<ClientFailureKind>()
                val director =
                    PlayerClientDirector(
                        innerTube,
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) = manifests.map { it.client }

                            override fun selectClients(request: ClientSelectionRequest) =
                                ClientSelectionResult(manifests.map { SelectedClient(it.client, it) })
                        },
                        provider,
                        clientHealthMonitor =
                            object : ClientHealthMonitor {
                                override fun recordFailure(
                                    clientId: String,
                                    kind: ClientFailureKind,
                                    scope: ClientHealthScope?,
                                ) {
                                    failures += kind
                                }
                            },
                    )
                val budget = PlayerRequestBudget(12)

                suspend fun fetch() =
                    director.fetchPlayerResponses(
                        "video",
                        PlayerConfig("player.js", null, null, null),
                        ContentHints(),
                        requestBudget = budget,
                    )
                repeat(2) {
                    assertTrue(fetch().requestFailures.isEmpty())
                }
                assertEquals(1, tokenRequests)
                assertTrue(failures.isEmpty())
                innerTube.visitorData = "new-visitor"
                fetch()
                assertEquals(2, tokenRequests)
                innerTube.cookie = "SAPISID=new"
                fetch()
                assertEquals(3, tokenRequests)
                client.close()
            }
        }

    @Test
    fun failedMatchingPrefetchIsNotMintedAgain() =
        runBlocking {
            for (timeout in listOf(false, true)) {
                var tokenRequests = 0
                val provider =
                    object : TokenProvider {
                        override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                        override suspend fun getPoToken(
                            videoId: String,
                            visitorData: String,
                            cookie: String?,
                        ): PoTokenResult? {
                            tokenRequests++
                            if (timeout) delay(10_000)
                            return null
                        }
                    }
                val prefetched = withTimeoutOrNull(10) { provider.getPoToken("video", "visitor", null) }
                val prefetch = PoTokenPrefetch(PoTokenRequestKey("video", "visitor", null), CompletableDeferred(prefetched))
                val client = client { PLAYER_RESPONSE }
                val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
                val director =
                    PlayerClientDirector(innerTube, fixed(checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))), provider)
                val batch =
                    director.fetchPlayerResponses(
                        "video",
                        PlayerConfig("player.js", null, null, null),
                        ContentHints(),
                        prefetchedPoToken = prefetch,
                    )
                assertEquals(1, tokenRequests)
                assertTrue(batch.requestFailures.isEmpty())
                assertEquals("po_token_unavailable", batch.attempts.single().outcome)
                client.close()
            }
        }

    @Test
    fun mismatchedPrefetchDoesNotSuppressMintingAndCancellationPropagates() =
        runBlocking {
            var tokenRequests = 0
            val provider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? {
                        tokenRequests++
                        throw CancellationException("cancelled")
                    }
                }
            val client = client { PLAYER_RESPONSE }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "visitor" }
            val director = PlayerClientDirector(innerTube, fixed(checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX"))), provider)
            for (key in listOf(
                PoTokenRequestKey("other-video", "visitor", null),
                PoTokenRequestKey("video", "other-visitor", null),
                PoTokenRequestKey("video", "visitor", "other-cookie"),
            )) {
                assertFailsWith<CancellationException> {
                    director.fetchPlayerResponses(
                        "video",
                        PlayerConfig("player.js", null, null, null),
                        ContentHints(),
                        prefetchedPoToken = PoTokenPrefetch(key, CompletableDeferred(null)),
                    )
                }
            }
            assertEquals(3, tokenRequests)
            client.close()
        }

    @Test
    fun stalledClientTimesOutAndFallsThrough() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        requests++
                        if (request.headers["X-YouTube-Client-Name"] == YouTubeClient.VISIONOS.clientId) delay(100)
                        respond(PLAYER_RESPONSE, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {}),
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS, YouTubeClient.ANDROID_VR_1_65_10)
                    },
                    NoTokenProvider,
                    playerRequestTimeoutMs = 25,
                )
            val batch = director.fetchPlayerResponses("video", PlayerConfig("player.js", null, null, null), ContentHints())
            assertEquals(2, requests)
            assertEquals(YouTubeClient.ANDROID_VR_1_65_10.clientName, batch.playableResponses.single().clientName)
            client.close()
        }

    @Test
    fun playerResponseBodyFormatCountIsBounded() =
        runBlocking {
            val formats =
                (1..2050).joinToString(",") {
                    "{\"itag\":$it,\"url\":\"https://r.googlevideo.com/videoplayback\",\"mimeType\":\"audio/mp4\"}"
                }
            val client = client { "{\"playabilityStatus\":{\"status\":\"OK\"},\"streamingData\":{\"adaptiveFormats\":[$formats]}}" }
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {}),
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS)
                    },
                    NoTokenProvider,
                )
            assertTrue(
                director
                    .fetchPlayerResponses(
                        "video",
                        PlayerConfig("player.js", null, null, null),
                        ContentHints(),
                    ).playableResponses
                    .isEmpty(),
            )
            client.close()
        }

    @Test
    fun wrongVideoResponseIsRejectedAtThePlayerBoundary() =
        runBlocking {
            val wrongVideoResponse =
                """
                {"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"other-video"},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback","mimeType":"audio/webm","bitrate":128000}]}}
                """.trimIndent()
            val client = client { wrongVideoResponse }
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {
                    }),
                    fixed(checkNotNull(PlaybackClientCatalog.findManifest("VISIONOS_0_1"))),
                    NoTokenProvider,
                )

            val batch = director.fetchPlayerResponses("requested-video", PlayerConfig("player.js", null, null, null), ContentHints())

            assertTrue(batch.playableResponses.isEmpty())
            assertEquals("no_playable_response", batch.attempts.single().outcome)
            client.close()
        }

    @Test
    fun missingVideoIdentityRemainsCompatible() =
        runBlocking {
            val response =
                """
                {"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback","mimeType":"audio/webm","bitrate":128000}]}}
                """.trimIndent()
            val client = client { response }
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {
                    }),
                    fixed(checkNotNull(PlaybackClientCatalog.findManifest("VISIONOS_0_1"))),
                    NoTokenProvider,
                )

            val batch = director.fetchPlayerResponses("requested-video", PlayerConfig("player.js", null, null, null), ContentHints())

            assertEquals(1, batch.playableResponses.size)
            client.close()
        }

    @Test
    fun wrongVideoResponseIsRejectedForTokenizedRequests() =
        runBlocking {
            val wrongVideoResponse =
                """
                {"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"other-video"},"streamingData":{"serverAbrStreamingUrl":"https://r.googlevideo.com/videoplayback","adaptiveFormats":[{"itag":140,"mimeType":"audio/mp4","bitrate":128000}]},"playerConfig":{"mediaCommonConfig":{"mediaUstreamerRequestConfig":{"videoPlaybackUstreamerConfig":"AQID"}}}}
                """.trimIndent()
            val client = client { wrongVideoResponse }
            val innerTube = InnerTube(client, retryDelay = {}).also { it.visitorData = "synthetic-visitor" }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_SABR"))
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities = TokenProviderCapabilities(setOf(PoTokenProviderKind.WEB_BOTGUARD))

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ) = PoTokenResult("synthetic-player-token", "synthetic-stream-token", visitorData)
                }
            val director = PlayerClientDirector(innerTube, fixed(manifest), tokenProvider)

            val batch =
                director.fetchPlayerResponses(
                    "requested-video",
                    PlayerConfig("https://www.youtube.com/s/player/x/base.js", null, null, null),
                    ContentHints(playbackClientOverrideId = "WEB_SABR"),
                )

            assertTrue(batch.playableResponses.isEmpty())
            client.close()
        }

    @Test
    fun playerDiagnosticsClassifyObservedTransportFields() =
        runBlocking {
            val observedResponse =
                """
                {"playabilityStatus":{"status":"UNPLAYABLE"},"videoDetails":{"videoId":"video"},"streamingData":{"formats":[{"itag":22,"mimeType":"video/mp4","width":1280,"height":720}],"adaptiveFormats":[{"itag":140,"mimeType":"audio/mp4","bitrate":128000}],"hlsManifestUrl":"https://video.google.com/live.m3u8","dashManifestUrl":"https://video.google.com/video.mpd","serverAbrStreamingUrl":"https://r.googlevideo.com/videoplayback"},"playerConfig":{"mediaCommonConfig":{"mediaUstreamerRequestConfig":{"videoPlaybackUstreamerConfig":"AQID"}}}}
                """.trimIndent()
            val client = client { observedResponse }
            val transportLogs = mutableListOf<Map<String, String>>()
            val logger =
                InnerTubeLogger { event ->
                    if (event.message == "player response decoded") transportLogs += event.details
                }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("IOS_MUSIC"))
            val director = PlayerClientDirector(InnerTube(client, retryDelay = {}), fixed(manifest), NoTokenProvider, logger = logger)

            val batch =
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("player.js", null, null, null),
                    ContentHints(playbackClientOverrideId = "IOS_MUSIC"),
                )

            assertTrue(batch.playableResponses.isEmpty())
            val details = transportLogs.single()
            assertEquals("1", details["adaptiveFormatCount"])
            assertEquals("0", details["adaptiveDirectCount"])
            assertEquals("0", details["adaptiveCipherCount"])
            assertEquals("1", details["progressiveFormatCount"])
            assertEquals("0", details["progressiveDirectCount"])
            assertEquals("0", details["progressiveCipherCount"])
            assertEquals("true", details["hlsPresent"])
            assertEquals("true", details["dashPresent"])
            assertEquals("true", details["sabrPresent"])
            assertEquals("true", details["sabrConfigPresent"])
            assertEquals(
                "response_shape:adaptive_direct=absent,adaptive_cipher=absent,progressive_direct=absent,progressive_cipher=absent,hls=present,dash=present,sabr=present",
                batch.attempts.single().outcome,
            )
            client.close()
        }

    @Test
    fun bearerDrmMarkerRejectsCandidateBeforeFormatSelection() =
        runBlocking {
            val drmResponses =
                listOf(
                    PLAYER_RESPONSE.replace(
                        "\"adaptiveFormats\":[{\"itag\":251",
                        "\"adaptiveFormats\":[{\"drmFamilies\":[\"WIDEVINE\"],\"itag\":251",
                    ),
                    PLAYER_RESPONSE.replace(
                        "\"streamingData\":{\"adaptiveFormats\"",
                        "\"streamingData\":{\"licenseInfos\":[{\"type\":\"WIDEVINE\"}],\"adaptiveFormats\"",
                    ),
                )
            for (drmResponse in drmResponses) {
                val client = client { drmResponse }
                val innerTube = InnerTube(client, retryDelay = {})
                val manifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5"))
                val credential =
                    TvBearerCredential(
                        "synthetic-bearer",
                        manifest.id,
                        Clock.System.now().plus(1.hours),
                        innerTube.sessionSnapshot().generation,
                    )
                val director = PlayerClientDirector(innerTube, fixed(manifest), NoTokenProvider)

                val batch =
                    director.fetchPlayerResponses(
                        "video",
                        PlayerConfig("player.js", null, null, null),
                        ContentHints(),
                        tvBearerCredential = credential,
                    )

                assertTrue(batch.playableResponses.isEmpty())
                client.close()
            }
        }

    @Test
    fun bearerEmptyDrmMarkersRemainClearCandidates() =
        runBlocking {
            val clearResponses =
                listOf(
                    PLAYER_RESPONSE.replace(
                        "\"streamingData\":{\"adaptiveFormats\"",
                        "\"streamingData\":{\"licenseInfos\":null,\"drmFamilies\":[],\"adaptiveFormats\"",
                    ),
                    PLAYER_RESPONSE.replace(
                        "\"itag\":251",
                        "\"drmFamilies\":null,\"drmTrackType\":\"\",\"itag\":251",
                    ),
                )
            for (clearResponse in clearResponses) {
                val client = client { clearResponse }
                val innerTube = InnerTube(client, retryDelay = {})
                val manifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5"))
                val credential =
                    TvBearerCredential(
                        "synthetic-bearer",
                        manifest.id,
                        Clock.System.now().plus(1.hours),
                        innerTube.sessionSnapshot().generation,
                        visitorData = "bearer-visitor",
                    )
                val director =
                    PlayerClientDirector(
                        innerTube,
                        fixed(manifest),
                        NoTokenProvider,
                        now = { Instant.fromEpochSeconds(1_000) },
                    )

                val batch =
                    director.fetchPlayerResponses(
                        "video",
                        PlayerConfig("player.js", null, null, null),
                        ContentHints(),
                        tvBearerCredential = credential,
                    )

                assertEquals(1, batch.playableResponses.size)
                assertEquals("bearer-visitor", batch.playableResponses.single().visitorData)
                assertEquals(1_000L, batch.playableResponses.single().responseReceivedAtEpochSeconds)
                client.close()
            }
        }

    @Test
    fun expiredTvBearerCredentialIsRejectedBeforeRequest() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(PLAYER_RESPONSE, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                )
            val innerTube = InnerTube(client, retryDelay = {})
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5"))
            val credential = TvBearerCredential("synthetic-bearer", manifest.id, Clock.System.now(), innerTube.sessionSnapshot().generation)
            val director = PlayerClientDirector(innerTube, fixed(manifest), NoTokenProvider)

            val batch =
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("player.js", null, null, null),
                    ContentHints(),
                    tvBearerCredential = credential,
                )

            assertTrue(batch.playableResponses.isEmpty())
            assertEquals(0, requests)
            client.close()
        }

    @Test
    fun playerResponseBodyByteLimitRejectsOversizedPayload() =
        runBlocking {
            val client = client { "x".repeat(4 * 1024 * 1024 + 1) }
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {}),
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS)
                    },
                    NoTokenProvider,
                )

            val batch = director.fetchPlayerResponses("video", PlayerConfig("player.js", null, null, null), ContentHints())

            assertTrue(batch.playableResponses.isEmpty())
            assertTrue(batch.requestFailures.isNotEmpty())
            client.close()
        }

    @Test
    fun hlsResponseIsReturnedForLiveContent() =
        runBlocking {
            val client =
                client {
                    "{\"playabilityStatus\":{\"status\":\"OK\"},\"streamingData\":{\"hlsManifestUrl\":\"https://video.google.com/live.m3u8\"}}"
                }
            val director =
                PlayerClientDirector(
                    InnerTube(client, retryDelay = {}),
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS)
                    },
                    NoTokenProvider,
                )

            val batch = director.fetchPlayerResponses("video", PlayerConfig("player.js", null, null, null), ContentHints(isLive = true))

            assertEquals(1, batch.playableResponses.size)
            assertEquals(
                "https://video.google.com/live.m3u8",
                batch.playableResponses
                    .single()
                    .response.streamingData
                    ?.hlsManifestUrl,
            )
            client.close()
        }

    private fun fixed(manifest: com.metrolist.innertubex.extraction.strategy.PlaybackClientManifest) =
        object : ClientFallbackStrategy {
            override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

            override fun selectClients(request: ClientSelectionRequest) =
                ClientSelectionResult(listOf(SelectedClient(manifest.client, manifest)))
        }

    private fun client(body: () -> String) =
        HttpClient(
            MockEngine {
                respond(body(), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            },
        ) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }

    private object NoTokenProvider : TokenProvider {
        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ) = null
    }

    private companion object {
        val PLAYER_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://r.googlevideo.com/videoplayback","mimeType":"audio/webm","bitrate":128000}]}}
            """.trimIndent()
        val TOKEN_PLAYER_RESPONSE =
            """
            {"playabilityStatus":{"status":"OK"},"videoDetails":{"videoId":"video","lengthSeconds":"180"},"streamingData":{"serverAbrStreamingUrl":"https://r.googlevideo.com/videoplayback","adaptiveFormats":[{"itag":140,"mimeType":"audio/mp4","bitrate":128000,"lastModified":"1700000000000000"},{"itag":160,"mimeType":"video/mp4","bitrate":100000,"width":256,"height":144,"lastModified":"1700000000000000"}]},"playerConfig":{"mediaCommonConfig":{"mediaUstreamerRequestConfig":{"videoPlaybackUstreamerConfig":"AQID"}}}}
            """.trimIndent()
    }
}
