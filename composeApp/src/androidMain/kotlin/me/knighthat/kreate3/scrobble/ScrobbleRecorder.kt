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

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.knighthat.kreate3.ui.component.origin
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource

/** A song that counted and is put in the queue again starts a new play when it starts over. */
private val RESTART = 1.seconds

/**
 * Tells the [scrobblers] when a song starts playing and when it was played long enough to count as
 * listened to (see [listenThreshold]), as soon as it was. A song repeated is a new play each time.
 * Songs without a title or an artist, and files another app opened, are left out.
 *
 * Used on the player's thread, [scope] runs on it. [release] before the player is released.
 */
class ScrobbleRecorder(
    private val player: Player,
    private val scrobblers: List<Scrobbler>,
    private val scope: CoroutineScope,
    timeSource: TimeSource = TimeSource.Monotonic,
    private val clock: Clock = Clock.System,
) : Player.Listener {

    private val tracker = PlayTracker(timeSource)
    private var mediaId: String? = null
    private var track: ScrobbleTrack? = null

    /** When the play began, `null` until its song plays. */
    private var startedAt: Instant? = null
    private var isNewPlay = false
    private var hasEnded = false
    private var timer: Job? = null

    init {
        player.addListener(this)
        update()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // The app also replaces the current item, to update what it knows about the song
        val isReplaced = mediaItem?.mediaId == mediaId
                && reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED
        if (!isReplaced || tracker.isCounted && player.currentPosition.milliseconds < RESTART)
            isNewPlay = true
    }

    override fun onEvents(player: Player, events: Player.Events) = update()

    /** Stops telling, a play that is long enough by now still counts. */
    fun release() {
        player.removeListener(this)
        timer?.cancel()
        tracker.update(false, player.playbackParameters.speed)
        count()
    }

    private fun update() {
        val speed = player.playbackParameters.speed
        // Played again after the queue ran out, without moving to another item
        if (isNewPlay || hasEnded && player.isPlaying) {
            // The time up to now belongs to the play before
            tracker.update(false, speed)
            count()
            tracker.reset()
            track = null
            startedAt = null
            isNewPlay = false
            hasEnded = false
        }

        val item = player.currentMediaItem
        mediaId = item?.mediaId
        track = item?.toTrack()
        tracker.update(player.isPlaying, speed)

        val playing = track
        if (player.isPlaying && startedAt == null && playing != null) {
            startedAt = clock.now()
            scrobblers.forEach { it.nowPlaying(playing) }
        }
        if (player.playbackState == Player.STATE_ENDED) hasEnded = true

        count()
        schedule()
    }

    private fun count() {
        val track = track ?: return
        val startedAt = startedAt ?: return
        if (tracker.countIfDue(track.duration))
            scrobblers.forEach { it.listened(track, startedAt) }
    }

    /** Counts the play once it is long enough, the player says nothing at that moment. */
    private fun schedule() {
        timer?.cancel()
        if (startedAt == null) return
        val left = tracker.timeLeft(track?.duration) ?: return
        timer = scope.launch {
            var wait: Duration? = left
            while (wait != null) {
                // Never zero, a rounding short of the threshold would spin
                delay(wait + 1.milliseconds)
                count()
                wait = tracker.timeLeft(track?.duration)
            }
        }
    }

    private fun MediaItem.toTrack(): ScrobbleTrack? {
        val origin = origin ?: return null
        val title = mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() } ?: return null
        val artist = mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: return null
        // The song's length, not the length of a part of it, see withClip
        val isWhole = clippingConfiguration == MediaItem.ClippingConfiguration.UNSET
        val duration = player.duration.takeIf { isWhole && it != C.TIME_UNSET && it > 0 }
            ?: mediaMetadata.durationMs?.takeIf { it > 0 }
        return ScrobbleTrack(
            title = title,
            artist = artist,
            album = mediaMetadata.albumTitle?.toString()?.takeIf { it.isNotBlank() },
            duration = duration?.milliseconds,
            origin = origin,
            songId = mediaId,
            firstArtist = mediaMetadata.albumArtist?.toString(),
        )
    }
}
