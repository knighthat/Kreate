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

import co.touchlab.kermit.Logger
import com.eygraber.uri.Uri
import com.eygraber.uri.toKmpUri
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.model.Origin

/**
 * The address of a part of a song the server converts and sends in segments (HLS), like
 * `kreate://JELLYFIN/<id>/MEDIUM/index.m3u8` for its playlist and `…/MEDIUM/12.ts` for its 13th
 * segment. The server's own addresses carry the token, so the player reads these instead and
 * [JellyfinHls] finds the real ones when a part is read. The quality is in the address, each is a
 * copy of its own in the caches.
 *
 * @property song the song, without a quality
 * @property quality what the server converts the song to, never [StreamQuality.ORIGINAL]
 * @property part the playlist, [PLAYLIST], or a segment, [segment]
 */
internal data class HlsAddress(
    val song: QueuedSong,
    val quality: StreamQuality,
    val part: String,
) {

    val uri: Uri
        get() = Uri.Builder()
            .scheme(SCHEME)
            .authority(song.origin.name)
            .appendPath(song.id)
            .appendPath(quality.name)
            .appendPath(part)
            .build()

    val isPlaylist: Boolean
        get() = part == PLAYLIST

    /** Where the segment is in its playlist, `null` for the playlist. */
    val index: Int?
        get() = part.takeIf { it.endsWith(SEGMENT_SUFFIX) }
            ?.removeSuffix(SEGMENT_SUFFIX)?.toIntOrNull()

    companion object {
        const val PLAYLIST = "index.m3u8"
        private const val SCHEME = "kreate"
        private const val SEGMENT_SUFFIX = ".ts"

        /** The address of the playlist of [song] in [quality]. */
        fun playlist(song: QueuedSong, quality: StreamQuality) =
            HlsAddress(song.song, quality, PLAYLIST)

        fun segment(song: QueuedSong, quality: StreamQuality, index: Int) =
            HlsAddress(song.song, quality, "$index$SEGMENT_SUFFIX")

        /** What every address of [song] in [quality] starts with, to find them in a cache. */
        fun prefix(song: QueuedSong, quality: StreamQuality): String =
            playlist(song, quality).uri.toString().removeSuffix(PLAYLIST)

        /**
         * Whether a song of [origin] in [quality] is converted by its server and read in segments,
         * which a download keeps as segments too, the other qualities are the file itself.
         */
        fun converts(origin: Origin, quality: StreamQuality?) =
            origin == Origin.JELLYFIN && quality != null && quality != StreamQuality.ORIGINAL

        /** @return `null` when [uri] isn't the address of a part of a converted song */
        fun of(uri: android.net.Uri): HlsAddress? = of(uri.toKmpUri())

        fun of(uri: Uri): HlsAddress? {
            if (uri.scheme != SCHEME) return null
            val origin = Origin.entries.firstOrNull { it.name == uri.authority } ?: return null
            val parts = uri.pathSegments.takeIf { it.size == 3 } ?: return null
            val quality = StreamQuality.entries.firstOrNull { it.name == parts[1] } ?: return null
            val address = HlsAddress(QueuedSong(origin, parts[0]), quality, parts[2])
            return address.takeIf { it.isPlaylist || it.index != null }
        }
    }
}

/**
 * Turns the playlist the Jellyfin server sends of a converted song into one of [HlsAddress]es,
 * and remembers where each of its segments really is.
 *
 * @param url the address of the server's playlist of a song in a quality, `null` while the server
 * is off, see [me.knighthat.kreate3.provider.jellyfin.JellyfinProvider.hlsUrl]
 * @param fetch the text at an address, both are read on the thread that asks
 */
internal class JellyfinHls(
    private val url: (songId: String, quality: StreamQuality) -> String?,
    private val fetch: (address: String) -> String,
) {

    /** The addresses of the segments of the songs read lately, by song and quality. */
    private val segments = object : LinkedHashMap<String, List<String>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<String>>) =
            size > MAX_KNOWN_SONGS
    }

    /**
     * The playlist of [address] for the player: the server's, with each segment at the address
     * the player reads it by.
     *
     * @return `null` while the server is off or signed out
     */
    fun playlist(address: HlsAddress): ByteArray? {
        val source = url(address.song.id, address.quality) ?: return null
        return rewrite(address, source, fetch(source))
    }

    /**
     * The real address of the segment of [address], found when its playlist is read again if the
     * one the player has came from the cache.
     *
     * @return `null` while the server is off or signed out, or when the playlist has no such one
     */
    fun segment(address: HlsAddress): String? {
        val index = address.index ?: return null
        known(address)?.let { return it.getOrNull(index) }
        // Parts in the cache may be played without a request, until one isn't
        playlist(address.copy(part = HlsAddress.PLAYLIST)) ?: return null
        return known(address)?.getOrNull(index)
    }

    private fun known(address: HlsAddress): List<String>? =
        synchronized(segments) { segments[keyOf(address)] }

    private fun keyOf(address: HlsAddress) = "${address.song.id}#${address.quality.name}"

    internal fun rewrite(address: HlsAddress, source: String, text: String): ByteArray {
        require(text.trimStart().startsWith("#EXTM3U")) { "Not a playlist" }
        val found = mutableListOf<String>()
        val lines = text.lines().map { line ->
            if (line.isBlank() || line.startsWith("#")) {
                // Keys and maps would need addresses of their own, the server sends none
                if ("URI=" in line) Logger.w(tag = TAG) { "A playlist tag with an address is left as it is" }
                line
            } else {
                found += resolve(source, line.trim())
                HlsAddress.segment(address.song, address.quality, found.lastIndex).uri.toString()
            }
        }
        synchronized(segments) { segments[keyOf(address)] = found }
        return lines.joinToString("\n").toByteArray()
    }

    /** [reference] as an address, relative to the address of the playlist it is in. */
    private fun resolve(playlist: String, reference: String): String =
        java.net.URI(playlist).resolve(reference).toString()

    private companion object {
        const val TAG = "JellyfinHls"
        const val MAX_KNOWN_SONGS = 100
    }
}
