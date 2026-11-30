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

package me.knighthat.kreate3.playback

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import me.knighthat.kreate3.database.model.SongClip
import me.knighthat.kreate3.database.repository.UserSongRepository
import kotlin.time.Duration.Companion.seconds

private const val TAG = "SongClips"

/** How long until the clips are read again after they couldn't be. */
private val READ_AGAIN_AFTER = 5.seconds

/**
 * The songs the user has play only a part of, kept in memory so a song is queued with its part
 * ([withClip]) without waiting for the database. Reading starts once this is made, only what
 * queues before the first answer has to [await] it.
 *
 * @param scope where they are followed, for as long as the app runs
 */
class SongClips(userSongs: UserSongRepository, scope: CoroutineScope) {

    /** By song id, `null` while they are being read. */
    val current: StateFlow<Map<String, SongClip>?> =
        userSongs.clips()
            .retryWhen { e, _ ->
                Logger.w(e, TAG) { "Couldn't read the starts and ends of songs" }
                // Songs play in full rather than not at all
                emit(emptyMap())
                delay(READ_AGAIN_AFTER)
                true
            }
            .stateIn(scope, SharingStarted.Eagerly, null)

    /** Suspends until the clips are known, returns at once when they are. */
    suspend fun await() {
        if (current.value == null) current.filterNotNull().first()
    }

    /**
     * [item] as the player queues it: with the address of its song ([withSongUri]) and the part
     * of it to play. `null` when it doesn't say where it comes from.
     */
    fun queued(item: MediaItem): MediaItem? =
        item.withSongUri()?.let { it.withClip(current.value?.get(it.mediaId)) }
}

/**
 * The item playing only [clip] of its song, all of it when `null`, whatever part it had before.
 * The player counts positions and the length from the start of the part.
 */
fun MediaItem.withClip(clip: SongClip?): MediaItem {
    val clipping = if (clip == null) {
        MediaItem.ClippingConfiguration.UNSET
    } else {
        MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(clip.start?.inWholeMilliseconds ?: 0)
            .setEndPositionMs(clip.end?.inWholeMilliseconds ?: C.TIME_END_OF_SOURCE)
            // A stream that can't be sought, like some transcoded ones, is read from its
            // beginning up to the start instead of failing
            .setAllowUnseekableMedia(true)
            .build()
    }
    if (clippingConfiguration == clipping) return this

    return buildUpon().setClippingConfiguration(clipping).build()
}

/**
 * Where to go on in a song whose part changed from [old] to [new], playing at [position] of
 * [old]: the same place of the song, or the new start when [new] leaves it out.
 *
 * @return a position of [new], in milliseconds
 */
internal fun clippedPosition(
    position: Long,
    old: MediaItem.ClippingConfiguration,
    new: MediaItem.ClippingConfiguration,
): Long {
    val place = old.startPositionMs + position
    val isKept = place >= new.startPositionMs
            && (new.endPositionMs == C.TIME_END_OF_SOURCE || place < new.endPositionMs)
    return if (isKept)
        place - new.startPositionMs
    else
        0
}
