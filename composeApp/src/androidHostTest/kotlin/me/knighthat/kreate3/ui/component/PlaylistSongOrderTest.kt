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
import me.knighthat.kreate3.model.PlaylistSongSort
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PlaylistSongOrderTest {

    private fun song(
        id: String,
        title: String? = null,
        album: String? = null,
        durationMs: Long? = null,
    ) = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setAlbumTitle(album)
                .setDurationMs(durationMs)
                .build()
        )
        .build()

    private fun List<MediaItem>.ids() = map { it.mediaId }

    // Playlist order: p, q, r, s
    private val songs = listOf(
        song("p", title = "same", album = "Beta", durationMs = 30_000),
        song("q", title = "Same", album = "Alpha", durationMs = 10_000),
        song("r", title = "Aaa", album = null, durationMs = 50_000),
        song("s", title = null, album = "Alpha", durationMs = null),
    )

    @Test
    fun noReadableFieldKeepsThePlaylistsOrder() {
        assertEquals(listOf("p", "q", "r", "s"), songs.arrangedBy(emptyList(), false).ids())
        assertEquals(listOf("s", "r", "q", "p"), songs.arrangedBy(emptyList(), true).ids())
        // Nothing to read in a source's songs
        assertEquals(
            listOf("p", "q", "r", "s"),
            songs.arrangedBy(listOf(PlaylistSongSort.TOTAL_PLAY_TIME), false).ids(),
        )
    }

    @Test
    fun songsWithNoValueComeLastWhicheverWay() {
        // Titles: Aaa, same and Same (tied, ignoring case), none
        assertEquals(
            listOf("r", "p", "q", "s"),
            songs.arrangedBy(listOf(PlaylistSongSort.NAME), false).ids(),
        )
        // Turned around the tied ones turn around too, the one with none is still last
        assertEquals(
            listOf("q", "p", "r", "s"),
            songs.arrangedBy(listOf(PlaylistSongSort.NAME), true).ids(),
        )
    }

    @Test
    fun theSecondFieldBreaksATie() {
        assertEquals(
            listOf("r", "q", "p", "s"),
            songs.arrangedBy(listOf(PlaylistSongSort.NAME, PlaylistSongSort.DURATION), false).ids(),
        )
        // Album, then length: Alpha (q 10 s, s has none), Beta, none
        assertEquals(
            listOf("q", "s", "p", "r"),
            songs.arrangedBy(listOf(PlaylistSongSort.ALBUM, PlaylistSongSort.DURATION), false)
                .ids(),
        )
    }
}
