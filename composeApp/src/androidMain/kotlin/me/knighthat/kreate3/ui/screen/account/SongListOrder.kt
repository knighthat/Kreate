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
package me.knighthat.kreate3.ui.screen.account

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import me.knighthat.kreate3.model.PlaylistSongSort

/**
 * What a page of songs (Liked, Disliked) is sorted by and which way, never stored: it starts on
 * [PlaylistSongSort.LIKED_AT], most recent first, every time the page is opened.
 */
class SongListOrder {

    private val _sort = MutableStateFlow(listOf(PlaylistSongSort.LIKED_AT))
    private val _reversed = MutableStateFlow(true)

    /** The fields in use, the first before the second and so on; an empty list sorts by title. */
    val sort: StateFlow<List<PlaylistSongSort>> = _sort.asStateFlow()

    /** Whether the order runs from its end, the most recent first by default. */
    val reversed: StateFlow<Boolean> = _reversed.asStateFlow()

    /** [sort] and [reversed] together, one change of either is one value. */
    val both: Flow<Pair<List<PlaylistSongSort>, Boolean>> = combine(_sort, _reversed, ::Pair)

    fun pick(sort: List<PlaylistSongSort>) {
        _sort.value = sort
    }

    fun toggle() = _reversed.update { !it }
}
