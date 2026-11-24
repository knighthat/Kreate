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

package me.knighthat.kreate3.download

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Where the songs are kept on the device, for lists that filter by it. [SongDownloads] on the
 * phone; [None] where the app keeps no songs (TV, which neither downloads nor caches).
 */
interface KeptSongs {

    /**
     * Where each song is kept for the active user, by its key ([SongDownloads.key]), a song kept
     * nowhere is missing.
     */
    val songs: StateFlow<Map<String, SongStorage>>

    /** Keeps no song. */
    object None : KeptSongs {

        override val songs: StateFlow<Map<String, SongStorage>> = MutableStateFlow(emptyMap())
    }
}
