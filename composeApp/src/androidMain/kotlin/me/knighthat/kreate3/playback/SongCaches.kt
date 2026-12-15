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
import android.os.Process
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import co.touchlab.kermit.Logger
import com.eygraber.uri.toKmpUri
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import me.knighthat.kreate3.AppRestart
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.preferences.GlobalPreferences
import okio.Path.Companion.toOkioPath
import kotlin.concurrent.thread

/**
 * Where the songs of a server or YouTube are kept on the device, shared by every profile. Songs
 * on the device are never kept, they are read where they are. A song is stored under
 * [QueuedSong.cacheKey] in both.
 *
 * Their index is the database `exoplayer_internal.db`, left out of backups like the files.
 *
 * @param cacheSize bytes [cache] keeps at most, see [GlobalPreferences.MEDIA3_CACHE_SIZE], `0` turns it
 * off ([caching])
 */
@OptIn(UnstableApi::class)
class SongCaches internal constructor(context: Context, cacheSize: Long) {

    constructor(context: Context) : this(
        context,
        AppRestart.readOnce(GlobalPreferences.MEDIA3_CACHE_SIZE),
    )

    companion object {

        private const val TAG = "SongCaches"

        /**
         * Caches for an app that keeps no songs, like the TV's: what is streamed isn't kept and
         * nothing is downloaded, [downloads] stays empty.
         */
        fun streamingOnly(context: Context): SongCaches = SongCaches(context, 0)
    }

    /**
     * Whether what is streamed is kept in [cache]. While it is off, songs are streamed every time
     * and what [cache] kept from before is deleted.
     */
    val caching: Boolean = cacheSize > 0

    /** The database of both, the downloader keeps its list of downloads in it too. */
    val database = StandaloneDatabaseProvider(context)

