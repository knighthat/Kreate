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
package me.knighthat.kreate3.ui.screen.account

import me.knighthat.kreate3.database.model.DownloadedSong

/**
 * What the Downloaded page sorts its songs by, see [sortedBy]. Never stored, so never mind
 * renaming a value.
 */
enum class DownloadedSort {
    /** When the user downloaded the song. */
    DOWNLOADED_AT,

    /** The title, without regard to case. */
    NAME,

    /** The artists' names, without regard to case. */
    ARTISTS,

    /** The title of the album, without regard to case. */
    ALBUM,

    /** The length of the song. */
    DURATION,

    /** Where the song comes from, by the source's name. */
    ORIGIN,

    /** The room the downloaded file takes. */
    SIZE,
}

/**
 * The songs by the first of [sort], the ones that tie by the second, and so on, then by title; by
 * title alone when empty. Each runs the other way when [reversed], and a song with no value comes
 * last whichever way.
 *
 * @param sizes the bytes a download takes by song id, a song not in it has no size
 */
fun List<DownloadedSong>.sortedBy(
    sort: List<DownloadedSort>,
    reversed: Boolean,
    sizes: Map<String, Long>,
): List<DownloadedSong> {
    val fields = (sort.ifEmpty { listOf(DownloadedSort.NAME) } + DownloadedSort.NAME).distinct()
    val comparators = fields.map { field -> field.comparator(reversed, sizes) } +
            // The same title ties by id, whichever way
            Comparator { a, b -> a.song.songId.compareTo(b.song.songId) }
    return sortedWith { a, b ->
        comparators.firstNotNullOfOrNull { it.compare(a, b).takeIf { result -> result != 0 } } ?: 0
    }
}

private fun DownloadedSort.comparator(
    reversed: Boolean,
    sizes: Map<String, Long>,
): Comparator<DownloadedSong> = when (this) {
    DownloadedSort.DOWNLOADED_AT -> ordered(reversed) { it.downloadedAt }
    DownloadedSort.NAME -> ordered(reversed) { it.song.name?.lowercase() }
    DownloadedSort.ARTISTS ->
        ordered(reversed) {
            it.song.artists.takeIf(List<String>::isNotEmpty)?.joinToString()?.lowercase()
        }

    DownloadedSort.ALBUM -> ordered(reversed) { it.song.albumName?.lowercase() }
    DownloadedSort.DURATION -> ordered(reversed) { it.song.duration }
    DownloadedSort.ORIGIN -> ordered(reversed) { it.song.origin.name.lowercase() }
    DownloadedSort.SIZE -> ordered(reversed) { sizes[it.song.songId] }
}

private fun <T : Comparable<T>> ordered(
    reversed: Boolean,
    key: (DownloadedSong) -> T?,
): Comparator<DownloadedSong> = Comparator { a, b ->
    val first = key(a)
    val second = key(b)
    when {
        first == null && second == null -> 0
        first == null -> 1
        second == null -> -1
        reversed -> second.compareTo(first)
        else -> first.compareTo(second)
    }
}
