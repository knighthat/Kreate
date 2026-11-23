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

package me.knighthat.kreate3.source

import androidx.media3.common.MediaItem
import me.knighthat.kreate3.ui.navigation.Tab

/** The songs of an album, artist or playlist item, for a tap that plays all of them. */
interface CollectionSongs {

    /**
     * The playable songs of [item] of [tab], unshuffled; empty when it has none or they couldn't
     * be loaded.
     */
    suspend fun songsOf(tab: Tab, item: MediaItem): List<MediaItem>
}
