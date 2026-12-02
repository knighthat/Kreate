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
import me.knighthat.kreate3.database.model.PlaylistCover
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.source.youtube.HEADER_ARTWORK
import me.knighthat.kreate3.ui.component.GRID_COVERS
import me.knighthat.kreate3.ui.component.songThumbnailModels
import me.knighthat.kreate3.ui.component.thumbnailModel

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

/**
 * What Coil loads for the covers of a playlist's [PlaylistCover]s.
 *
 * @property sharp the sharp picture of each at [HEADER_ARTWORK] like [songCovers]
 * @property standIns for a [sharp] one, the small picture the library keeps for rows, which a
 * list may already have in memory to show until the sharp one loads
 */
class SharpCovers(val sharp: List<Any>, val standIns: Map<Any, Any>)

/** The [SharpCovers] of these covers. A file on the device, like a downloaded song's, is sharp. */
fun List<PlaylistCover>.sharpCovers(providers: Providers): SharpCovers {
    val sharp = mutableListOf<Any>()
    val standIns = mutableMapOf<Any, Any>()
    for (cover in this) {
        val small = thumbnailModel(
            cover.thumbnail,
            cover.songId.toLongOrNull()?.takeIf { cover.origin == Origin.LOCAL },
        ) ?: continue
        val model = if (cover.origin == Origin.LOCAL || cover.thumbnail.scheme == "file")
            small
        else
            providers[cover.origin]
                .songArtworkUris(cover.songId, null, HEADER_ARTWORK, cover.thumbnail)
                .firstOrNull() ?: small
        sharp += model
        if (model != small) standIns[model] = small
    }
    return SharpCovers(sharp, standIns)
}
