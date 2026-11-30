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

package me.knighthat.kreate3.scrobble

import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.knighthat.kreate3.listenbrainz.Listen
import me.knighthat.kreate3.listenbrainz.ListenBrainzClient
import me.knighthat.kreate3.listenbrainz.ListenType
import me.knighthat.kreate3.listenbrainz.SubmitResult
import me.knighthat.kreate3.listenbrainz.TokenCheck
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

private const val TAG = "ListenBrainz"

/** Most waiting listens sent in one request. */
private const val BATCH_SIZE = 100

/** Sends the waiting listens once the network allows, even with the app closed. */
fun interface ListenRetryScheduler {

    fun schedule()
}

/** How a try to send the waiting listens ended. */
enum class FlushResult(
    /** Whether trying again later may send them. */
    val isRetryable: Boolean = false,
) {
    /** Nothing is waiting. */
    DONE,

    /** Sending is turned off. */
    OFF,
    SIGNED_OUT,
    TOKEN_REJECTED,
    EMAIL_NOT_VERIFIED,

    /** The device is offline, nothing was tried. */
    NO_NETWORK(true),
    UNREACHABLE(true),
    REFUSED(true),
    RATE_LIMITED(true),
}

/**
 * Hears of every send that failed and the user should know about, see [FlushResult]: never
 * [FlushResult.DONE], [FlushResult.OFF] or [FlushResult.SIGNED_OUT].
 */
fun interface ListenFailureReporter {

    /** @param isReply whether it answers the user asking to send */
    fun report(failure: FlushResult, isReply: Boolean)
}

/** Whether anything can be sent now. */
fun interface NetworkStatus {

    fun isAvailable(): Boolean
}

/**
 * Tells ListenBrainz what the user listens to. A listen is saved to [queue] first and leaves it
 * once the server takes it, so none is lost while offline. A token the server rejects isn't tried
 * again until the user signs in again, asks to try again ([sendNow]) or the app restarts.
 * Nothing is sent without a network. Failures go to [failures]; the song playing now only reports
 * what is wrong with the account, nothing is lost otherwise, and being offline is only said to a
 * user asking to send.
 *
 * @param scope sends on it, must outlive the playback service
 */
