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

package me.knighthat.kreate3.database.repository

import com.eygraber.uri.Uri
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import me.knighthat.kreate3.database.dao.DislikedSongRow
import me.knighthat.kreate3.database.dao.DownloadedSongRow
import me.knighthat.kreate3.database.dao.PeriodPlayRow
import me.knighthat.kreate3.database.dao.PeriodSummaryRow
import me.knighthat.kreate3.database.dao.UserPlaylistRow
import me.knighthat.kreate3.database.entity.AlbumEntity
import me.knighthat.kreate3.database.entity.ArtistEntity
import me.knighthat.kreate3.database.entity.LyricsEntity
import me.knighthat.kreate3.database.entity.LyricsText
import me.knighthat.kreate3.database.entity.PersistentQueueEntity
import me.knighthat.kreate3.database.entity.PlaybackHistoryEntity
import me.knighthat.kreate3.database.entity.SearchHistoryEntity
import me.knighthat.kreate3.database.entity.SongEntity
import me.knighthat.kreate3.database.entity.SongFormatEntity
import me.knighthat.kreate3.database.entity.UserAlbumEntity
import me.knighthat.kreate3.database.entity.UserArtistEntity
import me.knighthat.kreate3.database.entity.UserEntity
import me.knighthat.kreate3.database.entity.UserPlaylistEntity
import me.knighthat.kreate3.database.entity.UserSongEntity
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Artist
import me.knighthat.kreate3.database.model.DislikedSong
import me.knighthat.kreate3.database.model.DownloadedSong
import me.knighthat.kreate3.database.model.Lyrics
import me.knighthat.kreate3.database.model.PeriodPlay
import me.knighthat.kreate3.database.model.PeriodSummary
import me.knighthat.kreate3.database.model.PlaybackHistory
import me.knighthat.kreate3.database.model.PlaylistCover
import me.knighthat.kreate3.database.model.QueuedSong
import me.knighthat.kreate3.database.model.SearchHistory
import me.knighthat.kreate3.database.model.Song
import me.knighthat.kreate3.database.model.SongFormat
import me.knighthat.kreate3.database.model.User
import me.knighthat.kreate3.database.model.UserAlbum
import me.knighthat.kreate3.database.model.UserAlbumView
import me.knighthat.kreate3.database.model.UserArtist
import me.knighthat.kreate3.database.model.UserArtistView
import me.knighthat.kreate3.database.model.UserPlaylist
import me.knighthat.kreate3.database.model.UserSong
import me.knighthat.kreate3.database.model.UserSongView
import me.knighthat.kreate3.database.view.UserAlbumViewEntity
import me.knighthat.kreate3.database.view.UserArtistViewEntity
import me.knighthat.kreate3.database.view.UserSongViewEntity
import me.knighthat.kreate3.model.Origin
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

// Models carry no timestamps and no user id. Repositories add them when writing,
// so `createdAt` and `updatedAt` are always set in one place.

internal fun UserEntity.toModel() = User(id, name, thumbnail, activeSince, lastSeen)

internal fun User.toEntity(createdAt: Instant, updatedAt: Instant) =
    UserEntity(id, name, thumbnail, activeSince, lastSeen, createdAt, updatedAt)

internal fun ArtistEntity.toModel() = Artist(id, origin, name, thumbnail)

internal fun Artist.toEntity(createdAt: Instant, updatedAt: Instant) =
    ArtistEntity(id, origin, name, thumbnail, createdAt, updatedAt)

internal fun AlbumEntity.toModel() =
    Album(id, origin, name, thumbnail, year, artists, url, isExplicit)

internal fun Album.toEntity(createdAt: Instant, updatedAt: Instant) =
    AlbumEntity(id, origin, name, thumbnail, year, artists, url, isExplicit, createdAt, updatedAt)

internal fun SongEntity.toModel() =
    Song(
        id,
        origin,
        name,
        thumbnail,
        duration,
        isExplicit,
        albumId,
        albumPosition,
        unavailableSince
    )

internal fun Song.toEntity(createdAt: Instant, updatedAt: Instant) =
    SongEntity(
        id,
        origin,
        name,
        thumbnail,
        duration,
        isExplicit,
        albumId,
        albumPosition,
        unavailableSince,
        createdAt,
        updatedAt
    )

internal fun UserArtistEntity.toModel() = UserArtist(artistId, name, thumbnail, followSince)

