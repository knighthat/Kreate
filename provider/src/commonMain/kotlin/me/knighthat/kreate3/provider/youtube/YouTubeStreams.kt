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
package me.knighthat.kreate3.provider.youtube

import co.touchlab.kermit.Logger
import com.metrolist.innertubex.InnerTubeHttpException
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.innertubex.models.YouTubeLocale
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrBootstrap
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import me.knighthat.kreate3.constant.PlaybackLogin
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.provider.DeviceLocale
import kotlin.io.encoding.Base64
import kotlin.time.TimeSource
import com.metrolist.innertubex.InnerTube as InnerTubeX

/**
 * Finds what to play with InnerTubeX, the library of Metrolist: it asks the clients YouTube plays
 * for, fastest first like the visionOS app, then the website's (`WEB_REMIX`) with a PO token from
 * [poTokens], and deciphers addresses for the clients that need it.
 *
 * Requests are in the user's session for [StreamQuality.ORIGINAL], the only quality an account
 * changes, and as [PlaybackLogin] says, see [stream]. The library's player configuration isn't
 * fetched from GitHub, the scripts it ships with are used instead.
 *
 * @param client needs JSON content negotiation, the library sends and reads objects
 * @param locale gives the language of the texts, read at each extraction
 * @param region gives the country of the catalog, read at each extraction
 * @param poTokens makes PO tokens, `null` leaves out the clients that need one
 */
