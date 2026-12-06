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
package me.knighthat.kreate3.ui.screen.home

import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import me.knighthat.kreate3.model.AlbumListSort
import me.knighthat.kreate3.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LibraryOrderTest {

    private fun album(
        id: String,
        title: String,
        year: Int? = null,
        origin: Origin = Origin.LOCAL,
    ) = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setReleaseYear(year)
                .setExtras(Bundle().apply { putString("origin", origin.name) })
                .build()
        )
        .build()

    private fun List<MediaItem>.ids() = map { it.mediaId }

    private fun merge(
        stored: List<MediaItem>,
        live: List<MediaItem>,
        sortedBy: List<AlbumListSort>,
        reversed: Boolean = false,
        first: Set<String> = emptySet(),
    ) = mergeLive(
        stored, live, sortedBy, reversed, AlbumListSort::liveKey, AlbumListSort.NAME, first
    )

    // The database's order by title
    private val stored = listOf(
        album("a", "Apple", 2020),
        album("c", "Cherry", 2018),
    )
    private val live = listOf(
        album("z", "Zed", 2019, Origin.OPEN_SUBSONIC),
        album("b", "banana", 2021, Origin.OPEN_SUBSONIC),
    )

    @Test
    fun liveItemsTakeTheirPlaceAmongTheStoredOnes() {
        assertEquals(
            listOf("a", "b", "c", "z"),
            merge(stored, live, listOf(AlbumListSort.NAME)).ids(),
        )
    }

    @Test
    fun theOrderTurnsAroundForTheDatabaseListsFromItsEnd() {
        assertEquals(
            listOf("z", "c", "b", "a"),
            merge(stored.reversed(), live, listOf(AlbumListSort.NAME), reversed = true).ids(),
        )
    }

    @Test
    fun aSortFieldTheLiveItemsHaveDecidesTooAndTiesGoByName() {
        // Database order by year: c (2018), a (2020)
        assertEquals(
            listOf("c", "z", "a", "b"),
            merge(stored.reversed(), live, listOf(AlbumListSort.YEAR)).ids(),
        )
    }

    @Test
    fun aFieldTheLiveItemsLackPutsTheStoredOnesFirst() {
        assertEquals(
            listOf("a", "c", "b", "z"),
            merge(stored, live, listOf(AlbumListSort.TOTAL_PLAY_TIME)).ids(),
        )
    }

    @Test
    fun aLiveItemAlreadyStoredIsListedOnce() {
        val same = album("a", "Apple", 2020, Origin.LOCAL)
        assertEquals(
            listOf("a", "c"),
            merge(stored, listOf(same), listOf(AlbumListSort.NAME)).ids(),
        )
    }

    @Test
    fun firstStoredItemsStayAheadOfTheLiveOnes() {
        assertEquals(
            listOf("c", "a", "b", "z"),
            merge(
                listOf(stored[1], stored[0]),
                live,
                listOf(AlbumListSort.NAME),
                first = setOf("c")
            ).ids(),
        )
    }
}
