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
import me.knighthat.kreate3.database.repository.UserArtistRepository
import me.knighthat.kreate3.model.ArtistListSort
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.artistsSynced
import me.knighthat.kreate3.source.liveArtists
import me.knighthat.kreate3.ui.component.isFollowed
import me.knighthat.kreate3.ui.component.toMediaItem
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.account.WHILE_SHOWN

/**
 * The artists in the active user's library, then the ones followed on the external sources. Pages are kept while the screen lives.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeArtistsViewModel(
    private val artistRepository: UserArtistRepository,
    openSubsonic: OpenSubsonicProvider,
    youTube: YouTubeProvider,
    jellyfin: JellyfinProvider,
) : ViewModel() {

    private val remote = LiveItems(viewModelScope, ::artistsSynced) {
        liveArtists(openSubsonic, youTube, jellyfin)
    }

    val filter = OriginFilter(
        viewModelScope,
        Preferences.HOME_ARTISTS_ORIGINS,
        Preferences.HOME_ARTISTS_EXCLUDED_ORIGINS,
        stored = artistRepository.origins(),
        liveItems = remote.items,
    )

    private val _followed = MutableStateFlow(Requirement.NEUTRAL)

    /**
     * Whether the tab's artists show by the user following them, neutral at first. It lives with
     * the view model, as long as the tab is in the back stack.
     */
    val followed: StateFlow<Requirement> = _followed.asStateFlow()

    /**
     * What the search bar holds: the tab shows only the artists whose name contain it, every
     * one while blank.
     */
    val search = SearchText()

    private val searcher = ItemSearch.forItems()

    /**
     * What the tab is sorted by, the first before the second and so on, then by name; see
     * [Preferences.HOME_ARTISTS_SORT]. A fuzzy search lists its artists best match first instead.
     */
    val sort = Preferences.HOME_ARTISTS_SORT.state

    /** Whether the tab runs from the end of its order, see [Preferences.HOME_ARTISTS_REVERSED]. */
    val reversed = Preferences.HOME_ARTISTS_REVERSED.state

    val artists = combine(
        combine(
            filter.choice,
            _followed,
            search.request.map { if (it.fuzzy) "" else it.query }.distinctUntilChanged(),
            ::Triple
        ),
        sort,
        reversed,
        ::Triple,
    )
        .flatMapLatest { (pick, sorted, reversed) ->
            val [picked, only, query] = pick
            artistRepository.all(
                sortedBy = sorted,
                reversed = reversed,
                origins = picked.shown,
                followed = only,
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
     * What the tab shows: the stored artists and the live ones of the sources as one list in the
     * order of [sort] and [reversed] (see [mergeLive]), narrowed by the search; a fuzzy search
     * lists them best match first instead. The phone's tab shows it, [artists] and [live] are what
     * the TV's page reads.
     */
    val shown: StateFlow<SortedItems> = combine(
        combine(filter.choice, _followed, ::Pair),
        sort,
        reversed,
        ::Triple,
    )
        .flatMapLatest { (pick, sorted, reversed) ->
            val [picked, only] = pick
            // A sort that reads the play history takes a while: the tab says so
            _loading.value = sorted.any { it.readsHistory }
            combine(
                artistRepository.observeList(
                    sortedBy = sorted,
                    reversed = reversed,
                    origins = picked.shown,
                    followed = only,
                    excluded = picked.excluded,
                ),
                filter.live,
            ) { stored, live ->
                val items = mergeLive(
                    stored = stored.map { it.toMediaItem() },
                    live = live.filter { only.keeps(it.isFollowed) },
                    sortedBy = sorted,
                    reversed = reversed,
                    keys = ArtistListSort::liveKey,
                    name = ArtistListSort.NAME,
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

    /** The artists of the server and of YouTube, fetched live and never stored. */
    val live: StateFlow<List<MediaItem>> =
        combine(filter.live, _followed, search.request) { list, only, request ->
            searcher.narrow(list.filter { only.keeps(it.isFollowed) }, request)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, filter.live.value)

    /** Whether the user's pull to refresh is waiting for the items of the external sources. */
    val pulling: StateFlow<Boolean> = remote.pulling

    /**
     * Fetches the artists of the server and of YouTube again, call it when the tab shows. Each
     * adds nothing while it isn't set up.
     */
    fun refresh() = remote.refresh()

    /** Fetches them again because the user pulled the list down. */
    fun pull() = remote.pull()

    /** Moves [followed]'s chip to its next state, see [Requirement.next]. */
    fun toggleFollowed() = _followed.update { it.next() }

    /** One artist of the list at random, `null` when the list is empty. */
    suspend fun random(): MediaItem? {
        val picked = filter.choice.value
        val only = _followed.value
        val request = search.currentRequest
        // A fuzzy search is what shown holds
        if (request.fuzzy)
            return shown.value.items.randomOrNull()
        val query = request.query
        return pickRandom(
            artistRepository.count(picked.shown, only, picked.excluded, query),
            live.value
        ) {
            artistRepository.random(picked.shown, only, picked.excluded, query)?.toMediaItem()
        }
    }
}
