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

import androidx.media3.common.MediaItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import me.knighthat.kreate3.database.model.UserSongView
import me.knighthat.kreate3.ui.component.matches

/**
 * What a fuzzy search reads of a song, album, artist or playlist: its title, artists and album
 * (empty where the item has none), see [FuzzyIndex].
 */
val ITEM_FUZZY_FIELDS: List<(MediaItem) -> String> = listOf(
    { it.mediaMetadata.title?.toString().orEmpty() },
    { it.mediaMetadata.artist?.toString().orEmpty() },
    { it.mediaMetadata.albumTitle?.toString().orEmpty() },
)

/** What a fuzzy search reads of a song of the library: its name, artists and album. */
val SONG_VIEW_FUZZY_FIELDS: List<(UserSongView) -> String> = listOf(
    { it.name.orEmpty() },
    { it.artists.joinToString(", ") },
    { it.albumName.orEmpty() },
)

/**
 * Narrows lists by a [SearchRequest], exactly or fuzzily, for a screen's view model. The fuzzy
 * index of the list last searched is kept, so typing more characters only scores: it is made
 * again when the list is another one, and not at all while the search is exact.
 *
 * @param fields what a fuzzy search reads of an item
 * @param exact whether an exact search keeps an item, for the text it is given
 */
class ItemSearch<T>(
    private val fields: List<(T) -> String>,
    private val exact: (T, String) -> Boolean,
) {

    private var indexed: Pair<List<T>, FuzzyIndex<T>>? = null

    /**
     * The items of [items] that [request] keeps: in the list's order for an exact search, best
     * match first for a fuzzy one, all of them for an empty request.
     */
    fun narrow(items: List<T>, request: SearchRequest): List<T> = when {
        request.isEmpty -> items
        request.fuzzy -> indexOf(items).search(request.query, request.cutoff.toDouble())
        else -> items.filter { exact(it, request.query) }
    }

    @Synchronized
    private fun indexOf(items: List<T>): FuzzyIndex<T> =
        indexed?.takeIf { it.first === items }?.second
            ?: FuzzyIndex(items, fields).also { indexed = items to it }

    companion object {

        /** For lists of [MediaItem]s: what [matches] reads, and [ITEM_FUZZY_FIELDS]. */
        fun forItems() = ItemSearch(ITEM_FUZZY_FIELDS, MediaItem::matches)
    }
}

/**
 * What a fuzzy search of the tab finds in the list [all] reads: the list is only read, and so
 * only held, while the request is a fuzzy one, `null` otherwise, so the tab pages its list.
 *
 * @param all the whole list, which follows the database
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> Flow<SearchRequest>.fuzzyFound(
    search: ItemSearch<T>,
    all: () -> Flow<List<T>>
): Flow<List<T>?> {
    val requests = this
    return map { it.fuzzy }.distinctUntilChanged().flatMapLatest { fuzzy ->
        if (fuzzy)
            combine(all(), requests) { items, request -> search.narrow(items, request) }
        else
            flowOf(null)
    }
}
