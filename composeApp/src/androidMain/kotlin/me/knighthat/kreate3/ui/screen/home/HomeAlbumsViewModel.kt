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
import androidx.paging.cachedIn
import androidx.paging.map
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.repository.UserAlbumRepository
import me.knighthat.kreate3.model.AlbumListSort
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.CollectionSongs
import me.knighthat.kreate3.source.albumsSynced
import me.knighthat.kreate3.source.liveAlbums
import me.knighthat.kreate3.ui.component.isBookmarked
import me.knighthat.kreate3.ui.component.toMediaItem
import me.knighthat.kreate3.ui.navigation.Tab
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.account.WHILE_SHOWN

/**
 * The albums in the active user's library, then the ones saved on the external sources. Pages are kept while the screen lives.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeAlbumsViewModel(
    private val albumRepository: UserAlbumRepository,
    private val library: CollectionSongs,
    openSubsonic: OpenSubsonicProvider,
    youTube: YouTubeProvider,
    jellyfin: JellyfinProvider,
) : ViewModel() {

    private val remote = LiveItems(viewModelScope, ::albumsSynced) {
        liveAlbums(openSubsonic, youTube, jellyfin)
    }

    val filter = OriginFilter(
        viewModelScope,
        Preferences.HOME_ALBUMS_ORIGINS,
        Preferences.HOME_ALBUMS_EXCLUDED_ORIGINS,
        stored = albumRepository.origins(),
        liveItems = remote.items,
    )

    private val _bookmarked = MutableStateFlow(Requirement.NEUTRAL)

    /**
     * Whether the tab's albums show by the user's bookmark, neutral at first. It lives with the
     * view model, as long as the tab is in the back stack.
     */
    val bookmarked: StateFlow<Requirement> = _bookmarked.asStateFlow()

    /**
     * What the search bar holds: the tab shows only the albums whose title or artists contain it, every
     * one while blank.
     */
    val search = SearchText()

    private val searcher = ItemSearch.forItems()

    /**
     * What the tab is sorted by, the first before the second and so on, then by title; see
     * [Preferences.HOME_ALBUMS_SORT]. A fuzzy search lists its albums best match first instead.
     */
    val sort = Preferences.HOME_ALBUMS_SORT.state

    /** Whether the tab runs from the end of its order, see [Preferences.HOME_ALBUMS_REVERSED]. */
    val reversed = Preferences.HOME_ALBUMS_REVERSED.state

    val albums = combine(
        combine(
            filter.choice,
            _bookmarked,
            search.request.map { if (it.fuzzy) "" else it.query }.distinctUntilChanged(),
            ::Triple
        ),
        sort,
        reversed,
        ::Triple,
    )
        .flatMapLatest { (pick, sorted, reversed) ->
            val (picked, only, query) = pick
            albumRepository.all(
                sortedBy = sorted,
                reversed = reversed,
                origins = picked.shown,
                bookmarked = only,
                excluded = picked.excluded,
                query = query,
            )
        }
        .map { page -> page.map { it.toMediaItem() } }
        .cachedIn(viewModelScope)

    private val _loading = MutableStateFlow(false)

    /** Whether the list is being made again for a sort that reads the play history. */
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    /**
     * What the tab shows: the stored albums and the live ones of the sources as one list in the
     * order of [sort] and [reversed] (see [mergeLive]), narrowed by the search; a fuzzy search
     * lists them best match first instead. The phone's tab shows it, [albums] and [live] are what
     * the TV's page reads.
     */
    val shown: StateFlow<SortedItems> = combine(
        combine(filter.choice, _bookmarked, ::Pair),
        sort,
        reversed,
        ::Triple,
    )
        .flatMapLatest { (pick, sorted, reversed) ->
            val (picked, only) = pick
            // A sort that reads the play history takes a while: the tab says so
            _loading.value = sorted.any { it.readsHistory }
            combine(
                albumRepository.observeList(
                    sortedBy = sorted,
                    reversed = reversed,
                    origins = picked.shown,
                    bookmarked = only,
                    excluded = picked.excluded,
                ),
                filter.live,
            ) { stored, live ->
                val items = mergeLive(
                    stored = stored.map { it.toMediaItem() },
                    live = live.filter { only.keeps(it.isBookmarked) },
                    sortedBy = sorted,
                    reversed = reversed,
                    keys = AlbumListSort::liveKey,
                    name = AlbumListSort.NAME,
                )
                SortedItems(items, "$sorted/$reversed")
            }.onEach { _loading.value = false }
        }
        .onStart { remote.awaitFirstFetch() }
        .combine(search.request) { list, request ->
            list.copy(items = searcher.narrow(list.items, request))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            WHILE_SHOWN,
            SortedItems(emptyList(), "${sort.value}/${reversed.value}"),
        )

    /** The albums of the server and of YouTube, fetched live and never stored. */
    val live: StateFlow<List<MediaItem>> =
        combine(filter.live, _bookmarked, search.request) { list, only, request ->
            searcher.narrow(list.filter { only.keeps(it.isBookmarked) }, request)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, filter.live.value)

    /** Whether the user's pull to refresh is waiting for the items of the external sources. */
    val pulling: StateFlow<Boolean> = remote.pulling

    /**
     * Fetches the albums of the server and of YouTube again, call it when the tab shows. Each
     * adds nothing while it isn't set up.
     */
    fun refresh() = remote.refresh()

    /** Fetches them again because the user pulled the list down. */
    fun pull() = remote.pull()

    /** Moves [bookmarked]'s chip to its next state, see [Requirement.next]. */
    fun toggleBookmarked() = _bookmarked.update { it.next() }

    /** One album of the list at random, `null` when the list is empty. */
    suspend fun random(): MediaItem? {
        val picked = filter.choice.value
        val only = _bookmarked.value
        val request = search.currentRequest
        // A fuzzy search is what shown holds
        if (request.fuzzy)
            return shown.value.items.randomOrNull()
        val query = request.query
        return pickRandom(
            albumRepository.count(picked.shown, only, picked.excluded, query),
            live.value
        ) {
            albumRepository.random(picked.shown, only, picked.excluded, query)?.toMediaItem()
        }
    }

    /**
     * The songs of one album of the list at random, as tapping it plays them; empty when the list
     * is, or the album's source can't give them.
     */
    suspend fun randomSongs(): List<MediaItem> {
        val album = random() ?: return emptyList()
        return try {
            library.songsOf(Tab.ALBUMS, album)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't get the songs of ${album.mediaId}" }
            emptyList()
        }
    }

    private companion object {
        const val TAG = "HomeAlbums"
    }
}
