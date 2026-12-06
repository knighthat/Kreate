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
package me.knighthat.kreate3.model

/**
 * What the songs of a playlist are sorted by, see `Preferences.LOCAL_PLAYLIST_SORT`, where several
 * of them come in order of priority. Stored by name, so never rename a value. Songs that tie come
 * in the order they were added to the playlist, which turns around with the direction.
 */
enum class PlaylistSongSort {
    /**
     * Where the playlist itself puts them, the order they can be moved in. No two songs tie, so
     * what comes after it never counts; the sheet leaves it out, an empty list is this.
     */
    POSITION,

    /** The title, without regard to case. */
    NAME,

    /** The artists' names, without regard to case. */
    ARTISTS,

    /** The title of the album, without regard to case. */
    ALBUM,

    /** The place of the song in its album. */
    ALBUM_POSITION,

    /** The length of the song. */
    DURATION,

    /** Whether the song is explicit. */
    EXPLICIT,

    /** Where the song comes from, by the source's name. */
    ORIGIN,

    /** When the user liked the song. */
    LIKED_AT,

    /** How long the user listened to the song, over every play. Read from the play history. */
    TOTAL_PLAY_TIME,

    /**
     * How many times the user listened to the song: the time spent over its length, as Statistics
     * counts a listen (a listen per play while the length is unknown). Read from the play history.
     */
    RELATIVE_PLAY_TIME;

    /** Whether the order is read from the play history, which takes longer than a column. */
    val readsHistory: Boolean get() = this == TOTAL_PLAY_TIME || this == RELATIVE_PLAY_TIME
}
