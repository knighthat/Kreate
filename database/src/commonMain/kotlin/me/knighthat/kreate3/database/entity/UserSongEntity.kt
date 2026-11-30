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

package me.knighthat.kreate3.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import com.eygraber.uri.Uri
import kotlin.time.Instant

/**
 * What one user keeps about a [SongEntity]. [name], [artists], [thumbnail] and [albumPosition]
 * override the shared values.
 *
 * @property userId owner of this row
 * @property songId the [SongEntity] this row is about
 * @property name title preferred by the user, `null` to use the shared one
 * @property artists artist names preferred by the user, `null` to use the shared ones
 * @property thumbnail image preferred by the user, `null` to use the shared one
 * @property likedAt when the user liked the song, `null` if neither liked nor disliked; a dislike
 * is the time it was made, made negative
 * @property albumPosition where the user put the song in its album, lowest first, `null` to use
 * the shared position
 * @property downloadedAt when the user downloaded the song, `null` if they didn't. The file is
 * shared by every user who did, and kept while one of them does.
 * @property musicBrainzId the MusicBrainz recording the song was last identified as, `null` while
 * it never was
 * @property clipStartMs where the user has the song start playing, `null` for its beginning
 * @property clipEndMs where the user has the song stop playing, `null` for its end
 * @property createdAt when the row was first stored
 * @property updatedAt when the row was last changed
 */
@Entity(
    tableName = "user_song",
    primaryKeys = ["user_id", "song_id"],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["song_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("song_id"), Index("user_id", "liked_at"), Index("user_id", "downloaded_at")],
)
internal data class UserSongEntity(
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "song_id")
    val songId: String,
    val name: String? = null,
    val artists: List<String>? = null,
    val thumbnail: Uri? = null,
    @ColumnInfo(name = "liked_at")
    val likedAt: Instant? = null,
    @ColumnInfo(name = "album_position")
    val albumPosition: Int? = null,
    @ColumnInfo(name = "downloaded_at")
    val downloadedAt: Instant? = null,
    @ColumnInfo(name = "music_brainz_id")
    val musicBrainzId: String? = null,
    @ColumnInfo(name = "clip_start_ms")
    val clipStartMs: Long? = null,
    @ColumnInfo(name = "clip_end_ms")
    val clipEndMs: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Instant,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant,
)