internal class YouTubeStreams(
    client: HttpClient,
    private val locale: () -> DeviceLocale,
    private val region: () -> String,
    poTokens: TokenProvider? = null,
) {

    private val configs by lazy {
        RemotePlayerConfigStore(client, PlayerConfigRepository.disabled(), LOGGER)
    }
    private val cipher by lazy { YouTubeCipherService(client, configs, LOGGER) }

    private val innerTube = InnerTubeX(client, logger = LOGGER)
    private val extractor by lazy { extractor(client, innerTube, poTokens) }

    /** Asks in the user's session, its visitor id is another than the signed out one's. */
    private val sessionInnerTube = InnerTubeX(client, logger = LOGGER)
    private val sessionExtractor by lazy { extractor(client, sessionInnerTube, poTokens) }

    private val tokens = poTokens ?: NO_PO_TOKENS

    /**
     * Finds the songs sent in parts (SABR). It asks for no PO token: the song starts without one
     * and [SabrSource] asks for it while playing.
     */
    private val sabrInnerTube = InnerTubeX(client, logger = LOGGER)
    private val sabrExtractor by lazy { extractor(client, sabrInnerTube, null) }
    private val sabrClient = client

    private fun extractor(client: HttpClient, innerTube: InnerTubeX, poTokens: TokenProvider?) =
        InnerTubeExtractor(
            configParser = YtConfigParserImpl(client, innerTube, configs, LOGGER, cipher),
            cipherService = cipher,
            innerTube = innerTube,
            tokenProvider = poTokens ?: NO_PO_TOKENS,
            logger = LOGGER,
        )

    /**
     * @param refused the [YouTubeStream.client]s whose streams were refused for this song, not
     * asked again
     * @param login whether to ask in the session: [PlaybackLogin.ALWAYS] always, and
     * [PlaybackLogin.ON_FAILURE] again for a song that is age-restricted when asked signed out
     * @param cookies the cookies of the signed in session, `null` or blank asks signed out only.
     * [StreamQuality.ORIGINAL] is always asked in it, with the library told the account has
     * Premium, which it can't find out: an account without it gets what [StreamQuality.HIGH]
     * gets, maybe after a refusal. The other qualities are asked in it as [login] says, without
     * telling the library anything about Premium.
     * @return `null` when the song can't be played
     * @throws YouTubeException when YouTube can't be reached or the library failed, or with
     * [YouTubeException.unavailable] when YouTube says the video is unavailable
     */
    suspend fun stream(
        videoId: String,
        refused: Set<String> = emptySet(),
        quality: StreamQuality = StreamQuality.HIGH,
        login: PlaybackLogin = PlaybackLogin.NEVER,
        cookies: String? = null,
    ): YouTubeStream? {
        val signedIn = !cookies.isNullOrBlank()
        val premium = quality == StreamQuality.ORIGINAL && signedIn
        val inSession = premium || (login == PlaybackLogin.ALWAYS && signedIn)
        val retryInSession = login == PlaybackLogin.ON_FAILURE && signedIn && !inSession

        suspend fun find(audioQuality: AudioQuality): Extraction {
            val first = extract(videoId, refused, audioQuality, inSession, premium, cookies)
            if (first.stream != null || !first.ageRestricted || !retryInSession) return first
            Logger.d(tag = TAG) { "$videoId is age-restricted, asking again in the session" }
            return extract(videoId, refused, audioQuality, true, false, cookies)
        }

        val found = find(quality.audioQuality)
        // The song itself is gone, another quality has nothing either
        if (found.unavailable) {
            throw YouTubeException("YouTube says $videoId is unavailable", unavailable = true)
        }
        // Nearly every video has the MP4 audio of 128 kbps, the best is played without it
        if (found.stream == null && quality == StreamQuality.MEDIUM) {
            return find(AudioQuality.HIGH).stream
        }
        return found.stream
    }

    /** What [extract] found, with why there is nothing when the library said. */
    private class Extraction(
        val stream: YouTubeStream?,
        val reason: StreamResolveException.Reason? = null,
    ) {
        /** YouTube wants the viewer's age confirmed. */
        val ageRestricted: Boolean
            get() = reason == StreamResolveException.Reason.AGE_RESTRICTED

        /** YouTube says the video is unavailable, like one taken down or published again. */
        val unavailable: Boolean
            get() = stream == null && reason == StreamResolveException.Reason.UNAVAILABLE
    }

    private suspend fun extract(
        videoId: String,
        refused: Set<String>,
        audioQuality: AudioQuality,
        inSession: Boolean,
        premium: Boolean,
        cookies: String?,
    ): Extraction {
        // A song in parts is found without the session
        val tryParts = YouTubeSabr.enabled && !inSession && !premium &&
                refused.none { PARTS in it }
        if (tryParts) {
            val stream = extractParts(videoId, refused, audioQuality)
            if (stream != null) return Extraction(stream)
        } else {
            Logger.d(tag = TAG) {
                "No parts of $videoId asked for: on ${YouTubeSabr.enabled}, session $inSession, " +
                        "premium $premium, quality $audioQuality, refused ${refused.joinToString()}"
            }
        }

        val innerTube = if (inSession) sessionInnerTube else innerTube
        innerTube.locale = YouTubeLocale(gl = region(), hl = locale().youTubeHl)
        // The same cookies change nothing, other ones start another session in the library
        if (inSession) innerTube.cookie = cookies
        val hints = ContentHints().withStreamCapabilities(allowHls = false, allowSabr = false)
        val extracted = try {
            (if (inSession) sessionExtractor else extractor).extract(
                videoId = videoId,
                hints = if (premium) hints.withPremium() else hints,
                excludedClients = refused,
                audioQuality = audioQuality,
                clientPlaybackNonce = generateClientPlaybackNonce(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: StreamResolveException) {
            Logger.w(
                e,
                TAG
            ) { "No stream for $videoId, reason ${e.reason}, left out ${refused.size} clients" }
            if (e.reason == StreamResolveException.Reason.NETWORK)
                throw YouTubeException("Couldn't reach YouTube", cause = e)
            return Extraction(null, e.reason)
        } catch (e: InnerTubeHttpException) {
            Logger.w(
                e,
                TAG
            ) { "YouTube answered ${e.status} when asked for the stream of $videoId" }
            throw YouTubeException("YouTube answered ${e.status}", e.status.value, e)
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't find what to play for $videoId" }
            throw YouTubeException("Couldn't find what to play on YouTube", cause = e)
        }
        val stream = extracted?.toYouTubeStream()
        // Never the address or the headers: they carry tokens
        if (stream == null) {
            Logger.w(tag = TAG) {
                "Nothing playable for $videoId (session: $inSession, found: ${extracted != null})"
            }
        } else {
            Logger.d(tag = TAG) {
                "Stream for $videoId: client ${stream.client}, itag ${stream.itag}, " +
                        "${stream.mimeType}, ${stream.bitrate} bps, ${stream.contentLength} bytes, " +
                        "session: $inSession, left out: ${refused.joinToString()}"
            }
        }
        return Extraction(stream)
    }

    /**
     * The song as parts YouTube sends while it plays (SABR), asked before the clients with
     * addresses: it starts at once, the PO token comes while it plays. Only WebM and MP4, whose
     * header says where each part is.
     *
     * @return `null` when there is none, the clients with addresses are asked then
     */
    @OptIn(ExperimentalSabrApi::class)
    private suspend fun extractParts(
        videoId: String,
        refused: Set<String>,
        audioQuality: AudioQuality,
    ): YouTubeStream? {
        sabrInnerTube.locale = YouTubeLocale(gl = region(), hl = locale().youTubeHl)
        val hints = ContentHints(sabrFirst = true)
            .withStreamCapabilities(allowHls = false, allowSabr = true)
        val extracted = try {
            sabrExtractor.extract(
                videoId = videoId,
                hints = hints,
                excludedClients = refused,
                audioQuality = audioQuality,
                clientPlaybackNonce = generateClientPlaybackNonce(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "No parts of $videoId to read: ${e.message}" }
            return null
        }
        val bootstrap = extracted?.sabrBootstrap ?: return null
        // Only the files whose header says where each part is
        val mime = extracted.mimeType.orEmpty()
        if (!mime.startsWith("audio/webm") && !mime.startsWith("audio/mp4")) {
            Logger.w(tag = TAG) { "Parts of $videoId in $mime, can't be read" }
            return null
        }
        val source = SabrSource(
            client = sabrClient,
            bootstrap = bootstrap,
            poToken = { poToken(videoId, bootstrap) },
            logger = LOGGER,
        )
        val stream = extracted.toYouTubeStream { source }
        Logger.d(tag = TAG) {
            "Parts of $videoId: client ${stream?.client}, itag ${stream?.itag}, " +
                    "${stream?.contentLength} bytes"
        }
        return stream
    }

    /** The PO token of the stream of [videoId], made while it plays; `null` when none can be. */
    @OptIn(ExperimentalSabrApi::class)
    private suspend fun poToken(videoId: String, bootstrap: SabrBootstrap): ByteArray? {
        val visitorData = bootstrap.tokenVisitorData ?: sabrInnerTube.visitorData
        if (visitorData == null) {
            Logger.w(tag = TAG) { "No PO token for the parts of $videoId, no visitor id" }
            return null
        }
        val asked = TimeSource.Monotonic.markNow()
        val token = tokens.getPoToken(videoId, visitorData)?.streamingDataToken
            ?.takeIf { it.isNotBlank() }
        Logger.d(tag = TAG) {
            "PO token for the parts of $videoId: ${if (token == null) "none" else "made"} " +
                    "after ${asked.elapsedNow().inWholeMilliseconds} ms"
        }
        if (token == null) return null
        val standard = token.replace('-', '+').replace('_', '/')
        return try {
            Base64.decode(standard.padEnd(standard.length + (4 - standard.length % 4) % 4, '='))
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private companion object {
        const val TAG = "InnerTubeX"

        /** In the profile id of a client that sends songs in parts. */
        const val PARTS = "SABR"

        /**
         * The library's choices: the smallest MP4 (48 kbps AAC), the best MP4 (128 kbps AAC
         * signed out) and the highest bitrate (160 kbps Opus, 256 kbps AAC with Premium).
         */
        val StreamQuality.audioQuality: AudioQuality
            get() = when (this) {
                StreamQuality.LOW -> AudioQuality.LOW
                StreamQuality.MEDIUM -> AudioQuality.MP4
                StreamQuality.HIGH, StreamQuality.ORIGINAL -> AudioQuality.HIGH
            }

        val NO_PO_TOKENS = object : TokenProvider {
            override suspend fun getPoToken(videoId: String, visitorData: String, cookie: String?) =
                null
        }

        /** Warnings and errors only. The library leaves addresses, tokens and cookies out. */
        val LOGGER = InnerTubeLogger { event ->
            val details = event.details.takeIf { it.isNotEmpty() }?.let { " $it" }.orEmpty()
            val message = event.message + details
            when (event.level) {
                InnerTubeLogLevel.WARN -> Logger.w(tag = TAG) { message }
                InnerTubeLogLevel.ERROR -> Logger.e(tag = TAG) { message }
                else -> Unit
            }
        }
    }
}

/**
 * @param sabr how to read a stream in parts (SABR) from its bootstrap, `null` leaves it out
 * @return `null` for a stream in parts that [sabr] leaves out, the player can't play it
 */
@OptIn(ExperimentalSabrApi::class)
internal fun ExtractedStream.toYouTubeStream(
    sabr: ((SabrBootstrap) -> SabrSource)? = null,
): YouTubeStream? {
    val source = sabrBootstrap?.let { bootstrap -> sabr?.invoke(bootstrap) ?: return null }
    return YouTubeStream(
        url = audioUrl,
        headers = headers,
        mimeType = mimeType?.let { type -> codecs?.let { "$type; codecs=\"$it\"" } ?: type },
        bitrate = bitrate,
        contentLength = contentLengthBytes,
        loudnessDb = loudnessDb,
        expiresAt = expiresAt,
        rangeSize = rangeChunkSizeBytes.takeIf { requireBoundedRange },
        client = profileId,
        itag = itag,
        sabr = source,
    )
}
