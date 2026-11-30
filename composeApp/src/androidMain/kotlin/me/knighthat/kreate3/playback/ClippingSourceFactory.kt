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

@file:OptIn(UnstableApi::class)

package me.knighthat.kreate3.playback

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.ClippingMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.WrappingMediaSource

/**
 * [songs], playing only the part an item's clipping asks for ([withClip]). Only
 * `DefaultMediaSourceFactory` does that on its own, a `ProgressiveMediaSource` plays the whole
 * song whatever the item says.
 */
internal class ClippingSourceFactory(
    private val songs: MediaSource.Factory,
) : MediaSource.Factory by songs {

    override fun createMediaSource(mediaItem: MediaItem): MediaSource {
        val source = songs.createMediaSource(mediaItem)
        if (mediaItem.clippingConfiguration == MediaItem.ClippingConfiguration.UNSET)
            return WholeSongSource(source)

        return ClippingMediaSource.Builder(source)
            .setClippingConfiguration(mediaItem.clippingConfiguration)
            .build()
    }
}

/**
 * A song played in full. It doesn't take an item with a part to play in its place: the player
 * would keep this source, and go on playing all of it.
 */
private class WholeSongSource(source: MediaSource) : WrappingMediaSource(source) {

    override fun canUpdateMediaItem(mediaItem: MediaItem): Boolean =
        mediaItem.clippingConfiguration == MediaItem.ClippingConfiguration.UNSET
                && super.canUpdateMediaItem(mediaItem)
}
