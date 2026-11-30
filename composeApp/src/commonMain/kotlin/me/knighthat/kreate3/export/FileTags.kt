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

/**
 * The names the tags of an exported song go by, the same for every kind of file. Loudness and
 * the source's address aren't among them: an export never adds or changes those.
 */
object TagKeys {
    const val TITLE = "TITLE"
    const val ARTIST = "ARTIST"
    const val ALBUM = "ALBUM"
    const val ALBUM_ARTIST = "ALBUMARTIST"
    const val TRACK_NUMBER = "TRACKNUMBER"
    const val DATE = "DATE"
    const val LYRICS = "LYRICS"

    /** The MusicBrainz recording, called a track in tags. */
    const val MUSICBRAINZ_RECORDING = "MUSICBRAINZ_TRACKID"
}

/**
 * A picture inside a file.
 *
 * @property type what it shows, like [FRONT_COVER]; some files don't say, then it is empty
 */
class TagPicture(
    val data: ByteArray,
    val mimeType: String,
    val type: String = FRONT_COVER,
    val description: String = "",
) {

    companion object {
        const val FRONT_COVER = "Front Cover"
    }
}

/** The tags of a file, a tag can hold several values, like one for each artist. */
data class FileTags(
    val properties: Map<String, List<String>> = emptyMap(),
    val pictures: List<TagPicture> = emptyList(),
)

/**
 * What the app knows of a song, to write into its file.
 *
 * @property edits tags of values the user changed, they replace what the file has
 * @property known tags of the source's values, they only go where the file has none
 * @property editedCover the cover the user picked, it replaces the file's
 * @property knownCover the source's cover, only for a file without any picture
 */
class SongTags(
    val edits: Map<String, List<String>> = emptyMap(),
    val known: Map<String, List<String>> = emptyMap(),
    val editedCover: TagPicture? = null,
    val knownCover: TagPicture? = null,
)

/** Pictures an edited cover takes the place of, other ones, like a back cover, stay. */
private val REPLACED_PICTURES = setOf(TagPicture.FRONT_COVER, "Other", "")

/**
 * These tags with [song]'s added: its [SongTags.edits] replace the file's, anything else the
 * file already says stays as it is. [FileTags.pictures] is the same list when no picture changes.
 */
fun FileTags.with(song: SongTags): FileTags {
    val merged = LinkedHashMap(properties)
    song.known.forEach { (key, values) ->
        val written = values.filter { it.isNotBlank() }
        if (written.isNotEmpty() && merged[key].orEmpty().all { it.isBlank() })
            merged[key] = written
    }
    song.edits.forEach { (key, values) ->
        val written = values.filter { it.isNotBlank() }
        if (written.isNotEmpty()) merged[key] = written
    }

    val edited = song.editedCover
    val known = song.knownCover
    val covers = if (edited != null)
        listOf(edited) + pictures.filterNot { it.type in REPLACED_PICTURES }
    else if (pictures.isEmpty() && known != null)
        listOf(known)
    else
        pictures

    return FileTags(merged, covers)
}
