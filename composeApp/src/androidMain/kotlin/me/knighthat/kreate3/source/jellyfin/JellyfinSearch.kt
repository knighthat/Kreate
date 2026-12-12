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

package me.knighthat.kreate3.source.jellyfin

import androidx.media3.common.MediaItem
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.PagingState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.provider.jellyfin.JellyfinException
import me.knighthat.kreate3.provider.jellyfin.JellyfinList
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.ui.component.toLiveMediaItem
import me.knighthat.kreate3.ui.navigation.Tab

/** Results asked of the server per request. */
private const val PAGE_SIZE = 50

/** Matches of each kind suggested while the user types. */
private const val SUGGESTIONS_PER_KIND = 3

/**
 * The results of searching the server for [query], the items of [tab] only, fetched page after
 * page as the list scrolls. They are shown live and never stored.
 */
fun searchJellyfin(
    provider: JellyfinProvider,
    query: String,
    tab: Tab,
): Flow<PagingData<MediaItem>> =
    Pager(
        PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            enablePlaceholders = false,
        )
    ) {
        JellyfinSearchPagingSource(provider, query, tab)
    }.flow

/**
 * A few matches of each kind for [query], songs first, to suggest while the user types.
 *
 * @return nothing while the server is off or signed out
 * @throws JellyfinException
 */
suspend fun JellyfinProvider.suggestions(query: String): List<Pair<Tab, MediaItem>> =
    listOf(Tab.SONGS, Tab.ALBUMS, Tab.ARTISTS).flatMap { tab ->
        page(query, tab, 0, SUGGESTIONS_PER_KIND).items.map { tab to it }
    }

private suspend fun JellyfinProvider.page(
    query: String,
    tab: Tab,
    offset: Int,
    limit: Int,
): JellyfinList<MediaItem> =
    when (tab) {
        Tab.SONGS -> findSongs(search = query, offset = offset, limit = limit)
            .map { it.toLiveMediaItem() }

        Tab.ALBUMS -> findAlbums(search = query, offset = offset, limit = limit)
            .map { it.toLiveMediaItem() }

        Tab.ARTISTS -> findArtists(query, offset, limit).map { it.toLiveMediaItem() }
        Tab.PLAYLISTS -> findPlaylists(query, offset, limit).map { it.toLiveMediaItem() }
    }

private fun <T> JellyfinList<T>.map(change: (T) -> MediaItem): JellyfinList<MediaItem> =
    JellyfinList(items.map(change), listed, total)

/** Pages of the search keyed by how many items came before, nothing while the server is off. */
private class JellyfinSearchPagingSource(
    private val provider: JellyfinProvider,
    private val query: String,
    private val tab: Tab,
) : PagingSource<Int, MediaItem>() {

    // A search can't start in the middle, it starts over
    override fun getRefreshKey(state: PagingState<Int, MediaItem>): Int? = null

    // Paging loads where the pages are collected, the main thread: the items are made off it
    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, MediaItem> =
        withContext(Dispatchers.Default) {
            val offset = params.key ?: 0
            try {
                val found = provider.page(query, tab, offset, params.loadSize)
                val next = offset + found.listed
                LoadResult.Page(
                    found.items,
                    prevKey = null,
                    nextKey = next.takeIf { found.listed > 0 && it < found.total },
                )
            } catch (e: JellyfinException) {
                LoadResult.Error(e)
            }
        }
}
