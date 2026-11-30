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


package me.knighthat.kreate3.scrobble

import me.knighthat.kreate3.database.model.SourceArtist

/**
 * The artist a song is counted for by a service that takes one: the first of the user's own list,
 * else the first the song credits, under the name the user gave that artist if any. A song that
 * isn't stored has the first its item names, and every artist as one text is the last resort.
 *
 * @param ownArtists the user's own artists of a song, `null` when they didn't change them
 * @param credited the stored artists of a song in credit order, empty when it isn't stored
 * @param ownName what the user sees an artist called, `null` when they have nothing of it
 */
class FirstArtist(
    private val ownArtists: suspend (songId: String) -> List<String>?,
    private val credited: suspend (songId: String) -> List<SourceArtist>,
    private val ownName: suspend (artistId: String) -> String?,
) {

    suspend fun of(track: ScrobbleTrack): String =
        ownArtists(track.songId)?.firstOrNull { it.isNotBlank() }
            ?: storedFirst(track.songId)
            ?: track.firstArtist?.takeIf { it.isNotBlank() }
            ?: track.artist

    private suspend fun storedFirst(songId: String): String? {
        for (artist in credited(songId)) {
            val name = ownName(artist.id)?.takeIf { it.isNotBlank() }
                ?: artist.name?.takeIf { it.isNotBlank() }
            if (name != null) return name
        }
        return null
    }
}