class ListenBrainzScrobbler(
    private val client: ListenBrainzClient,
    private val queue: ListenQueue,
    private val settings: ListenBrainzSettings,
    private val retries: ListenRetryScheduler,
    private val failures: ListenFailureReporter,
    private val network: NetworkStatus,
    private val scope: CoroutineScope,
) : Scrobbler {

    private val flushing = Mutex()
    private val _rejectedToken = MutableStateFlow<String?>(null)
    private val _sending = MutableStateFlow(false)

    /** The token the server last refused, `null` when none was. */
    val rejectedToken: StateFlow<String?> = _rejectedToken.asStateFlow()

    /** Whether the waiting listens are being sent. */
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    /** Who the active profile is signed in as, `null` while signed out. */
    val user: Flow<String?> get() = settings.signedIn.map { it?.second }

    /** How many listens of the active profile's account are waiting. */
    val waiting: Flow<Int>
        get() = combine(settings.signedIn, queue.changes) { account, _ ->
            if (account == null) {
                0
            } else {
                val (profile, user) = account
                queue.list(profile).count { it.user == user }
            }
        }.distinctUntilChanged()

    override fun nowPlaying(track: ScrobbleTrack) = launch {
        if (!settings.allows(track.origin)) return@launch
        val account = settings.account() ?: return@launch
        if (account.token == _rejectedToken.value || !network.isAvailable()) return@launch

        val listen = Listen(track.artist, track.title, track.album, track.duration)
        // Never sent later, it is only true now
        when (client.submit(account.token, ListenType.PLAYING_NOW, listOf(listen))) {
            SubmitResult.InvalidToken -> reject(account.token, isReply = false)
            SubmitResult.EmailNotVerified ->
                fail(FlushResult.EMAIL_NOT_VERIFIED, isReply = false)

            else -> Unit
        }
    }

    override fun listened(track: ScrobbleTrack, startedAt: Instant) = launch {
        if (!settings.allows(track.origin)) return@launch
        val account = settings.account() ?: return@launch
        // A clock this far off, the server would refuse it
        if (startedAt < Listen.EARLIEST) return@launch

        queue.add(
            account.profileId,
            QueuedListen(
                user = account.user,
                listenedAt = startedAt.epochSeconds,
                track = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.duration?.inWholeMilliseconds,
            )
        )
        send()
    }

    /**
     * Signs the active profile in with [token], when the server knows it. Listens waiting for
     * another account are dropped.
     */
    suspend fun signIn(token: String): TokenCheck {
        val trimmed = token.trim()
        val check = client.validateToken(trimmed)
        if (check is TokenCheck.Valid) {
            queue.retain(settings.profileId(), check.userName)
            settings.signIn(check.userName, trimmed)
            _rejectedToken.value = null
            Logger.i(tag = TAG) { "Signed in" }
            launch { send() }
        }
        return check
    }

    /** Signs the active profile out, its waiting listens are dropped. */
    suspend fun signOut() {
        queue.clear(settings.profileId())
        settings.signOut()
        _rejectedToken.value = null
        Logger.i(tag = TAG) { "Signed out" }
    }

    /**
     * Like [send], for the user asking: a token the server refused is tried once more, and every
     * failure is reported as the answer.
     */
    suspend fun sendNow(): FlushResult {
        _rejectedToken.value = null
        return send(isReply = true)
    }

    /** Sends the waiting listens, and plans another try when this one may succeed later. */
    suspend fun send(): FlushResult = send(isReply = false)

    /** Sends the waiting listens of the active profile's account, oldest first. */
    suspend fun flush(): FlushResult = flush(isReply = false)

    private suspend fun send(isReply: Boolean): FlushResult =
        flush(isReply).also { if (it.isRetryable) retries.schedule() }

    private suspend fun flush(isReply: Boolean): FlushResult = flushing.withLock {
        _sending.value = true
        try {
            sendWaiting(isReply)
        } finally {
            _sending.value = false
        }
    }

    private suspend fun sendWaiting(isReply: Boolean): FlushResult {
        while (true) {
            if (!settings.isEnabled()) return FlushResult.OFF
            val account = settings.account() ?: return FlushResult.SIGNED_OUT
            val batch = queue.list(account.profileId)
                .filter { it.user == account.user }
                .take(BATCH_SIZE)
            if (batch.isEmpty()) return FlushResult.DONE
            // Reported when the server refused it, not again for every listen after
            if (account.token == _rejectedToken.value) return FlushResult.TOKEN_REJECTED
            if (!network.isAvailable())
                return if (isReply)
                    fail(FlushResult.NO_NETWORK, isReply = true)
                else
                    FlushResult.NO_NETWORK

            val type = if (batch.size == 1) ListenType.SINGLE else ListenType.IMPORT
            when (client.submit(account.token, type, batch.map { it.toListen() })) {
                SubmitResult.Accepted -> {
                    queue.remove(account.profileId, batch)
                    Logger.i(tag = TAG) { "Sent ${batch.size} listens" }
                }

                SubmitResult.Rejected -> {
                    // Kept, they would hold back every listen after them for good
                    queue.remove(account.profileId, batch)
                    Logger.w(tag = TAG) { "The server rejected ${batch.size} listens, dropped" }
                }

                SubmitResult.InvalidToken -> return reject(account.token, isReply)
                SubmitResult.EmailNotVerified ->
                    return fail(FlushResult.EMAIL_NOT_VERIFIED, isReply)

                is SubmitResult.RateLimited -> return fail(FlushResult.RATE_LIMITED, isReply)
                SubmitResult.Unreachable -> return fail(FlushResult.UNREACHABLE, isReply)
                is SubmitResult.Refused -> return fail(FlushResult.REFUSED, isReply)
            }
        }
    }

    private fun reject(token: String, isReply: Boolean): FlushResult {
        _rejectedToken.value = token
        return fail(FlushResult.TOKEN_REJECTED, isReply)
    }

    private fun fail(failure: FlushResult, isReply: Boolean): FlushResult {
        Logger.w(tag = TAG) { "Couldn't send: ${failure.name}" }
        failures.report(failure, isReply)
        return failure
    }

    private fun QueuedListen.toListen() = Listen(
        artist = artist,
        track = track,
        release = album,
        duration = durationMs?.milliseconds,
        listenedAt = Instant.fromEpochSeconds(listenedAt),
    )

    /** Runs [block] on [scope], a failure like a full disk only ends in the log. */
    private fun launch(block: suspend CoroutineScope.() -> Unit) {
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't handle a listen" }
            }
        }
    }
}
