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

package me.knighthat.kreate3.ui.component

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.playback.PlaybackState
import me.knighthat.kreate3.playback.QueueContinuation
import me.knighthat.kreate3.playback.QueueContinuationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.lang.reflect.Proxy

/** The Undo of Play next and Add to queue takes back what they did to the queue. */
@RunWith(RobolectricTestRunner::class)
class UndoAddTest {

    private val playing = song("playing")
    private val added = listOf(song("v1"), song("v2"))
    private val rest = QueueContinuation.YouTubePlaylist("PL1", "a")

    private val items = MutableStateFlow(listOf(playing))
    private val continuation = QueueContinuationState()

    // Keeps a queue and its continuation as the player does
    @Suppress("UNCHECKED_CAST")
    private val controller = Proxy.newProxyInstance(
        PlaybackController::class.java.classLoader,
        arrayOf(PlaybackController::class.java),
    ) { _, method, args ->
        when (method.name) {
            "getQueue" -> items
            "getState" -> MutableStateFlow(PlaybackState(index = 0))
            "add" -> {
                val songs = args[0] as List<MediaItem>
                items.value = items.value.toMutableList().apply { addAll(args[1] as Int, songs) }
                val next = args[2] as QueueContinuation?
                if (next != null && continuation.current.value == null) {
                    continuation.set(next)
                    (args[3] as () -> Unit)()
                }
                Unit
            }

            "dropContinuation" -> {
                continuation.drop(args[0] as QueueContinuation)
                Unit
            }

            "remove" -> {
                items.value = items.value.toMutableList().apply {
                    subList(args[0] as Int, args[1] as Int).clear()
                }
                Unit
            }

            else -> throw UnsupportedOperationException(method.name)
        }
    } as PlaybackController

    private fun song(id: String) = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(id).setIsPlayable(true).build())
        .build()

    private fun add(action: QueueAction) = runBlocking {
        checkNotNull(
            controller.queue(RuntimeEnvironment.getApplication().resources, action, added, rest)
        )
    }

    @Test
    fun undoTakesAwayTheContinuationItsAddGave() {
        for (action in listOf(QueueAction.PLAY_NEXT, QueueAction.ENQUEUE)) {
            add(action).onAction()

            assertEquals(listOf(playing), items.value)
            assertNull("$action", continuation.current.value)
        }
    }

    @Test
    fun undoTakesAwayTheContinuationOnceItMovedOn() {
        val message = add(QueueAction.PLAY_NEXT)
        continuation.advance(rest, QueueContinuation.YouTubePlaylist("PL1", "b"))

        message.onAction()

        assertNull(continuation.current.value)
    }

    @Test
    fun undoKeepsAContinuationTheQueueAlreadyHad() {
        // Of the same playlist too, an earlier call gave it
        for (before in listOf(rest, QueueContinuation.YouTubeRadio("song", "token"))) {
            continuation.set(before)

            add(QueueAction.PLAY_NEXT).onAction()

            assertEquals(before, continuation.current.value)
        }
    }

    @Test
    fun undoKeepsTheContinuationWhileItsSongsCantBeTakenBack() {
        val message = add(QueueAction.PLAY_NEXT)
        // The queue changed around the songs added
        items.value = items.value.reversed()

        message.onAction()

        assertEquals(rest, continuation.current.value)
    }
}
