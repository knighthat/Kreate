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

package me.knighthat.kreate3.tv.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.preferences.Preference
import org.koin.compose.koinInject

/** Opens the player screen, provided by `KreateApp`. */
val LocalOpenPlayer = staticCompositionLocalOf<() -> Unit> { {} }

/** What a list's buttons do with its songs, like the phone's queue actions. */
enum class QueueAction {
    /** Replaces the queue with the songs, in their order. */
    PLAY,

    /** Replaces the queue with the songs, in a random order. */
    SHUFFLE,

    /** Puts the songs after the one playing. */
    PLAY_NEXT,

    /** Puts the songs at the end of the queue. */
    ENQUEUE
}

private val MediaItem.isPlayable: Boolean
    get() = mediaMetadata.isPlayable == true

/**
 * Does [action] with the songs of [songs] that can be played, like the phone's: Play and Shuffle
 * start the list with shuffling and repeating off. With nothing queued (the player stopped), Play
 * next and Add to queue start a new queue with the songs instead, there is nothing to add to.
 *
 * @return whether a new queue started, the player is worth showing then
 */
private fun PlaybackController.queue(action: QueueAction, songs: List<MediaItem>): Boolean {
    val playable = songs.filter { it.isPlayable }
    if (playable.isEmpty()) return false

    val adds = action == QueueAction.PLAY_NEXT || action == QueueAction.ENQUEUE
    if (adds && queue.value.isEmpty()) {
        play(playable)
        return true
    }

    when (action) {
        QueueAction.PLAY -> {
            resetModes()
            play(playable)
        }

        QueueAction.SHUFFLE -> {
            resetModes()
            play(playable.shuffled())
        }

        QueueAction.ENQUEUE -> add(playable, queue.value.size)
        QueueAction.PLAY_NEXT -> add(playable, state.value.index + 1)
    }
    return action == QueueAction.PLAY || action == QueueAction.SHUFFLE
}

/**
 * Runs a [QueueAction] with what [songs] gives at the time; the player opens once a new queue
 * starts: Play and Shuffle, or Play next and Add to queue with nothing queued.
 */
@Composable
fun rememberQueueActions(songs: suspend () -> List<MediaItem>): (QueueAction) -> Unit {
    val playback = koinInject<PlaybackController>()
    val openPlayer = LocalOpenPlayer.current
    val scope = rememberCoroutineScope()
    val currentSongs by rememberUpdatedState(songs)

    return remember(playback, openPlayer, scope) {
        { action ->
            scope.launch {
                val songs = currentSongs()
                // The list can be a whole library, the controller can be called from any thread
                val started = withContext(Dispatchers.Default) { playback.queue(action, songs) }
                if (started) openPlayer()
            }
        }
    }
}

/**
 * What picking a song of a list does, then opens the player: a radio from the song while [radio]
 * is on, else the song followed by the playable songs after it in what [songs] gives. A song that
 * can't be played does nothing.
 *
 * @param radio the setting of the list, like the Songs tab's, `null` for a list that always plays
 * from the song, like an album
 */
@Composable
fun rememberSongClick(
    radio: Preference<Boolean>?,
    songs: suspend () -> List<MediaItem>,
): (MediaItem) -> Unit {
    val playback = koinInject<PlaybackController>()
    val openPlayer = LocalOpenPlayer.current
    val scope = rememberCoroutineScope()
    val currentSongs by rememberUpdatedState(songs)

    return remember(playback, openPlayer, scope, radio) {
        { song ->
            if (song.isPlayable) scope.launch {
                if (radio?.value == true) {
                    playback.radio(song)
                } else {
                    val list = currentSongs()
                    withContext(Dispatchers.Default) {
                        val below = list.dropWhile { it.mediaId != song.mediaId }
                            .drop(1)
                            .filter { it.isPlayable }
                        playback.play(listOf(song) + below)
                    }
                }
                openPlayer()
            }
        }
    }
}
