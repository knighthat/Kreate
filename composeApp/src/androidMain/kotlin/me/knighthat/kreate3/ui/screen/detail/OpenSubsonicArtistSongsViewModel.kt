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
package me.knighthat.kreate3.ui.screen.detail

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.source.withoutDisliked
import me.knighthat.kreate3.ui.component.toLiveMediaItem
import me.knighthat.kreate3.ui.navigation.LocalArtist
import me.knighthat.kreate3.ui.navigation.OpenSubsonicArtistSongs
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText

/**
 * Fetches every song of the artist whose id is in the saved state from the server, album after
 * album. Nothing is stored.
 */
class OpenSubsonicArtistSongsViewModel(
    context: Context,
    savedStateHandle: SavedStateHandle,
    private val provider: OpenSubsonicProvider,
    library: UserSongRepository,
) : LiveDetailViewModel<List<MediaItem>>(context, library.dislikedIds()) {

    private val artistId: String = checkNotNull(savedStateHandle[LocalArtist.ID]) {
        "LocalArtist.ID is missing from the saved state"
    }

    /** The artist's name as their screen had it, `null` when they have none. */
    val name: String? = savedStateHandle[OpenSubsonicArtistSongs.NAME]

    private val _searching = MutableStateFlow(false)

    /**
     * Whether the page shows its search bar, off at first and never stored, see
     * [toggleSearching].
     */
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    /**
     * What the search bar holds: [shown] has only the songs whose title, artists or album contain
     * it, or, while the bar's toggle is on fuzzy, match it roughly, best first. It stays when the
     * bar hides.
     */
    val search = SearchText()

    private val searcher = ItemSearch.forItems()

    /** [state] with only the songs the search finds, the songs the page lists and plays. */
    val shown: StateFlow<LiveState<List<MediaItem>>> =
        combine(state, search.request) { state, request ->
            if (state is LiveState.Ready && !request.isEmpty)
                LiveState.Ready(searcher.narrow(state.value, request))
            else
                state
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, LiveState.Loading)

    override suspend fun notFound(): String = serverOff()

    /** Shows or hides the search bar, see [searching]; the search stays, hidden or not. */
    fun toggleSearching() {
        _searching.value = !_searching.value
    }

    init {
        load()
    }

    override suspend fun fetch(): List<MediaItem>? =
        provider.artistWithSongs(artistId)
            ?.songs
            ?.map { it.toLiveMediaItem() }
            ?.distinctBy { it.mediaId }

    override fun List<MediaItem>.withoutSongs(disliked: Set<String>) = withoutDisliked(disliked)
}
