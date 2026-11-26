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

import androidx.media3.common.MediaItem
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.source.youtube.HEADER_ARTWORK
import me.knighthat.kreate3.ui.component.GRID_COVERS
import me.knighthat.kreate3.ui.component.songThumbnailModels

/**
 * Covers of the songs of a playlist for [PlaylistDetailScaffold]'s grid, each cover once, in the
 * playlist's order, stopping at the fourth so a long list isn't walked on the main thread. A
 * song's cover is the first of [songThumbnailModels] at [HEADER_ARTWORK], the sharp one the
 * player shows, not the small one of its row.
 */
fun List<MediaItem>.songCovers(providers: Providers): List<Any> =
    asSequence()
        .mapNotNull { songThumbnailModels(it, providers, HEADER_ARTWORK).firstOrNull() }
        .distinct()
        .take(GRID_COVERS)
        .toList()
