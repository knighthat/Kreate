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

import android.os.Bundle
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.ui.component.EXTRA_ORIGIN
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ScrobbleRecorderTest {

    private val player = FakePlayer()
    private val playing = mutableListOf<String>()
    private val listened = mutableListOf<String>()

    private val scrobbler = object : Scrobbler {

        override fun nowPlaying(track: ScrobbleTrack) {
            playing += track.title
        }

        override fun listened(track: ScrobbleTrack, startedAt: Instant) {
            listened += track.title
        }
    }

    private fun TestScope.record() =
        ScrobbleRecorder(player, listOf(scrobbler), backgroundScope, testScheduler.timeSource)

    private fun TestScope.pass(seconds: Int) {
        advanceTimeBy(seconds.seconds)
        runCurrent()
    }

    private fun song(id: String, origin: Origin? = Origin.YOUTUBE, artist: String? = "Coast") =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(id)
                    .setArtist(artist)
                    .setExtras(Bundle().apply { origin?.let { putString(EXTRA_ORIGIN, it.name) } })
                    .build()
            )
            .build()

    @Test
    fun aSongCountsHalfWayWhileItStillPlays() = runTest {
        player.set(song("a"))
        record()
        player.play(true)

        pass(99)
        assertEquals(listOf("a"), playing)
        assertEquals(emptyList<String>(), listened)
        pass(2)
        assertEquals(listOf("a"), listened)
        pass(200)
        assertEquals(listOf("a"), listened)
    }

    @Test
    fun aSongLeftEarlyDoesNotCount() = runTest {
        player.set(song("a"), song("b"))
        record()
        player.play(true)

        pass(50)
        player.move(1)
        pass(101)

        assertEquals(listOf("a", "b"), playing)
        assertEquals(listOf("b"), listened)
    }

    @Test
    fun pausedTimeDoesNotCount() = runTest {
        player.set(song("a"))
        record()
        player.play(true)
        pass(60)
        player.play(false)
        pass(600)
        assertEquals(emptyList<String>(), listened)

        player.play(true)
        pass(41)
        assertEquals(listOf("a"), listened)
    }

    @Test
    fun aSongAddedAgainAfterItPlayedCountsAgain() = runTest {
        player.set(song("a"), song("a"))
        record()
        player.play(true)
        pass(101)
        player.move(1)
        pass(101)

        assertEquals(listOf("a", "a"), listened)
    }

    @Test
    fun filesOfOtherAppsAndSongsWithoutAnArtistAreLeftOut() = runTest {
        player.set(song("file", origin = null), song("nameless", artist = null))
        record()
        player.play(true)
        pass(150)
        player.move(1)
        pass(150)

        assertEquals(emptyList<String>(), playing)
        assertEquals(emptyList<String>(), listened)
    }

    /** A player that only says what it plays, its songs are 200 s long. */
    private class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {

        private var items = emptyList<MediaItem>()
        private var index = 0
        private var isPlaying = false

        fun set(vararg songs: MediaItem) = change { items = songs.toList() }

        fun play(play: Boolean) = change { isPlaying = play }

        fun move(to: Int) = change { index = to }

        private fun change(block: () -> Unit) {
            block()
            invalidateState()
            shadowOf(Looper.getMainLooper()).idle()
        }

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
            .setPlayWhenReady(isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .build()

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> =
            Futures.immediateVoidFuture()
    }
}
