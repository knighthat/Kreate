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

import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.map
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val PAGE_SIZE = 50

/**
 * - A page is small, so the first rows show quickly and a row costs little to load.
 * - Pages far behind the reader are dropped ([PagingConfig.maxSize]), memory stays flat
 *   however long the list is.
 * - No placeholders, a list of any length is not counted row by row.
 */
private fun config(pageSize: Int) = PagingConfig(
    pageSize = pageSize,
    prefetchDistance = pageSize,
    initialLoadSize = pageSize * 2,
    enablePlaceholders = false,
    maxSize = pageSize * 10,
)

/** Pages of lists whose rows cost more to load one by one than in bulk, like grouped plays. */
internal const val LARGE_PAGE_SIZE = PAGE_SIZE * 4

/**
 * Loads [source] page by page and turns every row with [transform]. A new source is made
 * each time [tables] change, so the list always follows the database.
 *
 * Room's sources do that themselves, but miss a change made while their first page loads: they
 * act on changes only once it is done, and that page may be read from before the change. Like
 * the songs a scan adds as the app opens, the list kept showing the library without them. So
 * the sources are also dropped here on every change.
 *
 * @param tables the tables or views [source] reads
 * @param pageSize rows of a page, [LARGE_PAGE_SIZE] for larger ones than usual
 */
internal fun <E : Any, M : Any> RoomDatabase.pagedFlow(
    transform: (E) -> M,
    vararg tables: String,
    pageSize: Int = PAGE_SIZE,
    source: () -> PagingSource<Int, E>,
): Flow<PagingData<M>> = invalidatingPagedFlow(transform, tables, pageSize, source)

/**
 * Where a page of a keyset list starts, and how it goes on from there.
 *
 * @property key the row to start from, `null` for the very start of the list
 * @property inclusive whether the row of [key] is part of the page, for reloading around a row
 * @property backwards whether the page is the rows before [key] rather than after it
 * @property limit rows of the page at most
 */
internal class KeysetPage<K : Any>(
    val key: K?,
    val inclusive: Boolean,
    val backwards: Boolean,
    val limit: Int,
)

/**
 * Like [pagedFlow], for a list ordered by a key that every row has (a time and an id): a page
 * is "the rows after this one" rather than "from the n-th row on", so the database neither
 * counts the list nor walks past the rows before a page, whatever its place in the list.
 *
 * @param keyOf the key of a row, it must follow the order of the list
 * @param tables the tables or views [load] reads, see [pagedFlow]
 * @param pageSize rows of a page, [LARGE_PAGE_SIZE] for larger ones than usual
 * @param load the rows of a [KeysetPage] in the order they are read from the database, the
 *   ones before a key too: the list's own order is made here
 */
internal fun <K : Any, E : Any, M : Any> RoomDatabase.keysetPagedFlow(
    transform: (E) -> M,
    keyOf: (E) -> K,
    vararg tables: String,
    pageSize: Int = PAGE_SIZE,
    load: suspend (KeysetPage<K>) -> List<E>,
): Flow<PagingData<M>> =
    invalidatingPagedFlow(transform, tables, pageSize) { KeysetPagingSource(keyOf, load) }

/** The [PagingSource] of [keysetPagedFlow]. */
internal class KeysetPagingSource<K : Any, E : Any>(
    private val keyOf: (E) -> K,
    private val load: suspend (KeysetPage<K>) -> List<E>,
) : PagingSource<K, E>() {

    // A reload starts from the row at the top of the screen, so the list stays where it is
    override fun getRefreshKey(state: PagingState<K, E>): K? =
        state.anchorPosition
            ?.let(state::closestItemToPosition)
            ?.let(keyOf)

    override suspend fun load(params: LoadParams<K>): LoadResult<K, E> {
        val backwards = params is LoadParams.Prepend
        val read = load(
            KeysetPage(
                key = params.key,
                inclusive = params is LoadParams.Refresh,
                backwards = backwards,
                limit = params.loadSize,
            )
        )
        val rows = if (backwards) read.asReversed() else read
        val more = rows.size >= params.loadSize
        val first = rows.firstOrNull()?.let(keyOf)
        val last = rows.lastOrNull()?.let(keyOf)

        return LoadResult.Page(
            data = rows,
            // Nothing is before the very start of the list, but a reload from a row may have it
            prevKey = when {
                backwards -> first.takeIf { more }
                params.key == null -> null
                else -> first
            },
            nextKey = if (backwards) last else last.takeIf { more },
        )
    }
}

/** The pager of [pagedFlow] and [keysetPagedFlow], its sources dropped when [tables] change. */
private fun <K : Any, E : Any, M : Any> RoomDatabase.invalidatingPagedFlow(
    transform: (E) -> M,
    tables: Array<out String>,
    pageSize: Int,
    source: () -> PagingSource<K, E>,
): Flow<PagingData<M>> {
    val sources = InvalidatingPagingSourceFactory(source)
    val pages = Pager(config(pageSize), pagingSourceFactory = sources).flow
        .map { page -> page.map { transform(it) } }

    return channelFlow {
        launch {
            invalidationTracker.createFlow(*tables, emitInitialState = false)
                .collect { sources.invalidate() }
        }
        pages.collect { send(it) }
    }
}
