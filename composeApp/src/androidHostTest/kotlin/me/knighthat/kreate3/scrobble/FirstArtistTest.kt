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

import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.database.model.SourceArtist
import me.knighthat.kreate3.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Test

class FirstArtistTest {

    private var own: List<String>? = null
    private var credited = listOf(SourceArtist("1", "Neon Coast"), SourceArtist("2", "Tides"))
    private val renamed = mutableMapOf<String, String>()

    private val first = FirstArtist({ own }, { credited }, { renamed[it] })

    private val track = ScrobbleTrack(
        title = "Aurora",
        artist = "Tides, Neon Coast",
        album = null,
        duration = null,
        origin = Origin.YOUTUBE,
        songId = "song",
        firstArtist = "Tides",
    )

    private fun artist() = runBlocking { first.of(track) }

    @Test
    fun aStoredSongHasItsFirstCreditWhateverOrderItsItemShows() =
        assertEquals("Neon Coast", artist())

    @Test
    fun theUsersOwnListComesFirst() {
        own = listOf("Coast", "Other")

        assertEquals("Coast", artist())
    }

    @Test
    fun theUsersNameOfAnArtistIsUsed() {
        renamed["1"] = "Coast"

        assertEquals("Coast", artist())
    }

    @Test
    fun anArtistWithoutANameIsPassedOver() {
        credited = listOf(SourceArtist("1", null), SourceArtist("2", "Tides"))

        assertEquals("Tides", artist())
    }

    @Test
    fun aSongThatIsNotStoredHasTheFirstItsItemNames() {
        credited = emptyList()

        assertEquals("Tides", artist())
    }
}
