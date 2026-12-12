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


package me.knighthat.kreate3.lastfm

import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.retry
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.URLBuilder
import io.ktor.http.isSuccess
import io.ktor.http.parameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okio.ByteString.Companion.encodeUtf8
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

private const val TAG = "LastFm"

private const val API_URL = "https://ws.audioscrobbler.com/2.0/"

/** Last.fm's page where the user lets the app in. */
private const val AUTHORIZE_URL = "https://www.last.fm/api/auth/"

// Error codes of the API, https://www.last.fm/api/errorcodes
private const val INVALID_PARAMETERS = 6
private const val INVALID_RESOURCE = 7
private const val INVALID_SESSION = 9
private const val RATE_LIMIT_EXCEEDED = 29

/**
 * One song someone listens or listened to.
 *
 * @property artist the one artist it is counted for
 * @property album `null` when not known
 * @property duration length of the song, `null` when not known
 * @property startedAt when playback of it started, `null` for the song playing now
 */
data class LastFmTrack(
    val artist: String,
    val title: String,
    val album: String? = null,
    val duration: Duration? = null,
    val startedAt: Instant? = null,
)

/** What became of trading a sign in's token for a session. */
sealed interface SessionResult {

    /**
     * @property key signs the user's requests, it doesn't run out
     */
    class Signed(val userName: String, val key: String) : SessionResult {

        /** Without the key, it is a credential. */
        override fun toString() = "Signed"
    }

    /** No answer came. */
    data object Unreachable : SessionResult

    /** Last.fm answered with the error [code], or something that is neither. */
    data class Refused(val code: Int) : SessionResult
}

/** What became of a song sent. */
sealed interface LastFmResult {

    data object Accepted : LastFmResult

    /** The session no longer works, the user has to sign in again. */
    data object SessionRejected : LastFmResult

    /** Last.fm can't read what was sent, sending it again won't help. */
    data object Rejected : LastFmResult

    data object RateLimited : LastFmResult

    /** No answer came. */
    data object Unreachable : LastFmResult

    /** Last.fm answered with the error [code] (its own or the HTTP status), like when it is down. */
    data class Refused(val code: Int) : LastFmResult
}

/**
 * Last.fm's API, as far as scrobbling needs it. Every request is a signed `POST`, so nothing
 * secret is in an address. Requests go one at a time, at least [minInterval] apart.
 *
 * @param client sends the requests, the client doesn't retry them
 * @param apiKey the app's API account, with [secret]
 */
