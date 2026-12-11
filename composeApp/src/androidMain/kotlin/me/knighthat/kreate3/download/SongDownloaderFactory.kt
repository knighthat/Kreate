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

package me.knighthat.kreate3.download

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.exoplayer.hls.offline.HlsDownloader
import androidx.media3.exoplayer.offline.DefaultDownloaderFactory
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.Downloader
import androidx.media3.exoplayer.offline.DownloaderFactory
import me.knighthat.kreate3.playback.HlsAddress
import me.knighthat.kreate3.playback.QueuedSong
import me.knighthat.kreate3.playback.SongCaches
import java.util.concurrent.Executor

/**
 * Makes the downloaders of [SongDownloads]: a song is one file in [SongCaches.downloads], like
 * Media3's own downloader does, except a song a server converts and sends in segments
 * ([HlsAddress.converts]): its request is the address of its playlist, and every segment is kept
 * under its own address, see [ConvertedDownloader].
 *
 * @param upstream what the downloaders read what [SongCaches.downloads] doesn't have from
 */
class SongDownloaderFactory(
    private val caches: SongCaches,
    upstream: DataSource.Factory,
    private val executor: Executor,
) : DownloaderFactory {

    private val data = CacheDataSource.Factory()
        .setCache(caches.downloads)
        .setUpstreamDataSourceFactory(upstream)
    private val files = DefaultDownloaderFactory(data, executor)

    override fun createDownloader(request: DownloadRequest): Downloader {
        val address = HlsAddress.of(request.uri)?.takeIf { it.isPlaylist }
            ?: return files.createDownloader(request)
        val playlist = MediaItem.Builder()
            .setUri(request.uri)
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .build()
        val segments = HlsDownloader.Factory(data).setExecutor(executor).create(playlist)
        return ConvertedDownloader(segments, address, caches)
    }
}

/**
 * Downloads the segments of a converted song with [segments], and marks the song whole once they
 * all are: [SongCaches.downloaded] and the rest of the app know a song by its [QueuedSong.cacheKey]
 * in [SongCaches.downloads], where the song of such a download keeps a small note, written last.
 * The playback of a downloaded song goes by its playlist and segments, see [HlsAddress].
 */
private class ConvertedDownloader(
    private val segments: Downloader,
    private val address: HlsAddress,
    private val caches: SongCaches,
) : Downloader {

    private val key = address.song.copy(quality = address.quality).cacheKey

    override fun download(progressListener: Downloader.ProgressListener?) {
        segments.download(progressListener)
        val source = CacheDataSource.Factory()
            .setCache(caches.downloads)
            .setUpstreamDataSourceFactory { ByteArrayDataSource(NOTE) }
            .createDataSource()
        val note = DataSpec.Builder()
            .setUri(address.song.uri.toString())
            .setKey(key)
            .build()
        CacheWriter(source, note, null, null).cache()
    }

    override fun cancel() = segments.cancel()

    override fun remove() {
        try {
            segments.remove()
        } finally {
            // Without its playlist the downloader can't tell the segments it made
            caches.dropDownload(address.song, address.quality)
        }
    }

    private companion object {
        val NOTE = "converted".toByteArray()
    }
}
