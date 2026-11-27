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

import me.knighthat.kreate3.model.Origin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginChoiceTest {

    @Test
    fun aTapGoesFromOffToShownToExcludedToOff() {
        val shown = OriginChoice().next(Origin.YOUTUBE)
        assertEquals(OriginChoice(shown = setOf(Origin.YOUTUBE)), shown)

        val excluded = shown.next(Origin.YOUTUBE)
        assertEquals(OriginChoice(excluded = setOf(Origin.YOUTUBE)), excluded)

        assertEquals(OriginChoice(), excluded.next(Origin.YOUTUBE))
    }

    @Test
    fun withoutExclusionATapGoesFromShownToOff() {
        val shown = OriginChoice(shown = setOf(Origin.LOCAL))
        assertEquals(OriginChoice(), shown.next(Origin.LOCAL, canExclude = false))
    }

    @Test
    fun excludedOriginsAreLeftOutEvenWhileEveryOriginShows() {
        val choice = OriginChoice(excluded = setOf(Origin.YOUTUBE))
        assertTrue(choice.keeps(Origin.LOCAL))
        assertFalse(choice.keeps(Origin.YOUTUBE))

        val narrowed = OriginChoice(shown = setOf(Origin.LOCAL), excluded = setOf(Origin.YOUTUBE))
        assertTrue(narrowed.keeps(Origin.LOCAL))
        assertFalse(narrowed.keeps(Origin.OPEN_SUBSONIC))
    }

    @Test
    fun oneSourceOffersNoChipUntilSomethingIsPicked() {
        val local = setOf(Origin.LOCAL)
        assertEquals(emptyList<Origin>(), OriginChoice().choices(local))
        assertEquals(listOf(Origin.LOCAL), OriginChoice().choices(local, always = true))
        // A lone source that's excluded can still be turned back on
        assertEquals(
            listOf(Origin.LOCAL),
            OriginChoice(excluded = local).choices(local),
        )
        // In the enum's order, whatever the order they came in
        assertEquals(
            Origin.entries.filter { it == Origin.LOCAL || it == Origin.YOUTUBE },
            OriginChoice().choices(setOf(Origin.LOCAL, Origin.YOUTUBE)),
        )
    }
}
