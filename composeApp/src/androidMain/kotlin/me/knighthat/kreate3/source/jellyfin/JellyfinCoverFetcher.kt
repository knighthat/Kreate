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

package me.knighthat.kreate3.source.jellyfin

import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.request.Options
import com.eygraber.uri.toKmpUri
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import java.io.IOException
import me.knighthat.kreate3.source.coverSize
import me.knighthat.kreate3.source.readCover
import me.knighthat.kreate3.source.saveCover

/**
 * Loads the pictures of a Jellyfin server through [JellyfinProvider.image], which goes through the
 * server's proxy and trusts what the user chose to trust. Register it before the network fetcher.
 */
class JellyfinCoverFetcher(
    private val uri: com.eygraber.uri.Uri,
    private val options: Options,
    private val provider: JellyfinProvider,
    private val diskCache: DiskCache?,
) : Fetcher {

    override suspend fun fetch(): FetchResult {
        val size = coverSize(options.size)
        val key = "$uri#$size"
        diskCache.readCover(key, options)?.let { return it }

        // Throws, never `null`: the network fetcher would ask the server even while it is off
        val bytes = provider.image(uri, size) ?: throw IOException("Jellyfin server is off")
        return diskCache.saveCover(key, bytes, options, DataSource.NETWORK)
    }

    class Factory(private val provider: JellyfinProvider) : Fetcher.Factory<Uri> {

        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            val uri = data.toString().toKmpUri()
            return if (provider.isImageUri(uri))
                JellyfinCoverFetcher(uri, options, provider, imageLoader.diskCache)
            else
                null
        }
    }
}
