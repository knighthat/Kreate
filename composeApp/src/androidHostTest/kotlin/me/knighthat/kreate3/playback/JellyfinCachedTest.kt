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

package me.knighthat.kreate3.playback

import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.model.Origin
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class JellyfinCachedTest {

    private val context = RuntimeEnvironment.getApplication()
    private val caches = SongCaches(context, 1024 * 1024)
    private val song = QueuedSong(Origin.JELLYFIN, "song1")
    private val segments = List(3) { part -> ByteArray(1000) { (part * 7 + it).toByte() } }

    @After
    fun release() {
        caches.cache.release()
        caches.downloads.release()
    }

    /** Keeps [bytes] in the song cache under [address], like a read through it does. */
    private fun keep(address: HlsAddress, bytes: ByteArray) {
        val file = File(context.filesDir, "kept-${address.part}").apply { writeBytes(bytes) }
        CacheWriter(
            CacheDataSource(caches.cache, FileDataSource()),
            DataSpec.Builder()
                .setUri(android.net.Uri.fromFile(file))
                .setKey(address.uri.toString())
                .build(),
            null,
            null,
        ).cache()
    }

    @Test
    fun aConvertedSongIsCachedOnceEverySegmentOfItsPlaylistIs() {
        val quality = StreamQuality.MEDIUM
        val lines = segments.indices.joinToString("\n") {
            HlsAddress.segment(song, quality, it).uri.toString()
        }
        keep(HlsAddress.playlist(song, quality), "#EXTM3U\n$lines\n#EXT-X-ENDLIST".toByteArray())

        assertEquals(mapOf(quality to false), caches.copies(song))
        assertNull(caches.cached(song))

        segments.forEachIndexed { index, bytes ->
            keep(HlsAddress.segment(song, quality, index), bytes)
        }

        assertEquals(mapOf(quality to true), caches.copies(song))
        assertEquals(quality, caches.cached(song))
        assertEquals(mapOf(song to quality), caches.cachedSongs())
    }

    @Test
    fun otherSourcesAreNeverConverted() {
        assertEquals(true, HlsAddress.converts(Origin.JELLYFIN, StreamQuality.LOW))
        assertEquals(false, HlsAddress.converts(Origin.JELLYFIN, StreamQuality.ORIGINAL))
        assertEquals(false, HlsAddress.converts(Origin.OPEN_SUBSONIC, StreamQuality.LOW))
        assertEquals(false, HlsAddress.converts(Origin.JELLYFIN, null))
    }
}
