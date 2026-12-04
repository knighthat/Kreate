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

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds

/** A tick of the API is 100 ns. */
private const val TICKS_PER_MICROSECOND = 10

/** Who another item credits. */
data class JellyfinCredit(val id: String, val name: String?)

/** The file of a song, as far as the server tells. */
data class JellyfinFile(
    val container: String?,
    /** In bits per second. */
    val bitrate: Int?,
    /** In bytes. */
    val size: Long?,
)

/**
 * A song, album or artist, `BaseItemDto` in the API, with only what the app reads.
 *
 * @property primaryImageTag version of the item's own picture, `null` when it has none
 * @property albumImageTag version of the picture of a song's album
 * @property normalizationGain change in dB the server suggests for the song
 */
data class JellyfinItem(
    val id: String,
    val type: String?,
    val name: String?,
    val duration: Duration?,
    val trackNumber: Int?,
    val year: Int?,
    val albumId: String?,
    val albumName: String?,
    val artists: List<JellyfinCredit>,
    val albumArtists: List<JellyfinCredit>,
    val primaryImageTag: String?,
    val albumImageTag: String?,
    val isFavorite: Boolean,
    val normalizationGain: Float?,
    val file: JellyfinFile?,
)

/** One page of a list, [total] counts every page's items. */
data class JellyfinPage(val items: List<JellyfinItem>, val total: Int)

private fun JsonElement?.primitive() = this as? JsonPrimitive

private fun JsonObject.string(name: String) = get(name).primitive()?.contentOrNull

private fun JsonObject.credits(name: String): List<JellyfinCredit> =
    (get(name) as? JsonArray).orEmpty().mapNotNull {
        val credit = it as? JsonObject ?: return@mapNotNull null
        JellyfinCredit(credit.string("Id") ?: return@mapNotNull null, credit.string("Name"))
    }

/** `null` without an id, the item can't be used then. */
internal fun JsonObject.toJellyfinItem(): JellyfinItem? {
    val source = (get("MediaSources") as? JsonArray)?.firstOrNull() as? JsonObject

    return JellyfinItem(
        id = string("Id") ?: return null,
        type = string("Type"),
        name = string("Name"),
        duration = get("RunTimeTicks").primitive()?.longOrNull
            ?.takeIf { it > 0 }
            ?.let { (it / TICKS_PER_MICROSECOND).microseconds },
        trackNumber = get("IndexNumber").primitive()?.intOrNull?.takeIf { it > 0 },
        year = get("ProductionYear").primitive()?.intOrNull?.takeIf { it > 0 },
        albumId = string("AlbumId"),
        albumName = string("Album"),
        artists = credits("ArtistItems"),
        albumArtists = credits("AlbumArtists"),
        primaryImageTag = (get("ImageTags") as? JsonObject)?.string("Primary"),
        albumImageTag = string("AlbumPrimaryImageTag"),
        isFavorite = (get("UserData") as? JsonObject)
            ?.get("IsFavorite").primitive()?.booleanOrNull == true,
        normalizationGain = get("NormalizationGain").primitive()?.doubleOrNull?.toFloat(),
        file = source?.let {
            JellyfinFile(
                container = it.string("Container"),
                bitrate = it["Bitrate"].primitive()?.intOrNull?.takeIf { rate -> rate > 0 },
                size = it["Size"].primitive()?.longOrNull?.takeIf { size -> size > 0 },
            )
        },
    )
}
