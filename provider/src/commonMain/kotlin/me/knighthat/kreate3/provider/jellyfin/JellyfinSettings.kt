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

import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.provider.ServerConnection
import me.knighthat.kreate3.provider.opensubsonic.CertificatePin
import me.knighthat.kreate3.provider.sourceProxy
import kotlin.uuid.Uuid

/**
 * What a [JellyfinClient] needs to know, read at the time of each request so a change applies at
 * once.
 */
interface JellyfinSettings : ServerConnection {

    /** Nothing may contact the server while this is `false`, whatever else is set. */
    val enabled: Boolean

    /** Address of the server, with the base path it is served under, empty when not set. */
    val url: String

    /** The saved sign in, `null` when nobody is signed in. */
    suspend fun session(): JellyfinSession?
}

/**
 * The settings of the active profile.
 */
internal object ProfileJellyfinSettings : JellyfinSettings {

    override val enabled get() = Preferences.JELLYFIN_ENABLED.value
    override val url get() = Preferences.JELLYFIN_URL.value
    override val allowSelfSigned get() = Preferences.JELLYFIN_ALLOW_SELF_SIGNED.value

    override val pinnedCertificate: CertificatePin?
        get() {
            val host = Preferences.JELLYFIN_CERTIFICATE_HOST.value
            val fingerprint = Preferences.JELLYFIN_CERTIFICATE_SHA256.value
            return if (host.isEmpty() || fingerprint.isEmpty())
                null
            else
                CertificatePin(host, fingerprint)
        }

    override suspend fun session(): JellyfinSession? {
        val userId = Secrets.JELLYFIN_USER_ID.current()
        val token = Secrets.JELLYFIN_TOKEN.current()
        return if (userId.isEmpty() || token.isEmpty())
            null
        else
            JellyfinSession(userId, token)
    }

    override fun pin(pin: CertificatePin?) {
        Preferences.JELLYFIN_CERTIFICATE_HOST.update(pin?.host.orEmpty())
        Preferences.JELLYFIN_CERTIFICATE_SHA256.update(pin?.fingerprint.orEmpty())
    }

    override suspend fun proxy() = sourceProxy(
        Preferences.JELLYFIN_PROXY_ENABLED,
        Preferences.JELLYFIN_PROXY_TYPE,
        Preferences.JELLYFIN_PROXY_HOST,
        Preferences.JELLYFIN_PROXY_PORT,
        Secrets.JELLYFIN_PROXY_USERNAME,
        Secrets.JELLYFIN_PROXY_PASSWORD,
    )

    /** The device id of the profile, made and kept the first time it is asked for. */
    suspend fun deviceId(): String =
        Secrets.JELLYFIN_DEVICE_ID.current().ifEmpty {
            Uuid.random().toString().also { Secrets.JELLYFIN_DEVICE_ID.update(it) }
        }
}

/**
 * A sign in: the token the server gave and the user it is of. The password is not kept.
 */
data class JellyfinSession(val userId: String, val token: String) {

    /** Without the token, which must not end up in a log. */
    override fun toString() = "JellyfinSession(userId=$userId)"
}

/**
 * How the app presents itself, the server lists its sign ins by these.
 *
 * @property deviceId stays the same for one install: the server ends a device's older token when
 * it signs in again
 */
data class JellyfinDevice(val name: String, val deviceId: String, val version: String)
