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

package me.knighthat.kreate3.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.size.Precision
import com.eygraber.uri.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.auto.cover
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Lyrics
import me.knighthat.kreate3.database.model.Song
import me.knighthat.kreate3.database.model.UserAlbum
import me.knighthat.kreate3.database.model.UserSong
import me.knighthat.kreate3.database.repository.AlbumRepository
import me.knighthat.kreate3.database.repository.SongRepository
import me.knighthat.kreate3.database.repository.UserAlbumRepository
import me.knighthat.kreate3.database.repository.UserArtistRepository
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.database.toFilePathOrNull
import me.knighthat.kreate3.download.DownloadedSongStore
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.lyrics.SyncedLyrics
import me.knighthat.kreate3.lyrics.parseLyrics
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.playback.QueuedSong
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.source.CoverFiles
import me.knighthat.kreate3.source.CoverKind
import me.knighthat.kreate3.source.LARGE_COVER
import okio.FileSystem
import java.io.ByteArrayOutputStream

/**
 * Gathers what the app has stored of a downloaded song, for the tags of its exported file.
 * Nothing is asked of its source; a value that isn't known is left out.
 */
class SongTagsReader(
    private val context: Context,
    private val songs: SongRepository,
    private val userSongs: UserSongRepository,
    private val albums: AlbumRepository,
    private val userAlbums: UserAlbumRepository,
    private val userArtists: UserArtistRepository,
    private val covers: CoverFiles,
    private val downloads: SongDownloads,
    private val downloaded: DownloadedSongStore,
) {

    /** @throws IllegalStateException when the song isn't stored */
    suspend fun of(queued: QueuedSong): SongTags = withContext(Dispatchers.Default) {
        val id = queued.id
        val song = songs.find(id).first() ?: error("$id isn't stored")
        val own = userSongs.own(id)
        val album = song.albumId?.let { albums.find(it).first() }
        val ownAlbum = song.albumId?.let { userAlbums.own(it) }
        val artists = songs.artistsOf(id).first().map { artist ->
            CreditedArtist(artist.name, userArtists.own(artist.id)?.name)
        }
        val stored = songTags(
            song = song,
            own = own,
            album = album,
            ownAlbum = ownAlbum,
            artists = artists,
            lyrics = lyricsOf(id)?.let { taggedLyrics(it) },
        )

        val picked = own?.thumbnail?.takeIf {
            val kind = covers.kindOf(it)
            kind == CoverKind.CUSTOM || kind == CoverKind.OTHER
        }
        val kept = downloads.item(SongDownloads.key(queued.origin, id))
            ?.let(downloaded::coverOf)
        SongTags(
            edits = stored.edits,
            known = stored.known,
            editedCover = picked?.let { picture(it) },
            knownCover = kept?.let { picture(it) },
        )
    }

    /**
     * The lyrics the lyrics page would show: the imported file's, else the ones of the source
     * the settings name, else any other that is stored.
     */
    private suspend fun lyricsOf(id: String): Lyrics? =
        (listOf(LyricsProvider.FILE, Preferences.LYRICS_SOURCE.value) + LyricsProvider.entries)
            .distinct()
            .firstNotNullOfOrNull { songs.lyricsOf(id, it).first() }

    /** The picture at [cover] in a format players read, `null` when it can't be loaded. */
    private suspend fun picture(cover: Uri): TagPicture? {
        val file = cover.toFilePathOrNull()
        val bytes = if (file == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                if (FileSystem.SYSTEM.exists(file))
                    FileSystem.SYSTEM.read(file) { readByteArray() }
                else
                    null
            }
        }
        // JPEG and PNG go in as they are
        if (bytes != null) imageType(bytes)?.let { return TagPicture(bytes, it) }

        val bitmap = if (bytes != null)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        else if (file == null)
            context.cover(cover, LARGE_COVER, Precision.INEXACT)
        else
            null
        if (bitmap == null) return null
        val jpeg = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, jpeg)
        return TagPicture(jpeg.toByteArray(), JPEG)
    }

    private fun imageType(bytes: ByteArray): String? = if (
        bytes.size > 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
    )
        JPEG
    else if (bytes.size > 3 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte())
        "image/png"
    else
        null

    private companion object {
        const val JPEG = "image/jpeg"

        /** Of a picture that had to be encoded again. */
        const val QUALITY = 90
    }
}

