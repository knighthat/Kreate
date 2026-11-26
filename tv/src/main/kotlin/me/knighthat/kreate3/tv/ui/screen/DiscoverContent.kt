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

package me.knighthat.kreate3.tv.ui.screen

import me.knighthat.kreate3.provider.youtube.YouTubeBrowse
import me.knighthat.kreate3.ui.navigation.Route

/**
 * One thing the discover page shows: an album, an artist, a playlist or a song.
 *
 * @property cover address of the picture drawn on its card, `null` when there is none
 * @property backdrop address of the same picture at the size that fills the screen behind the page
 * while this has the cursor, `null` to use [cover]
 * @property route the page it opens, `null` for none
 */
data class DiscoverItem(
    val id: String,
    val title: String,
    val cover: String? = null,
    val backdrop: String? = null,
    val route: Route? = null,
)

/**
 * A titled row of [DiscoverItem]s.
 *
 * @property more the page with every item of the row, `null` when the row already holds them all
 */
data class DiscoverShelf(
    val title: String,
    val items: List<DiscoverItem>,
    val more: YouTubeBrowse? = null,
)

/**
 * What the discover page lists: [shelves] of items (from the YouTube home feed).
 *
 * @property background wide picture shown behind the page while no item has the cursor, `null`
 * for none
 */
data class DiscoverContent(
    val shelves: List<DiscoverShelf> = emptyList(),
    val background: String? = null,
)

/** What the discover page is doing: asking for [DiscoverContent], showing it or having failed. */
sealed interface DiscoverState {

    data object Loading : DiscoverState

    data object Failed : DiscoverState

    data class Ready(val content: DiscoverContent) : DiscoverState
}
