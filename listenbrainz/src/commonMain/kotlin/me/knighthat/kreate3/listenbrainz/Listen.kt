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

package me.knighthat.kreate3.listenbrainz

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.time.Duration
import kotlin.time.Instant

/** What the app calls itself to ListenBrainz. */
private const val CLIENT_NAME = "Kreate"

/**
 * One song someone listens or listened to.
 *
 * @property artist everyone credited, as one text
 * @property track title of the song
 * @property release title of its album, `null` when not known
 * @property duration length of the song, `null` when not known
 * @property listenedAt when playback of it started, `null` for the song playing now
 */
data class Listen(
    val artist: String,
    val track: String,
    val release: String? = null,
    val duration: Duration? = null,
    val listenedAt: Instant? = null,
) {

    companion object {

        /** ListenBrainz refuses listens from before this time, 2002-10-01. */
        val EARLIEST: Instant = Instant.fromEpochSeconds(1_033_430_400)
    }
}

/** What a submission is, [value] as the API names it. */
enum class ListenType(internal val value: String) {
    /** The song that just started, ListenBrainz keeps it only while it plays. */
    PLAYING_NOW("playing_now"),

    /** One song listened to. */
    SINGLE("single"),

    /** Songs listened to earlier, saved until they could be sent. */
    IMPORT("import"),
}

/** The listen as an entry of a submission's payload. */
internal fun Listen.toJson(type: ListenType, appVersion: String): JsonObject = buildJsonObject {
    // The song playing now must not carry a time
    if (type != ListenType.PLAYING_NOW)
        put("listened_at", requireNotNull(listenedAt) { "A listen needs its time" }.epochSeconds)
    putJsonObject("track_metadata") {
        put("artist_name", artist)
        put("track_name", track)
        release?.takeIf { it.isNotBlank() }?.let { put("release_name", it) }
        putJsonObject("additional_info") {
            put("media_player", CLIENT_NAME)
            put("submission_client", CLIENT_NAME)
            put("submission_client_version", appVersion)
            duration?.takeIf { it.isPositive() }?.let { put("duration_ms", it.inWholeMilliseconds) }
        }
    }
}
