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

import me.knighthat.kreate3.listenbrainz.Listen
import me.knighthat.kreate3.listenbrainz.ListenBrainzClient
import me.knighthat.kreate3.listenbrainz.ListenType
import me.knighthat.kreate3.listenbrainz.SubmitResult
import me.knighthat.kreate3.listenbrainz.TokenCheck
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** Most waiting listens sent in one request, well under what ListenBrainz takes. */
private const val BATCH_SIZE = 100

/** ListenBrainz, where a song is sent with everyone credited as one text. */
class ListenBrainzService(private val client: ListenBrainzClient) : ScrobbleService {

    override val batchSize: Int = BATCH_SIZE

    /** A clock this far off, the server would refuse the listen. */
    override fun accepts(track: ScrobbleTrack, startedAt: Instant): Boolean =
        startedAt >= Listen.EARLIEST

    override suspend fun nowPlaying(token: String, track: ScrobbleTrack): SendResult {
        val listen = Listen(track.artist, track.title, track.album, track.duration)
        return client.submit(token, ListenType.PLAYING_NOW, listOf(listen)).toSendResult()
    }

    override suspend fun submit(token: String, listens: List<QueuedListen>): SendResult {
        val type = if (listens.size == 1) ListenType.SINGLE else ListenType.IMPORT
        return client.submit(
            token,
            type,
            listens.map {
                Listen(
                    artist = it.artist,
                    track = it.track,
                    release = it.album,
                    duration = it.durationMs?.milliseconds,
                    listenedAt = Instant.fromEpochSeconds(it.listenedAt),
                )
            }
        ).toSendResult()
    }

    private fun SubmitResult.toSendResult(): SendResult = when (this) {
        SubmitResult.Accepted -> SendResult.Accepted
        SubmitResult.InvalidToken -> SendResult.SignInRejected
        SubmitResult.EmailNotVerified -> SendResult.EmailNotVerified
        SubmitResult.Rejected -> SendResult.Rejected
        is SubmitResult.RateLimited -> SendResult.RateLimited
        SubmitResult.Unreachable -> SendResult.Unreachable
        is SubmitResult.Refused -> SendResult.Refused
    }
}

/** Sending listens to ListenBrainz through [scrobbler], and signing in to it. */
class ListenBrainz(
    private val client: ListenBrainzClient,
    val scrobbler: QueuedScrobbler,
) {

    /** Signs the active profile in with the user token [token], when the server knows it. */
    suspend fun signIn(token: String): TokenCheck {
        val trimmed = token.trim()
        val check = client.validateToken(trimmed)
        if (check is TokenCheck.Valid) scrobbler.signIn(check.userName, trimmed)
        return check
    }
}