class LastFmClient(
    private val client: HttpClient,
    private val apiKey: String,
    private val secret: String,
    appVersion: String,
    private val minInterval: Duration = 1.seconds,
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
) {

    private val userAgent = "Kreate/$appVersion ( https://github.com/knighthat/Kreate )"
    private val lock = Mutex()

    /** When the next request may go, `null` before the first one. */
    private var nextRequest: ComparableTimeMark? = null

    /**
     * The page where the user lets the app in, which then sends the browser to [callback] with a
     * `token` for [session].
     */
    fun authorizeUrl(callback: String): String =
        URLBuilder(AUTHORIZE_URL).apply {
            parameters.append("api_key", apiKey)
            parameters.append("cb", callback)
        }.buildString()

    /** Trades [token], from the page of [authorizeUrl], for the user's session. */
    suspend fun session(token: String): SessionResult =
        try {
            val answer = call("auth.getSession", mapOf("token" to token))
            val session = answer.body?.get("session")?.jsonObject
            val name = session?.get("name")?.jsonPrimitive?.contentOrNull
            val key = session?.get("key")?.jsonPrimitive?.contentOrNull
            if (!name.isNullOrEmpty() && !key.isNullOrEmpty())
                SessionResult.Signed(name, key)
            else
                SessionResult.Refused(answer.errorCode ?: answer.status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't get a session" }
            SessionResult.Unreachable
        }

    /** Says [track] started playing for the user of [sessionKey]. */
    suspend fun updateNowPlaying(sessionKey: String, track: LastFmTrack): LastFmResult =
        send(
            "track.updateNowPlaying",
            buildMap {
                put("sk", sessionKey)
                putTrack(track, suffix = "")
            },
            expected = "nowplaying",
        )

    /** Adds [tracks], [MAX_SCROBBLES] at most, to the history of the user of [sessionKey]. */
    suspend fun scrobble(sessionKey: String, tracks: List<LastFmTrack>): LastFmResult {
        require(tracks.size in 1..MAX_SCROBBLES) { "${tracks.size} songs can't be scrobbled at once" }

        return send(
            "track.scrobble",
            buildMap {
                put("sk", sessionKey)
                tracks.forEachIndexed { index, track ->
                    val startedAt = requireNotNull(track.startedAt) { "A scrobble needs its time" }
                    putTrack(track, suffix = "[$index]")
                    put("timestamp[$index]", startedAt.epochSeconds.toString())
                }
            },
            expected = "scrobbles",
        )
    }

    private fun MutableMap<String, String>.putTrack(track: LastFmTrack, suffix: String) {
        put("artist$suffix", track.artist)
        put("track$suffix", track.title)
        track.album?.takeIf { it.isNotBlank() }?.let { put("album$suffix", it) }
        track.duration?.takeIf { it.isPositive() }
            ?.let { put("duration$suffix", it.inWholeSeconds.toString()) }
    }

    /** @param expected the field an answer to what was asked has */
    private suspend fun send(
        method: String,
        values: Map<String, String>,
        expected: String,
    ): LastFmResult =
        try {
            val answer = call(method, values)
            val body = answer.body
            when {
                answer.errorCode == INVALID_SESSION -> LastFmResult.SessionRejected
                answer.errorCode == INVALID_PARAMETERS
                        || answer.errorCode == INVALID_RESOURCE -> LastFmResult.Rejected

                answer.errorCode == RATE_LIMIT_EXCEEDED -> LastFmResult.RateLimited
                answer.errorCode != null -> LastFmResult.Refused(answer.errorCode)
                // A page answering in Last.fm's place, like a Wi-Fi sign in, says 200 too
                answer.isSuccess && body != null && expected in body -> {
                    logIgnored(body)
                    LastFmResult.Accepted
                }

                else -> LastFmResult.Refused(answer.status)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't call $method" }
            LastFmResult.Unreachable
        }

    /** Last.fm takes a request and may still leave songs out, like ones too old. */
    private fun logIgnored(body: JsonObject) {
        val ignored = runCatching {
            body["scrobbles"]?.jsonObject?.get("@attr")?.jsonObject
                ?.get("ignored")?.jsonPrimitive?.intOrNull
        }.getOrNull() ?: return
        if (ignored > 0) Logger.w(tag = TAG) { "Last.fm ignored $ignored songs" }
    }

    private class Answer(val status: Int, val isSuccess: Boolean, val body: JsonObject?) {

        val errorCode: Int? =
            body?.get("error")?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
    }

    private suspend fun call(method: String, values: Map<String, String>): Answer = lock.withLock {
        nextRequest?.let { delay(-it.elapsedNow()) }
        nextRequest = timeSource.markNow() + minInterval

        val signed = values + mapOf("method" to method, "api_key" to apiKey)
        val response = client.post(API_URL) {
            header(HttpHeaders.UserAgent, userAgent)
            // The app tries again later on its own
            retry { noRetry() }
            setBody(
                FormDataContent(
                    parameters {
                        signed.forEach { (name, value) -> append(name, value) }
                        append("api_sig", signature(signed))
                        // Not part of the signature
                        append("format", "json")
                    }
                )
            )
        }
        val text = response.bodyAsText()
        Answer(
            status = response.status.value,
            isSuccess = response.status.isSuccess(),
            body = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull(),
        )
    }

    /** Every value after its name, the names in order, then the secret, hashed. */
    private fun signature(values: Map<String, String>): String =
        values.keys.sorted()
            .joinToString(separator = "", postfix = secret) { it + values.getValue(it) }
            .encodeUtf8()
            .md5()
            .hex()

    companion object {

        /** Most songs one request scrobbles. */
        const val MAX_SCROBBLES = 50
    }
}
