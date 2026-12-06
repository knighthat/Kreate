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

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTextTest {

    private fun search(fuzzy: Boolean = false, cutoff: Int = 80) =
        SearchText({ 3 }, { fuzzy }, { cutoff })

    @Test
    fun theBarStartsAsTheSettingSays() {
        assertTrue(search(fuzzy = true).fuzzy.value)
        assertFalse(search(fuzzy = false).fuzzy.value)
    }

    @Test
    fun theToggleKeepsItsStateAndTheTextStaysWithIt() {
        val search = search()
        search.type(" queen ")
        search.setFuzzy(true)
        assertEquals(SearchRequest("queen", true), search.currentRequest)
        search.setFuzzy(false)
        assertEquals(SearchRequest("queen", false), search.currentRequest)
    }

    @Test
    fun aFuzzySearchBelowTheMinimumLeavesTheListWhole() {
        val search = search(fuzzy = true)
        search.type("qu")
        assertTrue(search.currentRequest.isEmpty)
        assertTrue(search.tooShort)
        search.type("que")
        assertEquals(SearchRequest("que", true), search.currentRequest)
    }

    @Test
    fun anExactSearchStartsAtOneCharacter() {
        val search = search()
        search.type("q")
        assertEquals(SearchRequest("q", false), search.currentRequest)
    }

    @Test
    fun clearingEmptiesTheRequest() {
        val search = search(fuzzy = true)
        search.type("queen")
        search.clear()
        assertTrue(search.currentRequest.isEmpty)
        assertTrue(search.fuzzy.value)
    }

    @Test
    fun aFuzzyRequestCarriesTheCutoff() {
        val search = search(fuzzy = true, cutoff = 90)
        search.type("queen")
        assertEquals(SearchRequest("queen", true, 90), search.currentRequest)
    }
}
