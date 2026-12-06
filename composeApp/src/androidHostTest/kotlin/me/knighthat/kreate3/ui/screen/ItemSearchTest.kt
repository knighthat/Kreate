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
import org.junit.Assert.assertSame
import org.junit.Test

class ItemSearchTest {

    private val names = listOf("Quan Sơn Tửu", "Xích Linh", "Bohemian Rhapsody")

    private val search = ItemSearch<String>(listOf({ it })) { name, query ->
        name.contains(query, ignoreCase = true)
    }

    @Test
    fun anEmptyRequestKeepsTheList() {
        assertSame(names, search.narrow(names, SearchRequest("", false)))
    }

    @Test
    fun anExactSearchKeepsTheListsOrder() {
        assertEquals(listOf("Xích Linh"), search.narrow(names, SearchRequest("Linh", false)))
        assertEquals(emptyList<String>(), search.narrow(names, SearchRequest("zich linh", false)))
    }

    @Test
    fun aFuzzySearchFindsWhatExactDoesNot() {
        assertEquals(
            listOf("Xích Linh"),
            search.narrow(names, SearchRequest("zich linh", true, 70))
        )
    }

    @Test
    fun theSameListIsIndexedOnce() {
        val first = search.narrow(names, SearchRequest("rhapsody", true))
        val second = search.narrow(names, SearchRequest("rhapsodyy", true))
        assertEquals(listOf("Bohemian Rhapsody"), first)
        assertEquals(first, second)
    }
}
