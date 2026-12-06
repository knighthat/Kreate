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
package me.knighthat.kreate3.ui.screen.account

import me.knighthat.kreate3.database.model.DownloadedSong
import me.knighthat.kreate3.database.model.UserSongView
import me.knighthat.kreate3.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class DownloadedOrderTest {

    private fun song(
        id: String,
        name: String?,
        at: Long,
        seconds: Int? = null,
        origin: Origin = Origin.LOCAL,
    ) = DownloadedSong(
        UserSongView(id, origin, name = name, duration = seconds?.seconds),
        Instant.fromEpochMilliseconds(at),
    )

    private val songs = listOf(
        song("a", "banana", at = 1_000, seconds = 200),
        song("b", "Apple", at = 3_000, seconds = 100, origin = Origin.YOUTUBE),
        song("c", "cherry", at = 2_000),
        song("d", null, at = 4_000, seconds = 100),
    )
    private val sizes = mapOf("a" to 30L, "b" to 10L, "d" to 10L)

    private fun order(vararg sort: DownloadedSort, reversed: Boolean = false) =
        songs.sortedBy(sort.toList(), reversed, sizes).map { it.song.songId }

    @Test
    fun theTimeOfTheDownloadOrdersFromTheOldestOrTheNewest() {
        assertEquals(listOf("a", "c", "b", "d"), order(DownloadedSort.DOWNLOADED_AT))
        assertEquals(
            listOf("d", "b", "c", "a"),
            order(DownloadedSort.DOWNLOADED_AT, reversed = true),
        )
    }

    @Test
    fun titlesIgnoreCaseAndASongWithoutOneComesLastEitherWay() {
        assertEquals(listOf("b", "a", "c", "d"), order(DownloadedSort.NAME))
        assertEquals(listOf("c", "a", "b", "d"), order(DownloadedSort.NAME, reversed = true))
    }

    @Test
    fun songsThatTieGoByTheNextFieldThenByTitle() {
        // b and d are both 100 seconds long, c has no length
        assertEquals(
            listOf("b", "d", "a", "c"),
            order(DownloadedSort.DURATION),
        )
        assertEquals(
            listOf("b", "d", "a", "c"),
            order(DownloadedSort.SIZE, DownloadedSort.NAME),
        )
        assertEquals(
            listOf("a", "b", "d", "c"),
            order(DownloadedSort.SIZE, reversed = true),
        )
    }

    @Test
    fun noFieldsSortsByTitle() {
        assertEquals(listOf("b", "a", "c", "d"), order())
    }
}
