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
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.exoplayer.offline.DownloadRequest
import com.eygraber.uri.toAndroidUri
import com.sun.net.httpserver.HttpServer
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.playback.DataSourceResolver
import me.knighthat.kreate3.playback.HlsAddress
import me.knighthat.kreate3.playback.QueuedSong
import me.knighthat.kreate3.playback.SongCaches
import me.knighthat.kreate3.playback.downloadDataSourceFactory
import me.knighthat.kreate3.provider.Providers
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL

@RunWith(RobolectricTestRunner::class)
class SongDownloaderFactoryTest {

    private val context = RuntimeEnvironment.getApplication()
    private val caches = SongCaches(context, 1024 * 1024)
    private val song = QueuedSong(Origin.JELLYFIN, "song1")

    private val segments = List(3) { part -> ByteArray(1000) { (part * 7 + it).toByte() } }

    /** Answers like a Jellyfin server converting a song. */
    private val server =
        HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
            .apply {
                createContext("/") { exchange ->
                    val path = exchange.requestURI.path
                    val body = if (path.endsWith("main.m3u8"))
                        playlist.toByteArray()
                    else
                        segments[path.substringAfterLast('/').removeSuffix(".ts").toInt()]
                    exchange.sendResponseHeaders(200, body.size.toLong())
                    exchange.responseBody.use { it.write(body) }
                }
                start()
            }

    private val base = "http://localhost:${server.address.port}"

    private val playlist = """
        #EXTM3U
        #EXT-X-VERSION:3
        #EXT-X-TARGETDURATION:3
        #EXT-X-MEDIA-SEQUENCE:0
        #EXT-X-PLAYLIST-TYPE:VOD
        #EXTINF:3.000000, nodesc
        seg/0.ts
        #EXTINF:3.000000, nodesc
        seg/1.ts
        #EXTINF:2.000000, nodesc
        seg/2.ts
        #EXT-X-ENDLIST
    """.trimIndent()

    private val factory = SongDownloaderFactory(
        caches,
        downloadDataSourceFactory(
            context = context,
            client = OkHttpClient(),
            openSubsonic = OkHttpClient(),
            youTube = OkHttpClient(),
            resolver = DataSourceResolver(
                Providers(emptyList()),
                { _, _, _ -> null },
                hlsUrl = { _, _ -> "$base/Audio/song1/main.m3u8" },
                hlsFetch = { URL(it).readText() },
            ),
            caches = caches,
        ),
        Runnable::run,
    )

    @After
    fun release() {
        server.stop(0)
        caches.cache.release()
        caches.downloads.release()
    }

    private fun request(quality: StreamQuality) =
        DownloadRequest.Builder(
            song.uri.toString(),
            HlsAddress.playlist(song, quality).uri.toAndroidUri()
        )
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .build()

    @Test
    fun aConvertedSongIsMarkedDownloadedOnceItsSegmentsAre() {
        assertNull(caches.downloaded(song))

        factory.createDownloader(request(StreamQuality.MEDIUM)).download(null)

        assertEquals(
            caches.downloads.keys.toString(),
            StreamQuality.MEDIUM,
            caches.downloaded(song)
        )
        segments.indices.forEach {
            val key = HlsAddress.segment(song, StreamQuality.MEDIUM, it).uri.toString()
            assertEquals(1000L, caches.downloads.getCachedBytes(key, 0, 1000))
        }
        assertTrue(
            caches.downloads.isCached(
                HlsAddress.playlist(
                    song,
                    StreamQuality.MEDIUM
                ).uri.toString(), 0, 1
            )
        )
    }

    @Test
    fun removingTheDownloadTakesTheSegmentsAndTheMark() {
        val downloader = factory.createDownloader(request(StreamQuality.MEDIUM))
        downloader.download(null)

        downloader.remove()

        assertNull(caches.downloaded(song))
        assertEquals(emptySet<String>(), caches.downloads.keys)
    }

    @Test
    fun aBetterDownloadDropsTheSegmentsOfAWorseOne() {
        factory.createDownloader(request(StreamQuality.LOW)).download(null)
        factory.createDownloader(request(StreamQuality.HIGH)).download(null)
        assertEquals(StreamQuality.HIGH, caches.downloaded(song))

        caches.dropDownloads(song, kept = StreamQuality.HIGH)

        assertTrue(caches.downloads.keys.none {
            it.startsWith(
                HlsAddress.prefix(
                    song,
                    StreamQuality.LOW
                )
            )
        })
        assertTrue(caches.downloads.keys.any {
            it.startsWith(
                HlsAddress.prefix(
                    song,
                    StreamQuality.HIGH
                )
            )
        })
        assertEquals(StreamQuality.HIGH, caches.downloaded(song))
    }

    @Test
    fun theRequestOfAConvertedSongIsItsPlaylistAndTheOtherIsAFile() {
        val converted = downloadRequest(song, StreamQuality.MEDIUM, byteArrayOf())

        assertEquals(MimeTypes.APPLICATION_M3U8, converted.mimeType)
        assertEquals(
            HlsAddress.playlist(song, StreamQuality.MEDIUM).uri.toAndroidUri(),
            converted.uri
        )
        assertNull(converted.customCacheKey)
        // Both are the song's download
        assertEquals(song.uri.toString(), converted.id)

        val file = downloadRequest(song, StreamQuality.ORIGINAL, byteArrayOf())

        assertNull(file.mimeType)
        assertEquals(song.uri.toAndroidUri(), file.uri)
        assertEquals(song.copy(quality = StreamQuality.ORIGINAL).cacheKey, file.customCacheKey)
        assertEquals(song.uri.toString(), file.id)
    }

    /** Keeps [bytes] in the song cache under [address], like a read through it does. */
    private fun keep(address: HlsAddress, bytes: ByteArray) {
        val file =
            java.io.File(context.filesDir, "kept-${address.part}").apply { writeBytes(bytes) }
        CacheWriter(
            CacheDataSource(caches.cache, FileDataSource()),
            DataSpec.Builder().setUri(android.net.Uri.fromFile(file)).setKey(address.uri.toString())
                .build(),
            null,
            null,
        ).cache()
    }

    @Test
    fun aConvertedSongIsCachedOnceEverySegmentOfItsPlaylistIs() {
        val quality = StreamQuality.MEDIUM
        val lines = segments.indices.joinToString("\n") {
            HlsAddress.segment(
                song,
                quality,
                it
            ).uri.toString()
        }
        keep(HlsAddress.playlist(song, quality), "#EXTM3U\n$lines\n#EXT-X-ENDLIST".toByteArray())

        assertEquals(mapOf(quality to false), caches.copies(song))
        assertNull(caches.cached(song))

        segments.forEachIndexed { index, bytes ->
            keep(
                HlsAddress.segment(song, quality, index),
                bytes
            )
        }

        assertEquals(mapOf(quality to true), caches.copies(song))
        assertEquals(quality, caches.cached(song))
        assertEquals(mapOf(song to quality), caches.cachedSongs())
    }

    @Test
    fun aSongOfAnotherServerIsNotConverted() {
        assertTrue(HlsAddress.converts(Origin.JELLYFIN, StreamQuality.LOW))
        assertTrue(!HlsAddress.converts(Origin.JELLYFIN, StreamQuality.ORIGINAL))
        assertTrue(!HlsAddress.converts(Origin.OPEN_SUBSONIC, StreamQuality.LOW))
        assertTrue(!HlsAddress.converts(Origin.JELLYFIN, null))
    }
}
