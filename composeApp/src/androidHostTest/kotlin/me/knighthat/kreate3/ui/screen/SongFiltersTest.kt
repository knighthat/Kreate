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

package me.knighthat.kreate3.ui.screen

import me.knighthat.kreate3.database.model.Requirement.MUST_HAVE
import me.knighthat.kreate3.database.model.Requirement.MUST_NOT_HAVE
import me.knighthat.kreate3.database.model.Requirement.NEUTRAL
import me.knighthat.kreate3.ui.component.CoverEditMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongFiltersTest {

    @Test
    fun dislikedSongsAreLeftOutAtFirstAndATapShowsThemToo() {
        val atFirst = SongFilters()
        assertEquals(MUST_NOT_HAVE, atFirst.disliked)
        assertEquals(NEUTRAL, atFirst.next(SongTrait.DISLIKED).disliked)
        assertEquals(MUST_HAVE, atFirst.next(SongTrait.DISLIKED).next(SongTrait.DISLIKED).disliked)
    }

    @Test
    fun askingForCachedSongsStopsAskingForDownloadedOnes() {
        val both = SongFilters(downloaded = MUST_HAVE).next(SongTrait.CACHED)
        assertEquals(MUST_HAVE, both.cached)
        assertEquals(NEUTRAL, both.downloaded)

        val swapped = both.next(SongTrait.DOWNLOADED)
        assertEquals(NEUTRAL, swapped.cached)
        assertEquals(MUST_HAVE, swapped.downloaded)
    }

    @Test
    fun theOtherChipStaysUnlessBothWouldBeAskedFor() {
        val leftOut = SongFilters(downloaded = MUST_NOT_HAVE).next(SongTrait.CACHED)
        assertEquals(MUST_NOT_HAVE, leftOut.downloaded)

        val excluding =
            SongFilters(cached = MUST_HAVE, downloaded = NEUTRAL).next(SongTrait.DOWNLOADED)
                .next(SongTrait.DOWNLOADED)
        assertEquals(MUST_NOT_HAVE, excluding.downloaded)
        assertEquals(NEUTRAL, excluding.cached)
    }

    @Test
    fun storageIsReadOnlyWhileAStorageChipIsPicked() {
        assertFalse(SongFilters(disliked = MUST_HAVE).readsStorage)
        assertTrue(SongFilters(cached = MUST_NOT_HAVE).readsStorage)
        assertTrue(SongFilters(downloaded = MUST_HAVE).readsStorage)
    }

    @Test
    fun movingSongsAppliesNoFilterAndRemovingLeavesDislikedOnesOut() {
        val picked = SongFilters(disliked = MUST_HAVE, cached = MUST_HAVE)

        assertEquals(picked, picked.whileEditing(CoverEditMode.NONE))
        assertEquals(SongFilters(cached = MUST_HAVE), picked.whileEditing(CoverEditMode.REMOVE))
        assertEquals(SongFilters(), picked.whileEditing(CoverEditMode.REORDER))
    }
}
