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

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import me.knighthat.kreate3.database.model.QueuedSong
import me.knighthat.kreate3.database.model.QueuedSongDetails
import me.knighthat.kreate3.database.model.UserSongView
import me.knighthat.kreate3.database.repository.QueueRepository
import me.knighthat.kreate3.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.time.Duration.Companion.seconds

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PersistentQueueTest {

    private val player = FakePlayer()
    private val saved = FakeQueue(listOf("a", "b"))

    private fun TestScope.persist(restores: suspend () -> Boolean = { true }) = PersistentQueue(
        player = player,
        queue = saved,
        scope = backgroundScope,
        writeScope = backgroundScope,
        queued = { it },
        restores = restores,
        // The settings need Koin, which a test has none of
        isEnabled = { true },
        settings = { flowOf(true to 10) },
    )

    private fun TestScope.start() {
        runCurrent()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun theSavedQueueComesBackAtStart() = runTest {
        persist()
        start()

        assertEquals(listOf("a", "b"), player.ids)
        assertTrue(!saved.isCleared)
    }

    // KreateTV with background playback off, after a start that wasn't a close
    @Test
    fun aQueueThatIsNotWantedStaysOutOfThePlayerAndIsDeleted() = runTest {
        persist(restores = { false })
        start()

        assertEquals(emptyList<String>(), player.ids)
        assertTrue(saved.isCleared)
    }

    @Test
    fun theSavedQueueIsOnlyAskedAboutOnce() = runTest {
        var asked = 0
        persist(restores = { asked++; true })
        start()

        assertEquals(1, asked)
    }

    /** What is saved, as the saved queue gives it back. */
    private class FakeQueue(songs: List<String>) : QueueRepository {

        private var songs = songs
        var isCleared = false
            private set

        override fun queue(): Flow<List<QueuedSong>> = flowOf(emptyList())

        override suspend fun list(): List<QueuedSong> = emptyList()

        override suspend fun details(): List<QueuedSongDetails> = songs.mapIndexed { index, id ->
            QueuedSongDetails(
                song = UserSongView(
                    songId = id,
                    origin = Origin.YOUTUBE,
                    name = id,
                    duration = 200.seconds,
                ),
                position = if (index == 0) 0L else null,
            )
        }

        override suspend fun replace(songIds: List<String>, current: Int, position: Long) = Unit

        override suspend fun setPosition(index: Int, position: Long) = Unit

        override suspend fun insert(index: Int, songIds: List<String>) = Unit

        override suspend fun remove(index: Int, count: Int) = Unit

        override suspend fun move(index: Int, count: Int, to: Int) = Unit

        override suspend fun clear() {
            songs = emptyList()
            isCleared = true
        }
    }

    /** A player that only keeps the queue it is given. */
    private class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {

        private var items = emptyList<MediaItem>()
        private var index = 0

        val ids: List<String> get() = items.map { it.mediaId }

        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().build())
            .setPlaylist(
                items.mapIndexed { position, item ->
                    MediaItemData.Builder(position)
                        .setMediaItem(item)
                        .setMediaMetadata(item.mediaMetadata)
                        .setDurationUs(200_000_000)
                        .build()
                }
            )
            .setCurrentMediaItemIndex(index)
            .setPlaybackState(if (items.isEmpty()) Player.STATE_IDLE else Player.STATE_READY)
            .build()

        override fun handleSetMediaItems(
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<*> {
            items = mediaItems
            index = startIndex.coerceAtLeast(0)
            return Futures.immediateVoidFuture()
        }
    }
}
