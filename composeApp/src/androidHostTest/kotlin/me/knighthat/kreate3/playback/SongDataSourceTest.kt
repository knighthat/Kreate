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

import android.content.Context
import androidx.media3.common.C
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import com.eygraber.uri.Uri
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Artist
import me.knighthat.kreate3.database.model.Song
import me.knighthat.kreate3.database.toFileUri
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.Provider
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.provider.SearchResults
import me.knighthat.kreate3.writeBytes
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * Where songs are read from: downloads, then the cache, then their address. Songs are set to
 * [StreamQuality.HIGH], so what is streamed through the cache is its HIGH copy.
 */
@RunWith(RobolectricTestRunner::class)
class SongDataSourceTest {

    private class FakeProvider(override val origin: Origin, val uri: () -> Uri?) : Provider {
        /** Times [playbackUri] was asked. */
        var asked = 0

        override suspend fun search(query: String, limit: Int, offset: Int): SearchResults = TODO()
        override suspend fun song(songId: String): Song? = TODO()
        override suspend fun album(albumId: String): Album? = TODO()
        override suspend fun artist(artistId: String): Artist? = TODO()
        override suspend fun songsOf(albumId: String): List<Song> = TODO()
        override suspend fun albumsOf(artistId: String): List<Album> = TODO()
        override suspend fun playbackUri(songId: String): Uri? = uri().also { asked++ }
        override fun artworkUri(artworkId: String, size: Int?): Uri? = TODO()
    }

    private val context: Context = RuntimeEnvironment.getApplication()

    private val audio = ByteArray(64 * 1024) { it.toByte() }
    private val file = (context.filesDir.toOkioPath() / "song.bin").apply { writeBytes(audio) }

    /** The song's address, `null` for a source that is off. */
    private var address: Uri? = file.toFileUri()

    private val local = FakeProvider(Origin.LOCAL) { address }
    private val server = FakeProvider(Origin.OPEN_SUBSONIC) { address }

    /** Whether songs of the server skip the cache. */
    private var directPlay = false

    private val caches = SongCaches(context, 1024 * 1024)

    /** Whether the server is switched off. */
    private var serverOff = false

    /** What the data sources take for the time since the device started. */
    private var uptime = 0L

    private val factory = songDataSourceFactory(
        context = context,
        client = OkHttpClient(),
        openSubsonic = OkHttpClient(),
        youTube = OkHttpClient(),
        resolver = DataSourceResolver(
            Providers(listOf(local, server, FakeProvider(Origin.YOUTUBE) { null })),
            { _, _, _ -> null },
            isOff = { serverOff && it == Origin.OPEN_SUBSONIC },
        ),
        caches = caches,
        copies = CacheCopies(caches::copies, caches::drop, { StreamQuality.HIGH }, { true }),
        directPlay = { directPlay },
        now = { uptime },
    )

    @After
    fun release() {
        caches.cache.release()
        caches.downloads.release()
    }

