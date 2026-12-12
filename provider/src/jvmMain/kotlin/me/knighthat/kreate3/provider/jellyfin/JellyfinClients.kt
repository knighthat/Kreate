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

import kotlinx.serialization.json.Json
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicClients
import okhttp3.OkHttpClient

/**
 * The provider of the server of the active profile.
 *
 * @param base the app's client, this one derives its own from it
 * @param deviceName what the server lists the sign in as, like the phone's model
 * @param version the app's version
 */
fun jellyfinProvider(
    base: OkHttpClient,
    json: Json,
    deviceName: String,
    version: String,
): JellyfinProvider {
    val clients = OpenSubsonicClients(base, ProfileJellyfinSettings, source = "jellyfin")
    val client = JellyfinClient(clients::current, json, ProfileJellyfinSettings) {
        JellyfinDevice(deviceName, ProfileJellyfinSettings.deviceId(), version)
    }

    return JellyfinProvider(client, ProfileJellyfinSettings, clients::currentOkHttp)
}

/**
 * The settings of a server that is being signed in to before it is saved (the setup wizard): on,
 * at [url], nobody signed in. The rest, the proxy and the certificate, is the profile's.
 */
private class StagedJellyfinSettings(override val url: String) :
    JellyfinSettings by ProfileJellyfinSettings {

    override val enabled get() = true

    override suspend fun session(): JellyfinSession? = null
}

/**
 * The provider of the server at [url] while its sign in is not saved yet, see
 * [StagedJellyfinSettings]. Only asked to sign in.
 */
fun stagedJellyfinProvider(
    base: OkHttpClient,
    json: Json,
    url: String,
    deviceName: String,
    version: String,
): JellyfinProvider {
    val settings = StagedJellyfinSettings(url)
    val clients = OpenSubsonicClients(base, settings, source = "jellyfin")
    val client = JellyfinClient(clients::current, json, settings) {
        JellyfinDevice(deviceName, ProfileJellyfinSettings.deviceId(), version)
    }

    return JellyfinProvider(client, settings, clients::currentOkHttp)
}
