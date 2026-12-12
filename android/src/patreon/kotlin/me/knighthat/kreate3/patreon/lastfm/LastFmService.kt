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


package me.knighthat.kreate3.patreon.lastfm

import me.knighthat.kreate3.lastfm.LastFmClient
import me.knighthat.kreate3.lastfm.LastFmResult
import me.knighthat.kreate3.lastfm.LastFmTrack
import me.knighthat.kreate3.scrobble.FirstArtist
import me.knighthat.kreate3.scrobble.QueuedListen
import me.knighthat.kreate3.scrobble.ScrobbleService
import me.knighthat.kreate3.scrobble.ScrobbleTrack
import me.knighthat.kreate3.scrobble.SendResult
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** Last.fm counts only songs longer than this. */
private val SHORTEST_SCROBBLE = 30.seconds

/** Last.fm, where a song is counted for one artist, its first. */
class LastFmService(
    private val client: LastFmClient,
    private val firstArtist: FirstArtist,
) : ScrobbleService {

    override val batchSize: Int = LastFmClient.MAX_SCROBBLES

    override suspend fun artistOf(track: ScrobbleTrack): String = firstArtist.of(track)

    override fun accepts(track: ScrobbleTrack, startedAt: Instant): Boolean =
        track.duration?.let { it > SHORTEST_SCROBBLE } ?: true

    override suspend fun nowPlaying(token: String, track: ScrobbleTrack): SendResult {
        val playing = LastFmTrack(track.artist, track.title, track.album, track.duration)
        return client.updateNowPlaying(token, playing).toSendResult()
    }

    override suspend fun submit(token: String, listens: List<QueuedListen>): SendResult =
        client.scrobble(
            token,
            listens.map {
                LastFmTrack(
                    artist = it.artist,
                    title = it.track,
                    album = it.album,
                    duration = it.durationMs?.milliseconds,
                    startedAt = Instant.fromEpochSeconds(it.listenedAt),
                )
            }
        ).toSendResult()

    private fun LastFmResult.toSendResult(): SendResult = when (this) {
        LastFmResult.Accepted -> SendResult.Accepted
        LastFmResult.SessionRejected -> SendResult.SignInRejected
        LastFmResult.Rejected -> SendResult.Rejected
        LastFmResult.RateLimited -> SendResult.RateLimited
        LastFmResult.Unreachable -> SendResult.Unreachable
        is LastFmResult.Refused -> SendResult.Refused
    }
}
