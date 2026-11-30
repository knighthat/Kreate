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

package me.knighthat.kreate3.listenbrainz

import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.retry
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private const val TAG = "ListenBrainz"

private const val API_URL = "https://api.listenbrainz.org"

/** How long to stay away after being told there were too many requests, with no time given. */
private val DEFAULT_BLOCK = 60.seconds

/** What ListenBrainz says about a user token. */
sealed interface TokenCheck {

    data class Valid(val userName: String) : TokenCheck

    data object Invalid : TokenCheck

    /** No answer came. */
    data object Unreachable : TokenCheck

    /** An answer came that says neither, like a server error. */
    data class Refused(val status: Int) : TokenCheck
}

/** What became of a submission. */
sealed interface SubmitResult {

    data object Accepted : SubmitResult

    data object InvalidToken : SubmitResult

    /**
     * The token is good, but its account has no verified email address, so the server takes no
     * listens from it.
     */
    data object EmailNotVerified : SubmitResult

    /** ListenBrainz can't read what was sent, sending it again won't help. */
    data object Rejected : SubmitResult

    /** Too many requests, none should be made for [retryAfter]. */
    data class RateLimited(val retryAfter: Duration) : SubmitResult

    /** No answer came. */
    data object Unreachable : SubmitResult

    /** An answer came that isn't one of the above, like a server error. */
    data class Refused(val status: Int) : SubmitResult
}

/**
 * ListenBrainz's API, as far as submitting listens needs it. Requests go one at a time, at least
 * [minInterval] apart, and none are made while the server asked to be left alone.
 *
 * @param client sends the requests, the client doesn't retry them
 * @param appVersion version of the app, sent with every request
 */
class ListenBrainzClient(
    private val client: HttpClient,
    private val appVersion: String,
    private val minInterval: Duration = 1.seconds,
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
) {

    private val userAgent = "Kreate/$appVersion ( https://github.com/knighthat/Kreate )"
    private val lock = Mutex()

    /** When the next request may go, `null` before the first one. */
    private var nextRequest: ComparableTimeMark? = null

    /** Until when the server asked for no requests. */
    private var blockedUntil: ComparableTimeMark? = null

    /** Whether [token] is a user's, and whose. */
    suspend fun validateToken(token: String): TokenCheck {
        if (!token.isToken()) return TokenCheck.Invalid
        return try {
            lock.withLock {
                val response = send(HttpMethod.Get, "validate-token", token)
                val body = response.json()
                val valid = body?.get("valid")?.jsonPrimitive?.booleanOrNull
                val name = body?.get("user_name")?.jsonPrimitive?.contentOrNull
                when {
                    response.status == HttpStatusCode.Unauthorized -> TokenCheck.Invalid
                    !response.status.isSuccess() -> TokenCheck.Refused(response.status.value)
                    valid == false -> TokenCheck.Invalid
                    valid == true && !name.isNullOrEmpty() -> TokenCheck.Valid(name)
                    else -> TokenCheck.Refused(response.status.value)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't check the token" }
            TokenCheck.Unreachable
        }
    }

    /**
     * Sends [listens] for the user of [token]: exactly one unless [type] is [ListenType.IMPORT],
     * which takes up to [MAX_LISTENS].
     */
    suspend fun submit(token: String, type: ListenType, listens: List<Listen>): SubmitResult {
        require(listens.size == 1 || type == ListenType.IMPORT && listens.size in 1..MAX_LISTENS) {
            "${listens.size} listens can't be sent as $type"
        }
        if (!token.isToken()) return SubmitResult.InvalidToken

        val body = buildJsonObject {
            put("listen_type", type.value)
            putJsonArray("payload") { listens.forEach { add(it.toJson(type, appVersion)) } }
        }.toString()

        return try {
            lock.withLock {
                blockedFor()?.let { return@withLock SubmitResult.RateLimited(it) }

                val response = send(HttpMethod.Post, "submit-listens", token) {
                    setBody(TextContent(body, ContentType.Application.Json))
                }
                when {
                    // The same status for both, only the text tells them apart
                    response.status == HttpStatusCode.Unauthorized ->
                        if (response.saysEmailIsMissing())
                            SubmitResult.EmailNotVerified
                        else
                            SubmitResult.InvalidToken

                    response.status == HttpStatusCode.BadRequest -> SubmitResult.Rejected
                    response.status == HttpStatusCode.TooManyRequests ->
                        SubmitResult.RateLimited(blockedFor() ?: Duration.ZERO)

                    // A page answering in the server's place, like a Wi-Fi sign in, says 200 too
                    response.status.isSuccess()
                            && response.json()
                        ?.get("status")?.jsonPrimitive?.contentOrNull == "ok" ->
                        SubmitResult.Accepted

                    else -> SubmitResult.Refused(response.status.value)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't send ${listens.size} listens as $type" }
            SubmitResult.Unreachable
        }
    }

    /** One request, in its turn. Call it with [lock] held. */
    private suspend fun send(
        method: HttpMethod,
        path: String,
        token: String,
        block: HttpRequestBuilder.() -> Unit = {},
    ): HttpResponse {
        nextRequest?.let { delay(-it.elapsedNow()) }
        nextRequest = timeSource.markNow() + minInterval

        val response = client.request("$API_URL/1/$path") {
            this.method = method
            header(HttpHeaders.Authorization, "Token $token")
            // ListenBrainz may block clients that don't name themselves
            header(HttpHeaders.UserAgent, userAgent)
            // The app tries again later on its own
            retry { noRetry() }
            block()
        }
        readLimit(response)
        return response
    }

    /** Remembers how long to stay away when [response] says no more requests are left. */
    private fun readLimit(response: HttpResponse) {
        val limited = response.status == HttpStatusCode.TooManyRequests
        if (!limited && response.headers["X-RateLimit-Remaining"]?.toIntOrNull() != 0) return

        val wait = response.headers["X-RateLimit-Reset-In"]?.toLongOrNull()?.seconds
            ?: if (limited) DEFAULT_BLOCK else return
        blockedUntil = timeSource.markNow() + wait
    }

    /** How long no request should be made, `null` when one may. */
    private fun blockedFor(): Duration? =
        blockedUntil?.let { -it.elapsedNow() }?.takeIf { it.isPositive() }

    private suspend fun HttpResponse.json(): JsonObject? {
        val text = bodyAsText()
        return runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
    }

    private suspend fun HttpResponse.saysEmailIsMissing(): Boolean =
        json()?.get("error")?.jsonPrimitive?.contentOrNull
            ?.contains("verified email", ignoreCase = true) == true

    /** Whether it can be a token at all: printable text a header can carry. */
    private fun String.isToken() = isNotEmpty() && all { it in '!'..'~' }

    companion object {

        /** Most listens one submission takes. */
        const val MAX_LISTENS = 1000
    }
}