    private val _changed = MutableSharedFlow<QueuedSong>(
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * Songs whose copies in [cache] may have changed, a copy became whole or was dropped. Each is
     * without a quality, see [QueuedSong.song].
     */
    val changed: SharedFlow<QueuedSong> = _changed.asSharedFlow()

    /**
     * What was streamed, the songs read least recently are dropped to stay under its size. It is
     * in the cache folder, Android may empty it when the device runs out of space.
     */
    val cache: Cache = SimpleCache(
        (context.cacheDir.toOkioPath() / "exoplayer").toFile(),
        LeastRecentlyUsedCacheEvictor(cacheSize),
        database,
    )

    /**
     * What the user downloaded, kept until it is removed: nothing is dropped to make room, the
     * downloader refuses new songs once it holds [GlobalPreferences.MEDIA3_DOWNLOAD_SIZE]. Playback only
     * reads it.
     */
    val downloads: Cache = SimpleCache(
        (context.noBackupFilesDir.toOkioPath() / "exoplayer").toFile(),
        NoOpCacheEvictor(),
        database,
    )

    init {
        // The evictor only drops songs when one is written, nothing is while the cache is off
        if (!caching) thread(name = "SongCacheClear") {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            clear()
        }
    }

    /** Size in bytes of the file [cache] keeps parts of for [song], `null` when unknown. */
    fun cachedLength(song: QueuedSong): Long? =
        ContentMetadata.getContentLength(cache.getContentMetadata(song.cacheKey))
            .takeIf { it >= 0 && cache.getCachedSpans(song.cacheKey).isNotEmpty() }

    /**
     * Keeps [length] as the size of the file [cache] keeps parts of under [key], if it is longer
     * than the one kept: a server converting a song can only guess its size, short of it at times,
     * and a copy kept to the guess ends early. Nothing happens to a copy without a size.
     */
    fun lengthen(key: String, length: Long) {
        try {
            val kept = ContentMetadata.getContentLength(cache.getContentMetadata(key))
            if (kept == C.LENGTH_UNSET.toLong() || length <= kept) return
            val mutations = ContentMetadataMutations()
            ContentMetadataMutations.setContentLength(mutations, length)
            cache.applyContentMetadataMutations(key, mutations)
        } catch (e: Exception) {
            // The song plays on, the next answer says the size again
            Logger.w(e, TAG) { "Couldn't keep the length of $key" }
        }
    }

    /**
     * What [kept] ([cache] or [downloads]) holds of [song] in every quality, segments included:
     * the bytes on the device, and the qualities they are in. It goes through every key, keep it
     * off the main thread.
     */
    fun held(kept: Cache, song: QueuedSong): Pair<Long, Set<StreamQuality>> {
        var bytes = 0L
        val qualities = mutableSetOf<StreamQuality>()
        kept.keys.forEach { key ->
            val segment = key.toKmpUri().let(HlsAddress::of)
            val copy = QueuedSong.ofCacheKey(key)
            val [owner, quality] =
                if (segment != null)
                    segment.song to segment.quality
                else
                    (copy?.song ?: return@forEach) to copy.quality
            if (owner.song != song.song) return@forEach
            val size = kept.getCachedSpans(key).sumOf { it.length }
            if (size <= 0) return@forEach
            bytes += size
            quality?.let(qualities::add)
        }
        return bytes to qualities
    }

    /**
     * The copies [cache] keeps of [song], one for each quality it was read in through the cache
     * ([QueuedSong.cacheKey]), with whether the whole song is in it.
     */
    fun copies(song: QueuedSong): Map<StreamQuality, Boolean> =
        StreamQuality.entries.mapNotNull { quality ->
            if (HlsAddress.converts(song.origin, quality)) {
                // Kept as segments, whole once every one of its playlist is
                return@mapNotNull cache.segmentsWhole(song, quality)?.let { quality to it }
            }
            val key = song.copy(quality = quality).cacheKey
            if (cache.getCachedSpans(key).isEmpty()) return@mapNotNull null
            val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
            quality to cache.isWhole(key)
        }.toMap()

    /** The best quality [cache] keeps the whole of [song] in, `null` when it has no whole copy. */
    fun cached(song: QueuedSong): StreamQuality? =
        copies(song).filterValues { it }.keys.maxOrNull()

    /**
     * Every song [cache] keeps a whole copy of, without a quality ([QueuedSong.song]), with the
     * best quality it is kept in. It goes through the whole cache, keep it off the main thread.
     */
    fun cachedSongs(): Map<QueuedSong, StreamQuality> = buildMap {
        cache.keys.forEach { key ->
            val playlist = key.toKmpUri().let(HlsAddress::of)?.takeIf { it.isPlaylist }
            if (playlist != null) {
                val song = playlist.song
                if (cache.segmentsWhole(song, playlist.quality) == true
                    && (get(song) ?: playlist.quality) <= playlist.quality
                ) put(song, playlist.quality)
                return@forEach
            }
            val copy = QueuedSong.ofCacheKey(key) ?: return@forEach
            val quality = copy.quality ?: return@forEach
            if (!cache.isWhole(key)) return@forEach
            val song = copy.song
            if ((get(song) ?: quality) <= quality) put(song, quality)
        }
    }

    /**
     * The best quality [downloads] keeps the whole of [song] in, the one playback reads it in,
     * `null` when it isn't downloaded or not completely yet.
     */
    fun downloaded(song: QueuedSong): StreamQuality? =
        StreamQuality.entries.reversed()
            .firstOrNull { downloads.isWhole(song.copy(quality = it).cacheKey) }

    /**
     * Drops the copies [downloads] keeps of [song] in every quality but [kept], like a lower one
     * once a better one is whole. Only the downloader calls it, playback never writes [downloads].
     */
    fun dropDownloads(song: QueuedSong, kept: StreamQuality? = null) =
        StreamQuality.entries.filter { it != kept }.forEach { dropDownload(song, it) }

    /** Drops what [cache] keeps of [song], of its [QueuedSong.quality]. */
    fun drop(song: QueuedSong) {
        cache.removeResource(song.cacheKey)
        changed(song)
    }

    /** Drops every copy [cache] keeps of [song], in any quality. */
    fun dropAll(song: QueuedSong) {
        StreamQuality.entries.forEach {
            cache.removeResource(song.copy(quality = it).cacheKey)
            cache.removeSegments(song, it)
        }
        changed(song)
    }

    /**
     * Drops everything [cache] keeps, every copy of every song. It goes through the whole cache,
     * keep it off the main thread. Parts being read stay until they're let go.
     */
    fun clear() = cache.keys.forEach { key ->
        cache.removeResource(key)
        QueuedSong.ofCacheKey(key)?.let(::changed)
    }

    /** Tells [changed] that the copies of [song] in [cache] may have changed. */
    fun changed(song: QueuedSong) {
        _changed.tryEmit(song.song)
    }

    /**
     * Drops the playlist and the segments of [song] in [quality], which a server converting it
     * sent, see [HlsAddress]. Nothing happens for a song no server converts.
     */
    private fun Cache.removeSegments(song: QueuedSong, quality: StreamQuality) {
        if (!HlsAddress.converts(song.origin, quality)) return
        val prefix = HlsAddress.prefix(song, quality)
        keys.filter { it.startsWith(prefix) }.forEach(::removeResource)
    }

    /** Drops what [downloads] keeps of [song] in [quality], the file or its segments. */
    fun dropDownload(song: QueuedSong, quality: StreamQuality) {
        downloads.removeResource(song.copy(quality = quality).cacheKey)
        downloads.removeSegments(song, quality)
    }

    /**
     * Whether every segment of the playlist [this] keeps for [song] in [quality] is kept too,
     * `null` when it has no playlist.
     */
    private fun Cache.segmentsWhole(song: QueuedSong, quality: StreamQuality): Boolean? {
        val playlist = getCachedSpans(HlsAddress.playlist(song, quality).uri.toString())
            .firstOrNull { it.isCached && it.position == 0L }?.file ?: return null
        val count = try {
            playlist.readLines().count { it.isNotBlank() && !it.startsWith("#") }
        } catch (e: java.io.IOException) {
            return null
        }
        return count > 0 && (0 until count).all {
            isWhole(HlsAddress.segment(song, quality, it).uri.toString())
        }
    }

    private fun Cache.isWhole(key: String): Boolean {
        val length = ContentMetadata.getContentLength(getContentMetadata(key))
        return length >= 0 && isCached(key, 0, length)
    }
}
