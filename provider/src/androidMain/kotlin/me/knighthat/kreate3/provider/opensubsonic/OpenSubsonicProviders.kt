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

import kotlinx.serialization.json.Json
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import okhttp3.OkHttpClient

/**
 * A provider for the server of the active profile.
 *
 * @param base the app's client, the provider derives its own from it, see [OpenSubsonicClients]
 */
fun OpenSubsonicProvider(base: OkHttpClient, json: Json): OpenSubsonicProvider {
    val clients = OpenSubsonicClients(base, ProfileOpenSubsonicSettings)
    return OpenSubsonicProvider(
        clients::current,
        json,
        ProfileOpenSubsonicSettings,
        streamClientOf = clients::currentOkHttp,
    )
}

/**
 * A provider for the server at [url] signed in with [auth] before they are saved, to check them
 * with [OpenSubsonicProvider.checkCredentials], see [StagedOpenSubsonicSettings].
 *
 * @param base the app's client, see the provider's main constructor
 * @param certificateHost the host of the self-signed certificate the user accepted
 * @param certificateFingerprint its SHA-256, empty while none was accepted
 */
fun stagedOpenSubsonicProvider(
    base: OkHttpClient,
    json: Json,
    url: String,
    auth: OpenSubsonicAuth,
    certificateHost: String = "",
    certificateFingerprint: String = "",
): OpenSubsonicProvider {
    val pin = if (certificateFingerprint.isEmpty())
        null
    else
        CertificatePin(certificateHost, certificateFingerprint)
    val settings = StagedOpenSubsonicSettings(url, auth, pin)
    val clients = OpenSubsonicClients(base, settings)
    return OpenSubsonicProvider(
        clients::current,
        json,
        settings,
        streamClientOf = clients::currentOkHttp
    )
}
