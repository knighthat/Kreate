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

package me.knighthat.kreate3

import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** The one configuration for reading and writing JSON, bound by [networkModule]. */
fun appJson(): Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

/**
 * What every client of the app has whatever its engine: JSON bodies through [json] and [maxRetries]
 * retries on server errors with a growing delay.
 */
fun HttpClientConfig<*>.appDefaults(json: Json, maxRetries: Int) {
    install(ContentNegotiation) { json(json) }

    install(HttpRequestRetry) {
        retryOnServerErrors(maxRetries)
        exponentialDelay()
    }
}
