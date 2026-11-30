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
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import me.knighthat.kreate3.database.model.SongClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.time.Duration.Companion.seconds

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class SongClipsTest {

    private val clip = SongClip(10.seconds, 50.seconds)

    private fun item(id: String) =
        MediaItem.Builder().setMediaId(id).setUri("kreate://YOUTUBE/$id").build()

    /** A player with the songs [ids] queued, not loading them. */
    private fun player(vararg ids: String, replaced: () -> Unit = {}): KreatePlayer {
        val player = KreatePlayer(
            player = ExoPlayer.Builder(RuntimeEnvironment.getApplication())
                .setMediaSourceFactory(factory())
                .build(),
            onQueueReplaced = { replaced() },
        )
        player.setMediaItems(ids.map(::item), 1, 20_000)
        return player
    }

    private fun factory() = ClippingSourceFactory(
        ProgressiveMediaSource.Factory(
            DefaultDataSource.Factory(RuntimeEnvironment.getApplication())
        )
    )

    private val KreatePlayer.ids: List<String>
        get() = List(mediaItemCount) { getMediaItemAt(it).mediaId }

    @Test
    fun anItemTakesItsPartAndGivesItBack() {
        val whole = item("a")
        assertSame(whole, whole.withClip(null))

        val clipped = whole.withClip(clip)
        assertEquals(10_000, clipped.clippingConfiguration.startPositionMs)
        assertEquals(50_000, clipped.clippingConfiguration.endPositionMs)
        assertSame(clipped, clipped.withClip(clip))
        assertEquals(
            MediaItem.ClippingConfiguration.UNSET,
            clipped.withClip(null).clippingConfiguration,
        )
        assertEquals(
            C.TIME_END_OF_SOURCE,
            whole.withClip(SongClip(start = 10.seconds)).clippingConfiguration.endPositionMs,
        )
    }

    @Test
    fun onlyAnItemWithAPartIsClipped() {
        val factory = factory()
        assertTrue(factory.createMediaSource(item("a").withClip(clip)) is ClippingMediaSource)

        val whole = factory.createMediaSource(item("a"))
        assertTrue(whole.canUpdateMediaItem(item("a")))
        // Updating it in place would go on playing the whole song
        assertFalse(whole.canUpdateMediaItem(item("a").withClip(clip)))
    }

    @Test
    fun thePlaceInTheSongIsKeptUnlessThePartLeavesItOut() {
        val whole = MediaItem.ClippingConfiguration.UNSET
        val part = item("a").withClip(clip).clippingConfiguration
        assertEquals(10_000, clippedPosition(20_000, whole, part))
        assertEquals(20_000, clippedPosition(10_000, part, whole))
        // Before the new start, and past the new end
        assertEquals(0, clippedPosition(5_000, whole, part))
        assertEquals(0, clippedPosition(60_000, whole, part))
    }

    @Test
    fun aPartOfTheCurrentSongKeepsTheQueueAndThePlace() {
        var replaced = 0
        val player = player("a", "b", "c", replaced = { replaced++ })
        player.shuffleModeEnabled = true
        player.restoreShuffledOrder(intArrayOf(2, 1, 0))
        replaced = 0

        player.applyClips(mapOf("b" to clip))

        assertEquals(listOf("a", "b", "c"), player.ids)
        assertEquals(1, player.currentMediaItemIndex)
        assertEquals(10_000, player.currentPosition)
        assertEquals(listOf(2, 1, 0), player.currentTimeline.shuffledOrder())
        assertEquals(0, replaced)
        assertEquals(10_000, player.getMediaItemAt(1).clippingConfiguration.startPositionMs)
        player.release()
    }

    @Test
    fun aPartOfAnotherSongLeavesTheCurrentOneAlone() {
        val player = player("a", "b", "c")
        player.shuffleModeEnabled = true
        player.restoreShuffledOrder(intArrayOf(1, 2, 0))
        val current = player.currentTimeline.getWindow(1, Timeline.Window()).uid

        player.applyClips(mapOf("a" to clip, "c" to clip))

        assertEquals(listOf("a", "b", "c"), player.ids)
        assertEquals(1, player.currentMediaItemIndex)
        assertEquals(20_000, player.currentPosition)
        assertEquals(
            current,
            player.currentTimeline.getWindow(1, Timeline.Window()).uid,
        )
        assertEquals(listOf(1, 2, 0), player.currentTimeline.shuffledOrder())
        assertNull(player.playerError)
        player.release()
    }
}
