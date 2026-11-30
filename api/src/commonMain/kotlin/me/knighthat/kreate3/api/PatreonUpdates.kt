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

package me.knighthat.kreate3.api

import co.touchlab.kermit.Logger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okio.IOException

private const val TAG = "PatreonUpdates"

/**
 * A release of the app.
 *
 * @property tag its version, like `v3.1.0`
 * @property notes the release's description, Markdown
 * @property files the names of its APKs, not every architecture has to be there
 * @property downloadUrl the signed link of its files, good for 10 minutes, see [linkTo]
 */
class PatreonRelease(
    val tag: String,
    val notes: String,
    val files: List<String>,
    private val downloadUrl: String,
) {

    /** Where [file], one of [files], is downloaded from. Sent without the token. */
    fun linkTo(file: String): String =
        URLBuilder(downloadUrl).apply { parameters.append("name", file) }.buildString()

    override fun toString(): String = "PatreonRelease($tag, files=$files)"
}

/**
 * The app's updates, which the API gives paying patrons. It's on the same host as the files.
 */
class PatreonUpdates(
    private val http: HttpClient,
    private val filesUrl: String = FILES_URL,
) {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * The newest release [channel] takes, `null` when there is none yet.
     *
     * @param channel `stable` (stable releases only), `beta` (betas too) or `alpha` (every one)
     * @throws PatreonTokenRefusedException when [token] expired: refresh, then ask again
     * @throws PatreonTierException when the user isn't a paying patron
     * @throws IOException when the API can't be reached or fails
     */
    suspend fun latest(token: String, channel: String): PatreonRelease? {
        if (filesUrl.isEmpty()) throw ApiUnavailableException()

        val response = http.get("$filesUrl/api/latest") {
            parameter("channel", channel)
            header(HttpHeaders.Authorization, "Bearer $token")
        }
        val body = response.bodyAsText()
        return withContext(Dispatchers.Default) {
            val answer = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
            val error = answer?.text("error")
            when {
                response.status == HttpStatusCode.OK ->
                    releaseOf(answer) ?: throw IOException("The API's answer has no release")

                response.status == HttpStatusCode.NotFound && error == "no_release" -> null

                else -> {
                    Logger.w(tag = TAG) { "The updates API answered ${response.status} $error" }
                    throw when {
                        response.status == HttpStatusCode.Unauthorized ->
                            PatreonTokenRefusedException(error)

                        error == "tier_too_low" -> PatreonTierException(
                            patronStatusOf(answer.text("patronStatus")),
                            answer.text("message"),
                        )

                        else -> ApiException(response.status.value, error)
                    }
                }
            }
        }
    }

    private fun releaseOf(answer: JsonObject?): PatreonRelease? {
        val tag = answer?.text("tag")?.ifEmpty { null } ?: return null
        val link = (answer["download"] as? JsonObject)?.text("url")?.ifEmpty { null } ?: return null
        return PatreonRelease(
            tag,
            answer.text("notes").orEmpty(),
            answer.texts("files").toList(),
            link
        )
    }
}
