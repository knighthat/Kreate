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

package me.knighthat.kreate3.ui.screen.detail

import androidx.media3.common.MediaItem
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistReorderTest {

    private val playlist = listOf("a", "b", "c", "d")

    private fun <T> List<T>.moved(from: Int, to: Int): List<T> =
        toMutableList().apply { add(to, removeAt(from)) }

    /** [playlist] with [song] right after [after], as the repository moves it. */
    private fun saved(song: String, after: String?): List<String> =
        (playlist - song).toMutableList().apply {
            add(if (after == null) 0 else indexOf(after) + 1, song)
        }

    private fun everyDropIsSaved(reversed: Boolean) {
        val listed = if (reversed) playlist.asReversed() else playlist
        for (from in listed.indices) {
            for (to in listed.indices) {
                val dropped = listed.moved(from, to)

                val order = saved(listed[from], songBefore(dropped, to, reversed))

                assertEquals(
                    "From $from to $to",
                    dropped,
                    if (reversed) order.asReversed() else order,
                )
            }
        }
    }

    @Test
    fun aSongStaysWhereItIsDropped() = everyDropIsSaved(reversed = false)

    @Test
    fun aSongStaysWhereItIsDroppedInTheReversedOrder() = everyDropIsSaved(reversed = true)

    @Test
    fun theBottomOfTheReversedOrderIsThePlaylistsStart() {
        assertEquals(null, songBefore(listOf("d", "c", "a", "b"), 3, reversed = true))
        assertEquals("c", songBefore(listOf("d", "a", "c", "b"), 1, reversed = true))
    }

    @Test
    fun theSongsLeftOutOfAnEditKeepTheirPlaces() {
        val all = listOf("a", "hidden", "b", "c").map { MediaItem.Builder().setMediaId(it).build() }
        val [a, _, _, c] = all

        // "b" taken out, "c" moved before "a"
        val after = all.rearranged(listOf(c, a), hidden = setOf("hidden"))

        assertEquals(listOf("c", "hidden", "a"), after.map { it.mediaId })
    }
}
