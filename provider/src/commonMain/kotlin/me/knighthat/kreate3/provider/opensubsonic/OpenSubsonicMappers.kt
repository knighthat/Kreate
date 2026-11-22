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

package me.knighthat.kreate3.provider.opensubsonic

import co.touchlab.kermit.Logger
import com.eygraber.uri.Uri
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import me.knighthat.kreate3.database.model.Album
import me.knighthat.kreate3.database.model.Artist
import me.knighthat.kreate3.database.model.ReleaseType
import me.knighthat.kreate3.database.model.Song
import me.knighthat.kreate3.database.model.SongFormat
import me.knighthat.kreate3.database.model.UserPlaylist
import me.knighthat.kreate3.database.repository.RemoteItem
import me.knighthat.kreate3.database.repository.RemoteSong
import me.knighthat.kreate3.model.Origin
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/*
 * Turns the items of the OpenSubsonic API into the models of the database. Ids are the server's,
 * and covers become addresses made by `cover`, see OpenSubsonicProvider.
 */

internal fun JsonObject.array(name: String): JsonArray? = get(name) as? JsonArray

private fun JsonObject.string(name: String): String? = get(name)?.jsonPrimitive?.contentOrNull

/** Line breaks of HTML: `<br>` and the end of a paragraph. */
private val HTML_BREAK = Regex("""(?i)<br\s*/?>|</p>""")
private val HTML_TAG = Regex("""<[^>]*>""")

private const val TAG = "OpenSubsonicMappers"

/** A character by its number: `&#39;` or `&#x27;`. */
private val HTML_NUMBER = Regex("""&#([xX]?)([0-9a-fA-F]+);""")
private val BLANK_LINES = Regex("""\n{3,}""")

/**
 * Most times the entities of a text are decoded again, for text escaped over and over on its way
 * (Last.fm's biographies come as `&amp;amp;amp;quot;`), so a broken one can't loop for long.
 */
private const val ENTITY_PASSES = 8

/** [text] with its entities decoded once: numbered ones and the common named ones. */
private fun decodeEntities(text: String): String =
    text.replace(HTML_NUMBER) { match ->
        val (hex, digits) = match.destructured
        digits.toIntOrNull(if (hex.isEmpty()) 10 else 16)
            ?.takeIf(Character::isValidCodePoint)
            ?.let { String(Character.toChars(it)) }
            ?: match.value
    }
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        // Last, so one pass decodes one level of escaping
        .replace("&amp;", "&")

/**
 * The plain text of [html], like the notes Last.fm gives a server: tags dropped, a new line for
 * `<br>` and each paragraph, the entities decoded, again and again while the text was escaped
 * more than once. A link keeps its text, like "Read more on Last.fm", which credits the text.
 *
 * @return `null` when nothing but blanks is left
 */
internal fun htmlToText(html: String): String? {
    var text = html.replace(HTML_BREAK, "\n").replace(HTML_TAG, "")
    for (pass in 1..ENTITY_PASSES) {
        val decoded = decodeEntities(text)
        if (decoded == text) break
        text = decoded
    }
    return text.lines()
        .joinToString("\n") { it.trim() }
        .replace(BLANK_LINES, "\n\n")
        .trim()
        .ifEmpty { null }
}

/** When the item was starred, `null` when it isn't or the date can't be read. */
/** The item's id, `null` (logged) when the server sent none: the item is then left out. */
private fun JsonObject.idOrSkip(kind: String): String? =
    string("id")
        ?: null.also { Logger.w(tag = TAG) { "Left out a $kind the server sent without an id" } }

private fun JsonObject.starred(): Instant? =
    string("starred")?.let { runCatching { Instant.parse(it) }.getOrNull() }

internal fun JsonObject.toAlbum(cover: (String) -> Uri?): RemoteItem<Album>? {
    val id = idOrSkip("album") ?: return null
    // OpenSubsonic lists every artist, Subsonic only has one name
    val artists = array("artists")?.mapNotNull { it.jsonObject.string("name") }?.ifEmpty { null }
        ?: listOfNotNull(string("artist"))

    val album = Album(
        id = id,
        origin = Origin.OPEN_SUBSONIC,
        name = string("name") ?: string("title"),
        thumbnail = string("coverArt")?.let(cover),
        year = get("year")?.jsonPrimitive?.intOrNull?.takeIf { it > 0 },
        artists = artists.ifEmpty { null },
        isExplicit = explicit(),
        releaseType = releaseType(),
    )
    return RemoteItem(album, starred())
}

/**
 * A song, `Child` in the API. Its album and artists only carry what the song knows about them.
 */
