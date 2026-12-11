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

package me.knighthat.kreate3.provider.jellyfin

import com.eygraber.uri.Uri
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Artist
import me.knighthat.kreate3.database.model.Song
import me.knighthat.kreate3.database.model.SongFormat
import me.knighthat.kreate3.database.model.UserPlaylist
import me.knighthat.kreate3.database.repository.RemoteSong
import me.knighthat.kreate3.model.Origin

/** Tags the format of a song's file on a Jellyfin server, a song of it is one file. */
const val JELLYFIN_FORMAT = "jellyfin"

/** Loudness, in LUFS, the server brings a song to with its normalization gain. */
const val JELLYFIN_NORMALIZED_LUFS = -18

/**
 * The format of a song's file. Its gain is the server's normalization gain as it is, the change in
 * dB that brings the song to [JELLYFIN_NORMALIZED_LUFS], `null` when the server has none.
 */
internal fun JellyfinItem.toSongFormat(): SongFormat =
    SongFormat(
        songId = id,
        tag = JELLYFIN_FORMAT,
        mimetype = file?.container?.lowercase()?.let { "audio/$it" } ?: "audio/*",
        bitrate = file?.bitrate,
        length = file?.size,
        gain = normalizationGain,
    )

/** Builds the address of an item's picture from its id and the picture's tag. */
internal typealias PictureOf = (itemId: String, tag: String?, size: Int?) -> String?

private fun PictureOf.of(itemId: String?, tag: String?): Uri? =
    if (itemId == null || tag == null)
        null
    else
        invoke(itemId, tag, null)?.let { Uri.parse(it) }

/** A song has no picture of its own as a rule, its album's stands in. */
internal fun JellyfinItem.toRemoteSong(picture: PictureOf): RemoteSong {
    val cover = picture.of(id, primaryImageTag) ?: picture.of(albumId, albumImageTag)
    val song = Song(
        id = id,
        origin = Origin.JELLYFIN,
        name = name,
        thumbnail = cover,
        duration = duration,
        albumId = albumId,
        albumPosition = trackNumber,
    )
    val album = albumId?.let {
        Album(
            id = it,
            origin = Origin.JELLYFIN,
            name = albumName,
            thumbnail = picture.of(it, albumImageTag),
            year = year,
            artists = albumArtists.mapNotNull { artist -> artist.name }.ifEmpty { null },
        )
    }
    val credited = artists.map { Artist(it.id, Origin.JELLYFIN, it.name) }

    return RemoteSong(song, album, credited, null)
}

internal fun JellyfinItem.toAlbum(picture: PictureOf): Album =
    Album(
        id = id,
        origin = Origin.JELLYFIN,
        name = name,
        thumbnail = picture.of(id, primaryImageTag),
        year = year,
        artists = albumArtists.mapNotNull { it.name }.ifEmpty { null },
    )

internal fun JellyfinItem.toArtist(picture: PictureOf): Artist =
    Artist(
        id = id,
        origin = Origin.JELLYFIN,
        name = name,
        thumbnail = picture.of(id, primaryImageTag),
    )

internal fun JellyfinItem.toPlaylist(picture: PictureOf): UserPlaylist =
    UserPlaylist(
        origin = Origin.JELLYFIN,
        name = name.orEmpty(),
        thumbnail = picture.of(id, primaryImageTag),
        remoteId = id,
    )
