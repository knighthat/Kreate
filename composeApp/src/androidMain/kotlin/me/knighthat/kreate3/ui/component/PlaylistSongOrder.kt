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
import me.knighthat.kreate3.model.PlaylistSongSort

/**
 * What the songs of a playlist fetched live (YouTube Music's) can be sorted by, the fields a
 * [MediaItem] carries. The others have nothing to read: no like date or play time of the
 * account, no track number, and every song has the same source.
 */
val LIVE_PLAYLIST_SORTS: Set<PlaylistSongSort> = setOf(
    PlaylistSongSort.NAME,
    PlaylistSongSort.ARTISTS,
    PlaylistSongSort.ALBUM,
    PlaylistSongSort.DURATION,
    PlaylistSongSort.EXPLICIT,
)

/** What the songs of an OpenSubsonic playlist can be sorted by: the same, and the album's track. */
val OPEN_SUBSONIC_PLAYLIST_SORTS: Set<PlaylistSongSort> =
    LIVE_PLAYLIST_SORTS + PlaylistSongSort.ALBUM_POSITION

/**
 * The songs sorted by [sortedBy], the first before the second and so on, as the database does
 * for an app's playlist: a song with no value comes last, and the songs still tied stay in the
 * order they came in (the playlist's), which turns around with [reversed] like the rest. The
 * playlist's order itself, from its end when [reversed], when [sortedBy] holds nothing that can
 * be read in [readable].
 */
fun List<MediaItem>.arrangedBy(
    sortedBy: List<PlaylistSongSort>,
    reversed: Boolean,
    readable: Set<PlaylistSongSort> = LIVE_PLAYLIST_SORTS,
): List<MediaItem> {
    val base = if (reversed) asReversed() else this
    val keys = sortedBy.filter { it in readable }
    if (keys.isEmpty()) return base
    // sortedWith is stable: songs that tie keep the order they have in base
    return base.sortedWith { a, b ->
        keys.firstNotNullOfOrNull { key -> a.compareTo(b, key, reversed).takeIf { it != 0 } } ?: 0
    }
}

private fun MediaItem.compareTo(other: MediaItem, key: PlaylistSongSort, descending: Boolean): Int =
    when (key) {
        PlaylistSongSort.NAME -> compareValues(
            mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() },
            other.mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() },
            descending,
            String.CASE_INSENSITIVE_ORDER,
        )

        PlaylistSongSort.ARTISTS -> compareValues(
            mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() },
            other.mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() },
            descending,
            String.CASE_INSENSITIVE_ORDER,
        )

        PlaylistSongSort.ALBUM -> compareValues(
            mediaMetadata.albumTitle?.toString()?.takeIf { it.isNotBlank() },
            other.mediaMetadata.albumTitle?.toString()?.takeIf { it.isNotBlank() },
            descending,
            String.CASE_INSENSITIVE_ORDER,
        )

        PlaylistSongSort.ALBUM_POSITION -> compareValues(
            mediaMetadata.trackNumber,
            other.mediaMetadata.trackNumber,
            descending,
            naturalOrder(),
        )

        PlaylistSongSort.DURATION -> compareValues(
            mediaMetadata.durationMs,
            other.mediaMetadata.durationMs,
            descending,
            naturalOrder(),
        )

        // Unknown reads as not explicit, see isExplicit
        PlaylistSongSort.EXPLICIT -> compareValues(
            isExplicit,
            other.isExplicit,
            descending,
            naturalOrder()
        )

        else -> 0
    }

/** Values compared the way the database does: none comes last whichever way it runs. */
private fun <T : Any> compareValues(
    a: T?,
    b: T?,
    descending: Boolean,
    order: Comparator<T>,
): Int = when {
    a == null && b == null -> 0
    a == null -> 1
    b == null -> -1
    descending -> order.compare(b, a)
    else -> order.compare(a, b)
}
