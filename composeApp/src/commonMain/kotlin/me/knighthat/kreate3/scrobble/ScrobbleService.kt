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

import kotlin.time.Instant

/** What became of listens sent to a service. */
sealed interface SendResult {

    data object Accepted : SendResult

    /** The sign in no longer works. */
    data object SignInRejected : SendResult

    /** The account has no verified email address, so the service takes nothing from it. */
    data object EmailNotVerified : SendResult

    /** The service can't read what was sent, sending it again won't help. */
    data object Rejected : SendResult

    data object RateLimited : SendResult

    /** No answer came. */
    data object Unreachable : SendResult

    /** An answer came that isn't one of the above, like a server error. */
    data object Refused : SendResult
}

/** One listening history service, as [QueuedScrobbler] sends to it. */
interface ScrobbleService {

    /** Most listens one [submit] takes. */
    val batchSize: Int

    /** The artist [track] is sent with. */
    suspend fun artistOf(track: ScrobbleTrack): String = track.artist

    /** Whether the service counts a listen of [track] that began at [startedAt]. */
    fun accepts(track: ScrobbleTrack, startedAt: Instant): Boolean = true

    /** Says [track] started playing, [token] signs it. */
    suspend fun nowPlaying(token: String, track: ScrobbleTrack): SendResult

    /** Sends [listens], [batchSize] at most, [token] signs them. */
    suspend fun submit(token: String, listens: List<QueuedListen>): SendResult
}
