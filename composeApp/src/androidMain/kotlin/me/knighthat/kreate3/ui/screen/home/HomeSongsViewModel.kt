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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.paging.PagingData
import androidx.paging.cachedIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.download.KeptSongs
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.jellyfin.JellyfinLibrary
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicLibrary
import me.knighthat.kreate3.provider.youtube.YouTubeLibrary
import me.knighthat.kreate3.ui.component.toMediaItem
import me.knighthat.kreate3.ui.component.toMediaItems
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.account.WHILE_SHOWN
import me.knighthat.kreate3.ui.screen.keptBy

/**
 * The songs in the active user's library, of the origins the filter shows, matching the search
 * bar's [search]. Pages are kept while
 * the screen lives.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeSongsViewModel(
    private val songRepository: UserSongRepository,
    private val openSubsonicLibrary: OpenSubsonicLibrary,
    private val jellyfinLibrary: JellyfinLibrary,
    private val youtubeLibrary: YouTubeLibrary,
    private val keptSongs: KeptSongs,
) : ViewModel() {

    private val _filters = MutableStateFlow(SongFilters())

    /**
     * What the tab is sorted by, the first before the second and so on, then by title; see
     * [Preferences.HOME_SONGS_SORT]. A fuzzy search lists its songs best match first instead.
     */
    val sort = Preferences.HOME_SONGS_SORT.state

    /** Whether the tab runs from the end of its order, see [Preferences.HOME_SONGS_REVERSED]. */
    val reversed = Preferences.HOME_SONGS_REVERSED.state

    private val order = combine(sort, reversed, ::Pair)

    val filter = OriginFilter(
        viewModelScope,
        Preferences.HOME_SONGS_ORIGINS,
        Preferences.HOME_SONGS_EXCLUDED_ORIGINS,
        stored = songRepository.origins(),
    )

    val filters: StateFlow<SongFilters> = _filters.asStateFlow()

    /**
     * What the search bar holds: the tab shows only the songs whose title, artists or album
     * contain it, or, while the bar's toggle is on fuzzy, match it roughly (then [storageSongs]
     * holds them, best first); every song while blank.
     */
    val search = SearchText()

    private val searcher = ItemSearch.forItems()

    private val _pulling = MutableStateFlow(false)

    /** Whether the user's pull to refresh is waiting for the libraries, see [pull]. */
    val pulling: StateFlow<Boolean> = _pulling.asStateFlow()

    /**
     * What the library is read by: the origins picked, the Disliked chip, the search. A fuzzy
     * search reads every song, see [storageSongs].
     */
    private val picks =
        combine(
            filter.choice,
            _filters.map { it.disliked }.distinctUntilChanged(),
            search.request.map { if (it.fuzzy) "" else it.query }.distinctUntilChanged(),
            ::Triple,
        )

    /** The library's songs a page at a time, shown unless [storageSongs] holds a list. */
    val songs: Flow<PagingData<MediaItem>> =
        combine(picks, order, ::Pair)
            .flatMapLatest { (pick, order) ->
                val (picked, disliked, query) = pick
                songRepository.all(
                    sortedBy = order.first,
                    reversed = order.second,
                    origins = picked.shown,
                    excluded = picked.excluded,
                    disliked = disliked,
                    query = query,
                )
            }
            .toMediaItems()
            .cachedIn(viewModelScope)

    /**
     * The songs shown while the Cached or Downloaded chip isn't neutral or the search is a fuzzy
     * one, all at once; `null` while neither is, and until they are read. Where a song is kept
     * isn't in the database, so it can't be paged by it. Picked from the pages instead, the list
     * would collapse when the library changes, as a download makes it: only a stretch of it is
     * loaded again, and few of those songs may be kept. A fuzzy search ranks the whole library,
     * which pages can't be.
     */
    val storageSongs: StateFlow<List<MediaItem>?> =
        combine(
            _filters.map { it.readsStorage },
            search.request.map { it.fuzzy }) { storage, fuzzy ->
            storage || fuzzy
        }
            .distinctUntilChanged()
            .flatMapLatest { reads -> if (reads) pickByStorage() else flowOf(null) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, WHILE_SHOWN, null)

    /**
     * Brings the songs liked on the server and on YouTube into the library, call it when the tab
     * shows. Each does nothing while it isn't set up.
     */
    fun refresh() {
        openSubsonicLibrary.refresh()
        jellyfinLibrary.refresh()
        youtubeLibrary.refresh()
    }

    /**
     * [refresh] asked by the user: each library syncs now, whatever was done lately, and [pulling]
     * lasts until both are done. Each does nothing while it isn't set up.
     */
    fun pull() {
        if (_pulling.value) return
        _pulling.value = true
        viewModelScope.launch {
            try {
                joinAll(
                    openSubsonicLibrary.refreshNow(),
                    jellyfinLibrary.refreshNow(),
                    youtubeLibrary.refreshNow(),
                )
            } finally {
                _pulling.value = false
            }
        }
    }

    /** Changes what the tab shows on top of its origins, at once. */
    fun filter(transform: (SongFilters) -> SongFilters) = _filters.update(transform)

    /** Every song of the list right now, in its order, for the quick actions. */
    suspend fun allSongs(): List<MediaItem> =
        // Every song of a large library takes long to turn into items, never on the main thread
        withContext(Dispatchers.Default) {
            val filters = _filters.value
            val storage = keptSongs.songs.value
            // A fuzzy search is what storageSongs holds
            if (search.currentRequest.fuzzy) storageSongs.value?.let { return@withContext it }
            songRepository
                .list(
                    sortedBy = sort.value,
                    reversed = reversed.value,
                    origins = filter.choice.value.shown,
                    excluded = filter.choice.value.excluded,
                    disliked = filters.disliked,
                    query = search.currentRequest.let { if (it.fuzzy) "" else it.query },
                )
                .mapNotNull { it.toMediaItem() }
                .filter { filters.keeps(it, storage) }
        }

    /** The songs of [picks] the filters keep, again as the library or what is kept changes. */
    private fun pickByStorage(): Flow<List<MediaItem>> {
        val library = combine(picks, order, ::Pair)
            .flatMapLatest { (pick, order) ->
                val (picked, disliked, query) = pick
                songRepository.observeList(
                    sortedBy = order.first,
                    reversed = order.second,
                    origins = picked.shown,
                    excluded = picked.excluded,
                    disliked = disliked,
                    query = query,
                )
            }
            // Turned into items once, not on every change of what is kept
            .map { songs -> songs.mapNotNull { it.toMediaItem() } }

        return combine(library, _filters, keptSongs.songs, search.request) { songs, filters,
                                                                             storage, request ->
            songs.keptBy(filters, storage, request, searcher)
        }
    }
}
