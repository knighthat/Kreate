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

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import me.knighthat.kreate3.database.model.SongClip

/**
 * The app's player. Repeating one song and shuffling exclude each other, whoever sets them, the
 * app or the system's media controls: repeating one turns shuffling off, and shuffling turns
 * repeating one off. Repeating all and shuffling go together.
 *
 * Songs added with [playNext] while shuffling play next in the shuffled order too, until shuffling
 * is turned on or off: the shuffle then takes them like any other song still to play. Added while
 * not shuffling, they sit at a random spot of the shuffled order, as every added song does.
 *
 * Replacing the whole queue or emptying it runs [onQueueReplaced] with how many songs the new one
 * has: what the old queue was to go on with, see [QueueContinuation], doesn't belong to it.
 */
@OptIn(UnstableApi::class)
class KreatePlayer(
    private val player: ExoPlayer,
    private val onQueueReplaced: (size: Int) -> Unit = {},
    /** How loud each song plays, what the player's [LoudnessGainProcessor] reads. */
    val gains: LoudnessGains = LoudnessGains(),
) : ExoPlayer by player {

    private val placement = NextPlacement()

    /** Run when the app or a media control changes what is repeated. */
    var onRepeatChosen: (repeatMode: Int) -> Unit = {}

    /** Run when the app or a media control turns shuffling on or off. */
    var onShuffleChosen: (shuffle: Boolean) -> Unit = {}

    /** Whether repeating or shuffling were set since the player was made, besides [applyModes]. */
    var modesChosen = false
        private set

    init {
        player.shuffleOrder = KreateShuffleOrder(placement)
    }

    override fun getAudioSessionId(): Int = player.audioSessionId

    override fun setMediaItems(mediaItems: List<MediaItem>) {
        onQueueReplaced(mediaItems.size)
        player.setMediaItems(mediaItems)
    }

    override fun setMediaItems(mediaItems: List<MediaItem>, resetPosition: Boolean) {
        onQueueReplaced(mediaItems.size)
        player.setMediaItems(mediaItems, resetPosition)
    }

    override fun setMediaItems(
        mediaItems: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ) {
        onQueueReplaced(mediaItems.size)
        player.setMediaItems(mediaItems, startIndex, startPositionMs)
    }

    override fun clearMediaItems() {
        onQueueReplaced(0)
        player.clearMediaItems()
    }

    override fun setRepeatMode(repeatMode: Int) {
        modesChosen = true
        if (repeatMode == Player.REPEAT_MODE_ONE) shuffleModeEnabled = false
        if (repeatMode == player.repeatMode) return

        player.repeatMode = repeatMode
        onRepeatChosen(repeatMode)
    }

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        modesChosen = true
        if (shuffleModeEnabled && player.repeatMode == Player.REPEAT_MODE_ONE) {
            player.repeatMode = Player.REPEAT_MODE_OFF
            onRepeatChosen(Player.REPEAT_MODE_OFF)
        }
        if (shuffleModeEnabled == player.shuffleModeEnabled) return

        shuffle(shuffleModeEnabled)
        onShuffleChosen(shuffleModeEnabled)
    }

    /**
     * Sets both without it counting as a choice, see [onRepeatChosen]. Repeating one wins over
     * shuffling.
     */
    fun applyModes(@Player.RepeatMode repeatMode: Int, shuffle: Boolean) {
        player.repeatMode = repeatMode
        val shuffled = shuffle && repeatMode != Player.REPEAT_MODE_ONE
        if (shuffled != player.shuffleModeEnabled) shuffle(shuffled)
    }

    /** Turns shuffling and repeating off, as the app does before starting a list. */
    fun resetModes() {
        modesChosen = true
        applyModes(Player.REPEAT_MODE_OFF, false)
    }

    /**
     * Adds [items] right after the current item, in their order, and plays them next in the
     * shuffled order too when shuffling. With nothing queued they become the queue.
     */
    fun playNext(items: List<MediaItem>) {
        if (items.isEmpty()) return
        if (mediaItemCount == 0) return addMediaItems(items)

        val current = currentMediaItemIndex
        placement.anchor = if (shuffleModeEnabled) current else C.INDEX_UNSET
        try {
            // The shuffled order is made while adding
            addMediaItems(current + 1, items)
        } finally {
            placement.anchor = C.INDEX_UNSET
        }
    }

    /**
     * Gives every queued song the part of it [clips] now has, by song id. The queue stays as it
     * is, its shuffled order included, and what it goes on with too.
     *
     * A song whose part changed is loaded again. The current one goes on where it was, or from
     * the new start when that place isn't part of it anymore.
     */
    fun applyClips(clips: Map<String, SongClip>) {
        val items = List(mediaItemCount, ::getMediaItemAt)
        val updated = items.map { it.withClip(clips[it.mediaId]) }
        val changed = items.indices.filter { items[it] !== updated[it] }
        if (changed.isEmpty()) return

        val order = player.shuffleOrder
        val current = currentMediaItemIndex
        if (current in changed) {
            val position = clippedPosition(
                currentPosition,
                items[current].clippingConfiguration,
                updated[current].clippingConfiguration,
            )
            // Replacing only the current item would move on to another song. Past this class,
            // so the queue isn't taken for a new one
            if (playbackState == Player.STATE_ENDED) player.pause()
            player.setMediaItems(updated, current, position)
        } else {
            // Not replaced in place: a source playing a part would take the item and keep it
            changed.forEach {
                player.removeMediaItem(it)
                player.addMediaItem(it, updated[it])
            }
        }
        // The same songs at the same places, in the order they had
        player.shuffleOrder = order
    }

    /** Plays in the order of [positions], the playlist positions of a restored queue. */
    fun restoreShuffledOrder(positions: IntArray) {
        val order = player.shuffleOrder as? KreateShuffleOrder ?: return
        player.shuffleOrder = order.restored(positions)
    }

    private fun shuffle(enabled: Boolean) {
        // The order changes while it's not used, so the next song doesn't change under the player
        if (enabled) scramblePinned()
        player.shuffleModeEnabled = enabled
        if (!enabled) scramblePinned()
    }

    /** Hands the songs added with [playNext] over to the shuffle. */
    private fun scramblePinned() {
        val order = player.shuffleOrder as? KreateShuffleOrder ?: return
        val scrambled = order.scrambled(player.currentMediaItemIndex)
        if (scrambled !== order) player.shuffleOrder = scrambled
    }
}
