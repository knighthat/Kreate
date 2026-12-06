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
 * What the Albums tab is sorted by, see `Preferences.HOME_ALBUMS_SORT`, where several of them come
 * in order of priority. Stored by name, so never rename a value. Albums that tie come by title.
 */
enum class AlbumListSort {
    /** The title, without regard to case. */
    NAME,

    /** The artists' names, without regard to case. */
    ARTISTS,

    /** The year it came out. */
    YEAR,

    /** How many songs of the album the library knows. */
    SONG_COUNT,

    /** Whether it is marked explicit. */
    EXPLICIT,

    /** Where it comes from, by the origin's name. */
    ORIGIN,

    /** When the user bookmarked it. */
    BOOKMARKED_AT,

    /** How long the user listened to the album's songs in all, from the play history. */
    TOTAL_PLAY_TIME;

    /** Whether the order reads the play history, which changes while a song plays. */
    val readsHistory: Boolean get() = this == TOTAL_PLAY_TIME
}

/**
 * What the Artists tab is sorted by, see `Preferences.HOME_ARTISTS_SORT`, where several of them
 * come in order of priority. Stored by name, so never rename a value. Artists that tie come by
 * name.
 */
enum class ArtistListSort {
    /** The name, without regard to case. */
    NAME,

    /** How many songs of the artist the library knows. */
    SONG_COUNT,

    /** Where it comes from, by the origin's name. */
    ORIGIN,

    /** When the user followed the artist. */
    FOLLOW_SINCE,

    /** How long the user listened to the artist's songs in all, from the play history. */
    TOTAL_PLAY_TIME;

    /** Whether the order reads the play history, which changes while a song plays. */
    val readsHistory: Boolean get() = this == TOTAL_PLAY_TIME
}

/**
 * What the Playlists tab is sorted by, see `Preferences.HOME_PLAYLISTS_SORT`, where several of
 * them come in order of priority. Stored by name, so never rename a value. Pinned playlists stay
 * first whatever the order, and playlists that tie come by name.
 */
enum class PlaylistListSort {
    /** The name, without regard to case. */
    NAME,

    /** Where it comes from, by the origin's name. */
    ORIGIN,

    /** Whether it is a monthly playlist. */
    MONTHLY,

    /** When the playlist was made. */
    CREATED_AT,

    /** When its songs or details last changed. */
    UPDATED_AT,

    /** How many songs it holds. */
    SONG_COUNT,
}
