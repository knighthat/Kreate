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

package me.knighthat.kreate3.database.paging

import androidx.paging.PagingSource.LoadParams
import androidx.paging.PagingSource.LoadResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

internal class KeysetPagingSourceTest {

    /** Rows 1 to [size], their own keys, read from [KeysetPage] like the database would. */
    private fun source(size: Int = 1_000) = KeysetPagingSource<Int, Int>(
        keyOf = { it },
        load = { page ->
            val rows = if (page.backwards) {
                (1..size).reversed().filter { row ->
                    page.key == null || if (page.inclusive) row <= page.key else row < page.key
                }
            } else {
                (1..size).filter { row ->
                    page.key == null || if (page.inclusive) row >= page.key else row > page.key
                }
            }
            rows.take(page.limit)
        },
    )

    private suspend fun KeysetPagingSource<Int, Int>.page(params: LoadParams<Int>) =
        load(params) as LoadResult.Page<Int, Int>

    @Test
    fun theFirstPageStartsTheListAndPointsToTheNext() = runBlocking {
        val page = source().page(LoadParams.Refresh(null, 400, false))

        assertEquals((1..400).toList(), page.data)
        assertNull(page.prevKey)
        assertEquals(400, page.nextKey)
    }

    @Test
    fun aPageGoesOnAfterTheKeyOfTheOneBefore() = runBlocking {
        val page = source().page(LoadParams.Append(400, 200, false))

        assertEquals((401..600).toList(), page.data)
        assertEquals(600, page.nextKey)
    }

    @Test
    fun theLastPageHasNoNextKey() = runBlocking {
        val page = source().page(LoadParams.Append(900, 200, false))

        assertEquals((901..1_000).toList(), page.data)
        assertNull(page.nextKey)
    }

    @Test
    fun aPageBeforeAKeyComesInTheListsOrder() = runBlocking {
        val page = source().page(LoadParams.Prepend(601, 200, false))

        assertEquals((401..600).toList(), page.data)
        assertEquals(401, page.prevKey)
    }

    @Test
    fun thePageBeforeTheFirstRowsIsTheStartOfTheList() = runBlocking {
        val page = source().page(LoadParams.Prepend(51, 200, false))

        assertEquals((1..50).toList(), page.data)
        assertNull(page.prevKey)
    }

    @Test
    fun reloadingFromARowKeepsItAndCanGoBack() = runBlocking {
        val page = source().page(LoadParams.Refresh(500, 400, false))

        assertEquals((500..899).toList(), page.data)
        assertEquals(500, page.prevKey)
        assertEquals(899, page.nextKey)
    }

    @Test
    fun anEmptyListHasNoPageAfterOrBefore() = runBlocking {
        val page = source(size = 0).page(LoadParams.Refresh(null, 400, false))

        assertEquals(emptyList<Int>(), page.data)
        assertNull(page.prevKey)
        assertNull(page.nextKey)
    }
}