internal fun JsonObject.toSong(cover: (String) -> Uri?): RemoteSong? {
    val id = idOrSkip("song") ?: return null
    val artists = array("artists")
        ?.mapNotNull { it.jsonObject.toArtistOrNull() }
        ?.ifEmpty { null }
        ?: listOfNotNull(string("artistId")?.let {
            Artist(
                it,
                Origin.OPEN_SUBSONIC,
                string("artist")
            )
        })
    val albumId = string("albumId")

    val song = Song(
        id = id,
        origin = Origin.OPEN_SUBSONIC,
        name = string("title"),
        thumbnail = string("coverArt")?.let(cover),
        duration = get("duration")?.jsonPrimitive?.intOrNull?.seconds,
        isExplicit = explicit(),
        albumId = albumId,
        albumPosition = get("track")?.jsonPrimitive?.intOrNull?.takeIf { it > 0 },
    )
    val album = albumId?.let {
        Album(
            id = it,
            origin = Origin.OPEN_SUBSONIC,
            name = string("album"),
            thumbnail = string("coverArt")?.let(cover),
            year = get("year")?.jsonPrimitive?.intOrNull?.takeIf { year -> year > 0 },
            artists = listOfNotNull(
                string("displayAlbumArtist") ?: string("artist")
            ).ifEmpty { null },
        )
    }
    return RemoteSong(song, album, artists, starred())
}

/**
 * The format of the song's file, `Child` in the API, tagged with the name of the origin: a song
 * of the server is one file. Its gain is the server's ReplayGain of the track as given, or of the
 * album when the track has none: the change in dB that brings the song to the loudness the files
 * were tagged against (`-7` for a song 7 dB louder), which only the user knows, so it is applied
 * when the song plays. `null` when the file has no ReplayGain tags or the server is plain
 * Subsonic.
 */
internal fun JsonObject.toSongFormat(): SongFormat? {
    val songId = idOrSkip("song format") ?: return null
    val replayGain = get("replayGain") as? JsonObject
    val adjustment = (replayGain?.number("trackGain") ?: replayGain?.number("albumGain"))
    return SongFormat(
        songId = songId,
        tag = RAW_FORMAT,
        mimetype = string("contentType") ?: "audio/*",
        // In kbps
        bitrate = get("bitRate")?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }?.times(1000),
        length = get("size")?.jsonPrimitive?.longOrNull?.takeIf { it > 0 },
        gain = adjustment?.toFloat(),
    )
}

private fun JsonObject.number(name: String): Double? = get(name)?.jsonPrimitive?.doubleOrNull

/**
 * The format a `transcodeStream` of a transcode decision describes, tagged `{codec}-{kbps}` like
 * `opus-96`, its media type the container's with the codec. It has no gain, the song's is on its
 * [RAW_FORMAT].
 *
 * @return `null` without a codec or a bitrate
 */
internal fun JsonObject.toTranscodedFormat(songId: String): SongFormat? {
    val codec = string("codec")?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
    val bitrate = get("audioBitrate")?.jsonPrimitive?.intOrNull?.takeIf { it > 0 } ?: return null
    val container = string("container")?.lowercase()?.takeIf { it.isNotBlank() } ?: codec
    val type = when (container) {
        "mp3" -> "audio/mpeg"
        "m4a", "mp4" -> "audio/mp4"
        else -> "audio/$container"
    }
    return SongFormat(
        songId = songId,
        tag = transcodedTag(codec, (bitrate + 500) / 1000),
        mimetype = "$type; codecs=\"$codec\"",
        bitrate = bitrate,
    )
}

/** An artist as other items credit it, `null` without an id. */
private fun JsonObject.toArtistOrNull(): Artist? =
    string("id")?.let { Artist(it, Origin.OPEN_SUBSONIC, string("name")) }

/**
 * The kind of release from `releaseTypes` (OpenSubsonic, the MusicBrainz types a server reads from
 * the file tags). A single or an EP wins over the other types it carries, an album that is also a
 * compilation or live stays an album. `null` without the field or with none of the three.
 */
private fun JsonObject.releaseType(): ReleaseType? {
    val types = array("releaseTypes")
        ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.lowercase() }
        ?: return null
    return when {
        "single" in types -> ReleaseType.SINGLE
        "ep" in types -> ReleaseType.EP
        "album" in types -> ReleaseType.ALBUM
        else -> null
    }
}

private fun JsonObject.explicit(): Boolean? = when (string("explicitStatus")) {
    "explicit" -> true
    "clean" -> false
    else -> null
}

internal fun JsonObject.toArtist(cover: (String) -> Uri?): RemoteItem<Artist>? {
    val artist = Artist(
        id = idOrSkip("artist") ?: return null,
        origin = Origin.OPEN_SUBSONIC,
        name = string("name"),
        thumbnail = string("coverArt")?.let(cover),
    )
    return RemoteItem(artist, starred())
}

internal fun JsonObject.toPlaylist(cover: (String) -> Uri?): UserPlaylist? =
    UserPlaylist(
        origin = Origin.OPEN_SUBSONIC,
        // A playlist always has a name, the server may still send none
        name = string("name").orEmpty(),
        thumbnail = string("coverArt")?.let(cover),
        remoteId = idOrSkip("playlist") ?: return null,
    )