internal fun UserArtist.toEntity(userId: String, createdAt: Instant, updatedAt: Instant) =
    UserArtistEntity(userId, artistId, name, thumbnail, followSince, createdAt, updatedAt)

internal fun UserAlbumEntity.toModel() = UserAlbum(albumId, name, thumbnail, artists, bookmarkedAt)

internal fun UserAlbum.toEntity(userId: String, createdAt: Instant, updatedAt: Instant) =
    UserAlbumEntity(userId, albumId, name, thumbnail, artists, bookmarkedAt, createdAt, updatedAt)

internal fun UserSongEntity.toModel() =
    UserSong(
        songId,
        name,
        artists,
        thumbnail,
        likedAt,
        albumPosition,
        downloadedAt,
        musicBrainzId,
        clipStartMs?.milliseconds,
        clipEndMs?.milliseconds,
    )

internal fun UserSong.toEntity(userId: String, createdAt: Instant, updatedAt: Instant) =
    UserSongEntity(
        userId,
        songId,
        name,
        artists,
        thumbnail,
        likedAt,
        albumPosition,
        downloadedAt,
        musicBrainzId,
        clipStart?.inWholeMilliseconds,
        clipEnd?.inWholeMilliseconds,
        createdAt,
        updatedAt
    )

internal fun UserPlaylistEntity.toModel() =
    UserPlaylist(playlistId, origin, name, thumbnail, isMonthly, remoteId, isPinned)

internal fun UserPlaylistRow.toModel() = playlist.toModel().copy(covers = parseCovers(covers))

/** The covers of [UserPlaylistRow.covers], none when the JSON can't be read. */
private fun parseCovers(json: String?): List<PlaylistCover> =
    json?.let {
        runCatching {
            Json.parseToJsonElement(it).jsonArray.map { cover ->
                val [songId, origin, thumbnail] = cover.jsonArray.map { value ->
                    value.jsonPrimitive.content
                }
                PlaylistCover(songId, Origin.valueOf(origin), Uri.parse(thumbnail))
            }
        }.getOrNull()
    }.orEmpty()

internal fun UserPlaylist.toEntity(userId: String, createdAt: Instant, updatedAt: Instant) =
    UserPlaylistEntity(
        id,
        userId,
        origin,
        name,
        thumbnail,
        isMonthly,
        createdAt,
        updatedAt,
        remoteId,
        isPinned,
    )

internal fun SongFormatEntity.toModel() = SongFormat(songId, tag, mimetype, bitrate, length, gain)

internal fun SongFormat.toEntity(createdAt: Instant, updatedAt: Instant) =
    SongFormatEntity(songId, tag, mimetype, bitrate, length, gain, createdAt, updatedAt)

internal fun LyricsEntity.toModel() = Lyrics(songId, lyrics.value, sync, source, credit)

internal fun Lyrics.toEntity(createdAt: Instant, updatedAt: Instant) =
    LyricsEntity(songId, source, LyricsText(lyrics), sync, credit, createdAt, updatedAt)

internal fun SearchHistoryEntity.toModel() = SearchHistory(query, lastUsed)

internal fun PlaybackHistoryEntity.toModel() = PlaybackHistory(id, songId, timeSpent, createdAt)

internal fun PersistentQueueEntity.toModel() = QueuedSong(songId, position)

internal fun UserSongViewEntity.toModel() = UserSongView(
    songId, origin, name, artists.orEmpty(), artistIds.orEmpty(), thumbnail, duration,
    isExplicit, albumId, albumName, albumPosition, unavailableSince, likedAt,
)

internal fun UserAlbumViewEntity.toModel() = UserAlbumView(
    albumId,
    origin,
    name,
    artists.orEmpty(),
    thumbnail,
    year,
    url,
    isExplicit,
    songCount,
    bookmarkedAt,
)

internal fun UserArtistViewEntity.toModel() = UserArtistView(
    artistId, origin, name, thumbnail, songCount, followSince,
)

internal fun PeriodPlayRow.toModel() = PeriodPlay(
    period = period,
    id = playId,
    song = song.toModel(),
    playedAt = Instant.fromEpochMilliseconds(playedAt),
)

internal fun DislikedSongRow.toModel() =
    DislikedSong(song.toModel(), Instant.fromEpochMilliseconds(dislikedAt))

internal fun DownloadedSongRow.toModel() =
    DownloadedSong(song.toModel(), Instant.fromEpochMilliseconds(downloadedAt))

internal fun PeriodSummaryRow.toModel() = PeriodSummary(period, plays, songs, timeSpent.seconds)