    /**
     * Reads [song] from [position]. With [guess] no read crosses that byte of the song, so one
     * ends exactly there: one reading past the length a reader was told goes on to the end, which
     * would depend on how the bytes arrive.
     */
    private fun read(song: QueuedSong, position: Long = 0, guess: Int? = null): ByteArray {
        val source = factory.createDataSource()
        val out = ByteArrayOutputStream()
        try {
            source.open(
                DataSpec.Builder().setUri(song.uri.toString()).setPosition(position).build()
            )
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val beforeGuess = guess?.let { it - position.toInt() - out.size() } ?: 0
                val length = if (beforeGuess > 0) minOf(beforeGuess, buffer.size) else buffer.size
                val read = source.read(buffer, 0, length)
                if (read == C.RESULT_END_OF_INPUT) break
                out.write(buffer, 0, read)
            }
        } finally {
            source.close()
        }
        return out.toByteArray()
    }

    /** Bytes [cache] keeps of [song], of its HIGH copy unless [quality] says otherwise. */
    private fun cachedIn(
        cache: Cache,
        song: QueuedSong,
        quality: StreamQuality? = StreamQuality.HIGH,
    ): Long =
        cache.getCachedBytes(song.copy(quality = quality).cacheKey, 0, C.LENGTH_UNSET.toLong())

    @Test
    fun streamedSongIsKeptInTheCacheNotTheDownloads() {
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")

        assertArrayEquals(audio, read(song))
        assertEquals(audio.size.toLong(), cachedIn(caches.cache, song))
        assertEquals(0L, cachedIn(caches.downloads, song))
    }

    @Test
    fun serverSongSkipsTheCacheWithDirectPlay() {
        directPlay = true
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")

        assertArrayEquals(audio, read(song))
        assertEquals(0L, cachedIn(caches.cache, song))
        assertEquals(0L, cachedIn(caches.cache, song, quality = null))

        // Asked again every time
        read(song)
        assertEquals(2, server.asked)
    }

    @Test
    fun cachedSongIsReadWithoutAskingForItsAddress() {
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
        read(song)

        // The server is off now
        address = null
        assertArrayEquals(audio, read(song))
        assertEquals(1, server.asked)
    }

    @Test
    fun downloadedSongIsReadFromTheDownloads() {
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
        CacheWriter(
            CacheDataSource(caches.downloads, FileDataSource()),
            DataSpec.Builder()
                .setUri(file.toFileUri().toString())
                .setKey(song.copy(quality = StreamQuality.HIGH).cacheKey)
                .build(),
            null,
            null,
        ).cache()

        address = null
        assertArrayEquals(audio, read(song))
        assertEquals(0, server.asked)
        // Nothing is copied to the cache
        assertEquals(0L, cachedIn(caches.cache, song))
    }

    /** Writes [bytes] to [cache] as the [quality] copy of [song]. */
    private fun store(cache: Cache, song: QueuedSong, quality: StreamQuality, bytes: ByteArray) {
        val source =
            (context.filesDir.toOkioPath() / "stored-${quality.name}.bin").apply { writeBytes(bytes) }
        CacheWriter(
            CacheDataSource(cache, FileDataSource()),
            DataSpec.Builder()
                .setUri(source.toFileUri().toString())
                .setKey(song.copy(quality = quality).cacheKey)
                .build(),
            null,
            null,
        ).cache()
    }

    @Test
    fun downloadWinsOverTheCacheWhateverItsQuality() {
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
        val downloaded = audio.reversedArray()
        store(caches.cache, song, StreamQuality.HIGH, audio)
        store(caches.downloads, song, StreamQuality.LOW, downloaded)

        assertArrayEquals(downloaded, read(song))
        assertEquals(0, server.asked)
    }

    @Test
    fun downloadedSongIsReadFromTheDownloadsWithDirectPlay() {
        directPlay = true
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
        store(caches.downloads, song, StreamQuality.LOW, audio)

        address = null
        assertArrayEquals(audio, read(song))
        assertEquals(0, server.asked)
    }

    @Test
    fun playbackNeverWritesTheDownloads() {
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
        // Half downloaded, like while the downloader runs
        store(caches.downloads, song, StreamQuality.HIGH, audio.copyOf(audio.size / 2))
        val before = cachedIn(caches.downloads, song)

        assertArrayEquals(audio.copyOf(audio.size / 2), read(song).copyOf(audio.size / 2))
        assertEquals(before, cachedIn(caches.downloads, song))
    }

    @Test
    fun readOnlyCacheRefusesWrites() {
        val cache = ReadOnlyCache(caches.downloads)
        val key = QueuedSong(Origin.OPEN_SUBSONIC, "s1").cacheKey

        assertThrows(UnsupportedOperationException::class.java) { cache.startFile(key, 0, 1) }
        assertThrows(UnsupportedOperationException::class.java) { cache.removeResource(key) }
        assertThrows(UnsupportedOperationException::class.java) { cache.release() }
    }

    /** Downloads [song] in [quality] the way the downloader does. */
    private fun download(song: QueuedSong, quality: StreamQuality) {
        val upstream = downloadDataSourceFactory(
            context = context,
            client = OkHttpClient(),
            openSubsonic = OkHttpClient(),
            youTube = OkHttpClient(),
            resolver = DataSourceResolver(
                Providers(listOf(local, server, FakeProvider(Origin.YOUTUBE) { null })),
                { _, _, _ -> null },
            ),
            caches = caches,
        )
        CacheWriter(
            CacheDataSource(caches.downloads, upstream.createDataSource()),
            DataSpec.Builder()
                .setUri(song.uri.toString())
                .setKey(song.copy(quality = quality).cacheKey)
                .build(),
            null,
            null,
        ).cache()
    }

    @Test
    fun downloadMovesTheCachedCopyWithoutStreaming() {
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
        store(caches.cache, song, StreamQuality.HIGH, audio)

        address = null
        download(song, StreamQuality.HIGH)
        assertEquals(0, server.asked)
        assertEquals(audio.size.toLong(), cachedIn(caches.downloads, song))
        assertEquals(StreamQuality.HIGH, caches.downloaded(song))
    }

    @Test
    fun downloadStreamsWhatTheCacheLacksWithoutCachingIt() {
        val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")

        download(song, StreamQuality.HIGH)
        assertEquals(1, server.asked)
        assertEquals(audio.size.toLong(), cachedIn(caches.downloads, song))
        assertEquals(0L, cachedIn(caches.cache, song))
    }

    @Test
    fun songOnTheDeviceIsNeverCached() {
        val song = QueuedSong(Origin.LOCAL, "42")

        assertArrayEquals(audio, read(song))
        assertEquals(0L, cachedIn(caches.cache, song, quality = null))
        assertEquals(0L, cachedIn(caches.downloads, song, quality = null))

        // Read where it is every time
        read(song)
        assertEquals(2, local.asked)
    }

    @Test
    fun songNeitherCachedNorReachableFails() {
        address = null
        assertThrows(DataSourceException::class.java) {
            read(QueuedSong(Origin.OPEN_SUBSONIC, "s1"))
        }
    }

    /**
     * A server converting a song as it sends it, like Navidrome does: whatever the first request
     * asks, it answers from the start, with a guess of the length, takes no ranges and ends the
     * stream short of the guess. Asked again, the file is whole: it sends the range asked, if
     * [sendsRest], or says there is none from the file's end on.
     */
    private class ConvertingServer(
        private val file: ByteArray,
        private val guess: Int,
        private val sent: Int,
        private val sendsRest: Boolean = true,
        private val takesNoRanges: Boolean = true,
    ) : AutoCloseable {

        private val socket = ServerSocket(0)

        /** The `Range` of each request, `null` for one without. */
        val ranges = CopyOnWriteArrayList<String?>()

        val address: Uri
            get() = Uri.parse("http://localhost:${socket.localPort}/song")

        init {
            thread(isDaemon = true) {
                while (!socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    client.use(::answer)
                }
            }
        }

        private fun answer(client: Socket) {
            val request = client.getInputStream().bufferedReader()
            val headers = generateSequence { request.readLine() }.takeWhile { it.isNotEmpty() }
                .toList()
            val range = headers.firstOrNull { it.startsWith("Range:", ignoreCase = true) }
                ?.substringAfter(':')?.trim()
            ranges += range
            val out = client.getOutputStream()
            fun head(status: String, vararg lines: String) = out.write(
                (listOf("HTTP/1.1 $status", "Connection: close", *lines)
                    .joinToString("\r\n") + "\r\n\r\n").toByteArray()
            )

            if (ranges.size == 1) {
                val ranging = if (takesNoRanges) "none" else "bytes"
                head("200 OK", "Content-Length: $guess", "Accept-Ranges: $ranging")
                out.write(file, 0, sent)
            } else {
                val (from, to) = checkNotNull(range).removePrefix("bytes=").split('-')
                    .let { it[0].toInt() to (it[1].toIntOrNull() ?: (file.size - 1)) }
                if (from >= file.size) {
                    head(
                        "416 Range Not Satisfiable",
                        "Content-Length: 0",
                        "Content-Range: bytes */${file.size}",
                    )
                    return
                }
                val length = to - from + 1
                head(
                    "206 Partial Content",
                    "Content-Length: $length",
                    "Content-Range: bytes $from-$to/${file.size}",
                )
                if (sendsRest) out.write(file, from, length)
            }
            out.flush()
        }

        override fun close() = socket.close()
    }

    @Test
    fun aConvertedSongCutShortOfItsGuessedLengthGoesOnThroughTheCache() {
        ConvertingServer(audio, guess = 48 * 1024, sent = 40 * 1024).use {
            address = it.address

            val read = read(QueuedSong(Origin.OPEN_SUBSONIC, "s1"), guess = 48 * 1024)

            // The reader keeps to the length it was first told
            assertArrayEquals(audio.copyOf(48 * 1024), read)
            assertEquals(listOf(null, "bytes=40960-"), it.ranges.toList())
        }
    }

    @Test
    fun aConvertedSongCutShortOfItsGuessedLengthGoesOnWithDirectPlay() {
        directPlay = true
        ConvertingServer(audio, guess = 48 * 1024, sent = 40 * 1024).use {
            address = it.address

            val read = read(QueuedSong(Origin.OPEN_SUBSONIC, "s1"), guess = 48 * 1024)

            assertArrayEquals(audio.copyOf(48 * 1024), read)
            assertEquals(listOf(null, "bytes=40960-"), it.ranges.toList())
        }
    }

    @Test
    fun aReadNearTheEndOfAConvertedSongGoesOn() {
        ConvertingServer(audio, guess = 48 * 1024, sent = 40 * 1024).use {
            address = it.address

            val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
            val read = read(song, position = 32L * 1024, guess = 48 * 1024)

            assertArrayEquals(audio.copyOfRange(32 * 1024, 48 * 1024), read)
            assertEquals(listOf("bytes=32768-", "bytes=40960-"), it.ranges.toList())
        }
    }

    @Test
    fun aSongCutShortWhileConvertedIsWholeTheNextTime() {
        ConvertingServer(audio, guess = 48 * 1024, sent = 40 * 1024).use {
            address = it.address
            val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
            read(song, guess = 48 * 1024)

            // The server has said how long the file really is meanwhile
            assertNull(caches.cached(song))
            assertArrayEquals(audio, read(song))
            assertEquals(StreamQuality.HIGH, caches.cached(song))

            address = null
            assertArrayEquals(audio, read(song))
        }
    }

    @Test
    fun aPausedStreamIsNotOpenedAgainOnceTheServerIsOff() {
        directPlay = true
        ConvertingServer(audio, audio.size, audio.size, takesNoRanges = false).use {
            address = it.address
            val source = factory.createDataSource()
            try {
                val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
                source.open(DataSpec.Builder().setUri(song.uri.toString()).build())
                val buffer = ByteArray(8 * 1024)
                source.read(buffer, 0, buffer.size)

                // Paused long enough to be opened again, and switched off meanwhile
                uptime += 60_000
                serverOff = true

                assertThrows(IOException::class.java) { source.read(buffer, 0, buffer.size) }
                assertEquals(1, it.ranges.size)
            } finally {
                source.close()
            }
        }
    }

    /** Reads only the start of [song], like a player that goes on to another part of it. */
    private fun readStart(song: QueuedSong) {
        val source = factory.createDataSource()
        try {
            source.open(DataSpec.Builder().setUri(song.uri.toString()).build())
            source.read(ByteArray(8 * 1024), 0, 8 * 1024)
        } finally {
            source.close()
        }
    }

    @Test
    fun aCopyLeftAtTheGuessedLengthLearnsTheRealOne() {
        ConvertingServer(audio, guess = 48 * 1024, sent = 40 * 1024).use {
            address = it.address
            val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
            readStart(song)

            // The server says the real length with the first part it is asked for
            read(song, position = 40L * 1024)
            assertArrayEquals(audio, read(song))
        }
    }

    @Test
    fun aDownloadOfASongBeingConvertedIsWhole() {
        ConvertingServer(audio, guess = 48 * 1024, sent = 40 * 1024).use {
            address = it.address
            val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")

            download(song, StreamQuality.HIGH)

            assertEquals(audio.size.toLong(), cachedIn(caches.downloads, song))
            assertEquals(StreamQuality.HIGH, caches.downloaded(song))
            assertArrayEquals(audio, read(song))
            assertEquals(listOf(null, "bytes=40960-"), it.ranges.toList())
        }
    }

    @Test
    fun aDownloadDoesNotEndWhereAPartInTheCacheWasToldItWould() {
        ConvertingServer(audio, guess = 48 * 1024, sent = 40 * 1024).use {
            address = it.address
            val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")
            // Left in the cache with the guessed length
            readStart(song)

            download(song, StreamQuality.HIGH)

            assertEquals(audio.size.toLong(), cachedIn(caches.downloads, song))
            assertArrayEquals(audio, read(song))
        }
    }

    @Test
    fun aDownloadOfASongShorterThanItsGuessEndsAtItsEnd() {
        ConvertingServer(audio, guess = 80 * 1024, sent = audio.size).use {
            address = it.address
            val song = QueuedSong(Origin.OPEN_SUBSONIC, "s1")

            download(song, StreamQuality.HIGH)

            assertEquals(StreamQuality.HIGH, caches.downloaded(song))
            assertArrayEquals(audio, read(song))
            assertEquals(listOf(null, "bytes=65536-"), it.ranges.toList())
        }
    }

    @Test
    fun aCutStreamWithNothingMoreToSendFails() {
        directPlay = true
        ConvertingServer(audio, 48 * 1024, 40 * 1024, sendsRest = false).use {
            address = it.address

            assertThrows(IOException::class.java) { read(QueuedSong(Origin.OPEN_SUBSONIC, "s1")) }
            // Asked once more, not over and over
            assertEquals(2, it.ranges.size)
        }
    }

    @Test
    fun aCutStreamOfAFileIsLeftToThePlayer() {
        directPlay = true
        ConvertingServer(audio, 48 * 1024, 40 * 1024, takesNoRanges = false).use {
            address = it.address

            assertThrows(IOException::class.java) { read(QueuedSong(Origin.OPEN_SUBSONIC, "s1")) }
            assertEquals(1, it.ranges.size)
        }
    }
}
