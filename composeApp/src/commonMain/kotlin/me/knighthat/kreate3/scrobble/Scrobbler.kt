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

import me.knighthat.kreate3.model.Origin
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * A song as a service that keeps listening histories is told about it.
 *
 * @property title as the user sees it
 * @property artist everyone credited, as one text
 * @property album `null` when not known
 * @property duration `null` when not known
 * @property songId id of the song at its [origin]
 * @property firstArtist the first artist the song's item names, `null` when it names none; its
 * order is only the credited one for a song not stored yet
 */
data class ScrobbleTrack(
    val title: String,
    val artist: String,
    val album: String?,
    val duration: Duration?,
    val origin: Origin,
    val songId: String = "",
    val firstArtist: String? = null,
)

/**
 * A service that is told what the user listens to. Registered in Koin, the playback service tells
 * every one. Both calls return at once, whatever has to be sent is sent on the service's own.
 */
interface Scrobbler {

    /** [track] started playing. */
    fun nowPlaying(track: ScrobbleTrack)

    /** [track] was played long enough to count as listened to, its playback began at [startedAt]. */
    fun listened(track: ScrobbleTrack, startedAt: Instant)
}
