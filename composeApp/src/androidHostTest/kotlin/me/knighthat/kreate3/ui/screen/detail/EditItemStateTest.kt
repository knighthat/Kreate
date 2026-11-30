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

import me.knighthat.kreate3.database.model.SongClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

/** What the edit screens count as a change and as something that can be applied. */
class EditItemStateTest {

    private val original = ItemDraft("Afterglow", "Neon Coast\nThe Tides")

    private fun state(draft: ItemDraft, saved: ItemDraft = original) =
        EditItemState(original, saved, draft)

    @Test
    fun noChangeThatShowsIsNoChange() {
        assertFalse(state(original).dirty)
        // Spaces around the name and empty lines aren't kept anyway
        assertFalse(
            state(
                original.copy(
                    name = " Afterglow ",
                    artists = "Neon Coast\n\n The Tides "
                )
            ).dirty
        )
        assertTrue(state(original.copy(name = "Afterglow 2")).dirty)
        assertTrue(state(original.copy(artists = "Neon Coast")).dirty)
    }

    @Test
    fun changeIsMeasuredAgainstWhatIsSaved() {
        val saved = original.copy(name = "Mine")
        assertFalse(state(saved, saved).dirty)
        assertTrue(state(original, saved).dirty)
    }

    @Test
    fun aNewStartOrEndIsAChange() {
        assertTrue(state(original.copy(clip = SongClip(start = 5.seconds))).dirty)
        assertTrue(state(original.copy(clip = SongClip(end = 5.seconds))).dirty)
    }

    @Test
    fun theEndsOfTheSongAreNoStartAndNoEnd() {
        assertEquals(SongClip(), clipOf(0f, 200f, length = 200, previousStart = 0))
        assertEquals(
            SongClip(12.seconds, 180.seconds),
            clipOf(11.6f, 180.4f, length = 200, previousStart = 0),
        )
    }

    @Test
    fun aPartIsAtLeastASecond() {
        // The end dragged onto the start, which stays
        assertEquals(
            SongClip(50.seconds, 51.seconds),
            clipOf(50f, 50f, length = 200, previousStart = 50),
        )
        // The start dragged onto the end, which stays
        assertEquals(
            SongClip(79.seconds, 80.seconds),
            clipOf(80f, 80f, length = 200, previousStart = 20),
        )
        // At the end of the song
        assertEquals(
            SongClip(start = 199.seconds),
            clipOf(200f, 200f, length = 200, previousStart = 20),
        )
    }

    @Test
    fun onlyAnItemWithoutANameCanKeepItEmpty() {
        assertFalse(state(original.copy(name = " ")).valid)
        val unnamed = ItemDraft()
        assertTrue(EditItemState(unnamed, unnamed, unnamed).valid)
        assertEquals(listOf("Neon Coast", "The Tides"), original.artistList)
    }
}
