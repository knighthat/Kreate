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

package me.knighthat.kreate3.provider

import me.knighthat.kreate3.constant.ProxyType
import me.knighthat.kreate3.preferences.Preference
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secret
import me.knighthat.kreate3.preferences.Secrets

/**
 * The proxy the requests of a source go through, as the user set it up.
 */
sealed interface SourceProxy {

    /** Requests go out directly. */
    data object Off : SourceProxy

    /** The proxy is on but its host or port is missing, nothing may be sent. */
    data object Incomplete : SourceProxy

    /**
     * @param username empty for a proxy that needs no sign in
     */
    data class Ready(
        val type: ProxyType,
        val host: String,
        val port: Int,
        val username: String,
        val password: String,
    ) : SourceProxy {

        // The sign in stays out of logs
        override fun toString(): String = "Ready(type=$type, host=$host, port=$port)"
    }
}

/**
 * The proxy of a source set up by these settings, read now. While it is off, the source goes
 * through [networkProxy], so its own proxy overrides the app's.
 */
internal suspend fun sourceProxy(
    enabled: Preference<Boolean>,
    type: Secret,
    host: Secret,
    port: Secret,
    username: Secret,
    password: Secret,
): SourceProxy = proxyOf(enabled, type, host, port, username, password) ?: networkProxy()

/**
 * The proxy of the app now, see [Preferences.NETWORK_PROXY_ENABLED]: every request goes through
 * it, except those of a source with a proxy of its own.
 */
suspend fun networkProxy(): SourceProxy =
    proxyOf(
        Preferences.NETWORK_PROXY_ENABLED,
        Secrets.NETWORK_PROXY_TYPE,
        Secrets.NETWORK_PROXY_HOST,
        Secrets.NETWORK_PROXY_PORT,
        Secrets.NETWORK_PROXY_USERNAME,
        Secrets.NETWORK_PROXY_PASSWORD,
    ) ?: SourceProxy.Off

/** The proxy set up by these settings, `null` while it is off. */
private suspend fun proxyOf(
    enabled: Preference<Boolean>,
    type: Secret,
    host: Secret,
    port: Secret,
    username: Secret,
    password: Secret,
): SourceProxy? {
    if (!enabled.value) return null

    val address = host.current().trim()
    val number = port.current().toIntOrNull() ?: 0
    if (address.isEmpty() || number !in 1..65535) return SourceProxy.Incomplete
    return SourceProxy.Ready(
        ProxyType.of(type.current()),
        address,
        number,
        username.current(),
        password.current()
    )
}
