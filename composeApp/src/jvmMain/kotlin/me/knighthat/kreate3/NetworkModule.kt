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

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.preferences.Preferences
import org.koin.core.module.Module
import org.koin.dsl.module

private const val MILLIS_PER_SECOND = 1_000L

/**
 * The desktop's [HttpClient] runs on CIO, with the connect and read timeouts of [Preferences]. It
 * has no proxy and no request log yet, and the sources keep the OkHttp network of `:provider`.
 */
actual fun networkModule(debug: Boolean): Module = module {
    single { appJson() }

    single {
        val json = get<Json>()
        HttpClient(CIO) {
            engine {
                endpoint.connectTimeout =
                    Preferences.NETWORK_CONNECT_TIMEOUT.value * MILLIS_PER_SECOND
                endpoint.socketTimeout = Preferences.NETWORK_READ_TIMEOUT.value * MILLIS_PER_SECOND
            }

            appDefaults(json, Preferences.NETWORK_MAX_RETRIES.value)
        }
    }
}