/**
 * An artist of a song.
 *
 * @property name as the source has it
 * @property ownName the name the user gave the artist, `null` when they didn't
 */
internal class CreditedArtist(val name: String?, val ownName: String?)

/**
 * The tags of the stored values of a song, without its cover: what the user changed goes to
 * [SongTags.edits], the source's values to [SongTags.known].
 *
 * @param artists the song's artists, in the order of their credit
 * @param lyrics as they go into the file
 */
internal fun songTags(
    song: Song,
    own: UserSong?,
    album: Album?,
    ownAlbum: UserAlbum?,
    artists: List<CreditedArtist>,
    lyrics: String?,
): SongTags {
    val edits = buildMap {
        put(TagKeys.TITLE, listOfNotNull(own?.name))
        // The song's own artists, else the artists renamed by the user among the credited ones
        put(
            TagKeys.ARTIST,
            credit(
                own?.artists
                    ?: if (artists.any { it.ownName != null })
                        artists.mapNotNull { it.ownName ?: it.name }
                    else
                        emptyList()
            ),
        )
        put(TagKeys.ALBUM, listOfNotNull(ownAlbum?.name))
        put(TagKeys.ALBUM_ARTIST, credit(ownAlbum?.artists.orEmpty()))
        put(
            TagKeys.TRACK_NUMBER,
            listOfNotNull(own?.albumPosition?.takeIf { it > 0 }?.toString()),
        )
    }
    val known = buildMap {
        put(TagKeys.TITLE, listOfNotNull(song.name))
        put(TagKeys.ARTIST, credit(artists.mapNotNull { it.name }))
        put(TagKeys.ALBUM, listOfNotNull(album?.name))
        put(TagKeys.ALBUM_ARTIST, credit(album?.artists.orEmpty()))
        put(
            TagKeys.TRACK_NUMBER,
            listOfNotNull(song.albumPosition?.takeIf { it > 0 }?.toString()),
        )
        put(TagKeys.DATE, listOfNotNull(album?.year?.takeIf { it > 0 }?.toString()))
        put(TagKeys.LYRICS, listOfNotNull(lyrics))
        put(TagKeys.MUSICBRAINZ_RECORDING, listOfNotNull(own?.musicBrainzId))
    }
    return SongTags(
        edits = edits.filterValues { it.isNotEmpty() },
        known = known.filterValues { it.isNotEmpty() },
    )
}

/**
 * [names] as the one value of a tag, `A, B`: of several values Android shows only one, the first
 * or the last by the kind of file. Empty without a name.
 */
private fun credit(names: List<String>): List<String> {
    val written = names.filter { it.isNotBlank() }
    return if (written.isEmpty())
        emptyList()
    else
        listOf(written.joinToString(", "))
}

/**
 * [lyrics] as a file keeps them: timed ones as LRC lines (most players know no other timing),
 * others as their text; `null` when they say nothing.
 */
internal suspend fun taggedLyrics(lyrics: Lyrics): String? {
    val content = parseLyrics(lyrics.lyrics)
    val text = if (content is SyncedLyrics)
        content.lines
            .filterNot { it.background }
            .joinToString("\n") { line ->
                line.start.toComponents { minutes, seconds, nanoseconds ->
                    val hundredths = nanoseconds / 10_000_000
                    "[${minutes.twoDigits()}:${seconds.twoDigits()}.${hundredths.twoDigits()}]" +
                            line.text.trim()
                }
            }
    else
        content.text
    return text.ifBlank { null }
}

private fun Number.twoDigits(): String = toString().padStart(2, '0')
