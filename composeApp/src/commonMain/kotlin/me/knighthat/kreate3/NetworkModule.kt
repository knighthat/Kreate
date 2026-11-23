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
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.preferences.Preferences
import org.koin.core.module.Module

/**
 * Networking shared by the whole app, made on the engine of the platform: OkHttp on Android, CIO
 * on the desktop. Timeouts and retries come from [Preferences] when the clients are built, so a
 * change applies from the next launch. [debug] is whether the app is a debug build, it decides how
 * much the log of requests says.
 *
 * - [Json]: the one configuration for reading and writing JSON, see [appJson].
 * - [HttpClient]: the app's client, with JSON bodies and retries on server errors, see
 *   [appDefaults].
 *
 * Android binds more, see its actual.
 */
expect fun networkModule(debug: Boolean): Module
