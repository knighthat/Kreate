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

package me.knighthat.kreate3.playlist

import me.knighthat.kreate3.model.Origin
import kotlin.time.Duration

/**
 * A song to put in an imported playlist, as a file has it.
 *
 * @property id the song's id at its [origin], empty when the file has none
 * @property origin where the song is from, `null` when the file names a source this app doesn't
 * know
 * @property title the song's title, `null` when the file has none
 * @property artists the file's text for its artists, `null` when it has none
 * @property duration its length, `null` when unknown
 * @property thumbnail address of its cover, `null` when the file has none
 * @property artistIds ids of the credited artists at the song's origin, in the order of the names
 * in [artists]; empty when the file has none
 * @property albumId id of its album at the song's origin, `null` when the file has none
 * @property albumName `null` when the file has none
 * @property albumYear `null` when unknown
 * @property albumPosition its place on the album, `null` when unknown
 * @property fromOldApp whether the file is the old Kreate app's, which doesn't name sources
 * @property matchOnYouTube whether it is a track of another service (an Exportify file's, [id]
 * is its Spotify address then), which goes in as the YouTube song matching its [title],
 * [artistNames] and [duration]
 * @property artistNames the names of its artists one by one, empty when the file has them only
 * in [artists]
 * @property isrc its recording's ISRC, `null` when the file has none
 */
data class PlaylistSong(
    val id: String,
    val origin: Origin?,
    val title: String? = null,
    val artists: String? = null,
    val duration: Duration? = null,
    val thumbnail: String? = null,
    val artistIds: List<String> = emptyList(),
    val albumId: String? = null,
    val albumName: String? = null,
    val albumYear: Int? = null,
    val albumPosition: Int? = null,
    val fromOldApp: Boolean = false,
    val matchOnYouTube: Boolean = false,
    val artistNames: List<String> = emptyList(),
    val isrc: String? = null,
)

/** A playlist to make out of a file: its [name] and its [songs] in order. */
data class PlaylistToImport(val name: String, val songs: List<PlaylistSong>)
