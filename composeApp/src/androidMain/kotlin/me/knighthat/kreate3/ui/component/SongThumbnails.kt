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

package me.knighthat.kreate3.ui.component

import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.eygraber.uri.Uri
import me.knighthat.kreate3.auto.coverSource
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.source.local.LocalCover
import me.knighthat.kreate3.source.local.isAlbumArt
import me.knighthat.kreate3.source.youtube.SONG_ARTWORK

/**
 * What Coil can load for the cover of the song [item], in the order to try. A song on this
 * device has its [LocalCover]. Any other song has what its ids and picture lead to at its source
 * first ([me.knighthat.kreate3.provider.Provider.songArtworkUris]), the item's `artworkUri` last: a
 * list may give none, like the songs of an album, or one that doesn't load anymore. A cover that
 * is a file on the device, like a downloaded song's, comes first instead.
 */
fun songThumbnailModels(
    item: MediaItem,
    providers: Providers,
    size: Int = SONG_ARTWORK,
): List<Any> {
    val metadata = item.mediaMetadata
    // Queued songs carry the provider's address of their cover, the app reads the original
    val cover = metadata.artworkUri?.coverSource()
    item.localSongId?.let { return listOfNotNull(thumbnailModel(cover, it)) }
    val origin = item.origin ?: return listOfNotNull(cover)

    val albumId = metadata.extras?.getString(EXTRA_ALBUM_ID)
    val fromIds = providers[origin].songArtworkUris(item.mediaId, albumId, size, cover)
    // A cover kept on the device, like a downloaded song's, loads offline without waiting for
    // the source's to fail
    if (cover?.scheme == "file") return (listOf(cover) + fromIds).distinct()
    return (fromIds + listOfNotNull(cover)).distinct()
}

/**
 * Id in the media index when this is a song on this device, `null` otherwise.
 */
val MediaItem.localSongId: Long?
    get() = mediaId.toLongOrNull().takeIf {
        isLocal && mediaMetadata.mediaType == MediaMetadata.MEDIA_TYPE_MUSIC
    }

/**
 * What Coil loads for the picture of an item, `null` when it has none. See [Thumbnail] for the
 * parameters. A queued song's cover read through [me.knighthat.kreate3.auto.ArtworkProvider] is
 * loaded from where it really is, see [coverSource].
 */
fun thumbnailModel(uri: Uri?, localSongId: Long?): Any? {
    val cover = uri?.coverSource()
    return if (localSongId != null && (cover == null || cover.isAlbumArt()))
        LocalCover(localSongId, cover)
    else
        cover
}

/** Key a picture of [model] has in Coil's memory cache, `null` when it can't be told. */
fun memoryCacheKey(model: Any): String? = when (model) {
    is LocalCover -> model.cacheKey
    is Uri -> model.toString()
    else -> null
}

/** How many covers make a grid, fewer show the first one alone. */
const val GRID_COVERS = 4
