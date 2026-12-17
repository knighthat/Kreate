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

package me.knighthat.kreate3.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import me.knighthat.kreate3.lyrics.LrcLibSource.Companion.APP_ID
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import okio.IOException
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * [LRCLIB](https://lrclib.net), a free database of lyrics anyone can add to: plain or timed per
 * line, as LRC. A few are timed per word, as enhanced LRC.
 */
class LrcLibSource(
    private val client: HttpClient,
    private val json: Json,
    appVersion: String,
) : LyricsSource {

    override val provider: LyricsProvider = LyricsProvider.LRCLIB

    /** LRCLIB asks clients to name themselves, with a version and a link. */
    private val userAgent = "Kreate/$appVersion ( https://github.com/knighthat/Kreate )"

    /** Set once LRCLIB refuses [APP_ID], so later requests don't ask twice. */
    @Volatile
    private var appIdRejected = false

    override suspend fun find(query: LyricsQuery): FoundLyrics? = withContext(Dispatchers.Default) {
        var response = search(query)

        // A registered app gets more requests, an unknown ID must not cost the lyrics
        if (response.status == HttpStatusCode.Unauthorized && !appIdRejected) {
            appIdRejected = true
            response = search(query)
        }
        if (response.status == HttpStatusCode.TooManyRequests) {
            val wait = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.seconds
                ?: DEFAULT_RETRY_AFTER
            if (wait > MAX_RETRY_WAIT)
                throw IOException("LRCLIB asks to wait $wait")

            // LRCLIB asks for some jitter on top of the wait
            delay(wait + wait * Random.nextDouble(0.0, JITTER))
            response = search(query)
        }
        if (!response.status.isSuccess())
            throw IOException("LRCLIB answered ${response.status}")

        json.parseToJsonElement(response.bodyAsText()).jsonArray
            .map { it.jsonObject }
            .filter { it.lasts(query.duration) }
            // The most finely timed, the first one LRCLIB ranks among equals
            .mapNotNull { it.toFound() }
            .maxByOrNull { it.sync }
    }

    private suspend fun search(query: LyricsQuery): HttpResponse =
        client.get("$BASE_URL/api/search") {
            header(HttpHeaders.UserAgent, userAgent)
            if (!appIdRejected) header(APP_ID_HEADER, APP_ID)
            parameter("track_name", query.title)
            query.artists.firstOrNull()?.let { parameter("artist_name", it) }
            query.album?.let { parameter("album_name", it) }
        }

    /** Whether the entry is the same length as the song, give or take what LRCLIB allows. */
    private fun JsonObject.lasts(duration: Duration?): Boolean {
        val entry = this["duration"]?.jsonPrimitive?.doubleOrNull ?: return true
        return duration == null || (entry.seconds - duration).absoluteValue <= DURATION_TOLERANCE
    }

    /** @return `null` for an instrumental or an entry without lyrics */
    private fun JsonObject.toFound(): FoundLyrics? {
        if (this["instrumental"]?.jsonPrimitive?.booleanOrNull == true) return null

        // Word timing is in `lyricsfile` (what `hasWordSync` says); `syncedLyrics` has lines only
        string("lyricsfile")?.let(::lyricsfileToLrc)?.let {
            return FoundLyrics(it, LyricsSync.WORD, provider)
        }

        val synced = string("syncedLyrics")
        if (synced != null) {
            val sync = if (WORD_TIME.containsMatchIn(synced)) LyricsSync.WORD else LyricsSync.LINE
            return FoundLyrics(synced, sync, provider)
        }
        return string("plainLyrics")?.let { FoundLyrics(it, LyricsSync.NONE, provider) }
    }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

    companion object {
        private const val BASE_URL = "https://lrclib.net"
        private const val APP_ID_HEADER = "Lrclib-App-Id"

        /** Names the app to LRCLIB for higher rate limits, public by design. */
        private const val APP_ID = "6hvoJPKorp1lt_ginNl0i-1Jm19vJ7Q0Yqc_VZIuJGQ"
        private val DURATION_TOLERANCE = 2.seconds

        /** Used when a 429 says nothing about how long to wait. */
        private val DEFAULT_RETRY_AFTER = 1.seconds

        /** A longer wait isn't worth holding the lyrics page for, the next source is asked. */
        private val MAX_RETRY_WAIT = 5.seconds

        /** Up to 30% of the wait, as LRCLIB asks. */
        private const val JITTER = 0.3

        /** The time of a word in enhanced LRC, like `<01:02.34>`. */
        private val WORD_TIME = Regex("""<\d+:\d+(\.\d+)?>""")
    }
}
