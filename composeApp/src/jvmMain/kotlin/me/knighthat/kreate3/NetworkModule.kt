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
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.ProxyBuilder
import io.ktor.client.engine.cio.CIO
import io.ktor.client.engine.cio.CIOEngineConfig
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.logging.Logging
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.constant.ProxyType
import me.knighthat.kreate3.logging.appLogging
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.SourceProxy
import me.knighthat.kreate3.provider.networkProxy
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.IOException

private const val MILLIS_PER_SECOND = 1_000L

/**
 * The desktop's [HttpClient] runs on CIO, with the connect and read timeouts of [Preferences], the
 * log of each request, see [appLogging], and the app's proxy, see [proxy]. The sources keep the
 * OkHttp network of `:provider`.
 *
 * The proxy is read when the client is made, so a change applies from the next launch.
 */
actual fun networkModule(debug: Boolean): Module = module {
    single { appJson() }

    single {
        val json = get<Json>()
        val proxy = runBlocking { networkProxy() }
        HttpClient(CIO) {
            engine {
                endpoint.connectTimeout =
                    Preferences.NETWORK_CONNECT_TIMEOUT.value * MILLIS_PER_SECOND
                endpoint.socketTimeout = Preferences.NETWORK_READ_TIMEOUT.value * MILLIS_PER_SECOND
            }

            appDefaults(json, Preferences.NETWORK_MAX_RETRIES.value)

            // Debug builds log headers too, release builds only the address and the status. Never
            // a body or a header that identifies the user, see appLogging
            install(Logging) { appLogging(debug) }

            proxy(proxy)
        }
    }
}

/**
 * Sends the requests of the client through [proxy], like the Android client does. A proxy CIO
 * can't use blocks every request as a network error, before anything is sent, it never lets them
 * go out directly:
 *
 * - [SourceProxy.Incomplete]: it is on but has no host or port.
 * - A SOCKS proxy: CIO has no SOCKS.
 * - An HTTP proxy with a sign in: CIO can only send `Proxy-Authorization` as a header of the
 *   request, which the server at the end would read too, so the sign in would leak.
 */
private fun HttpClientConfig<CIOEngineConfig>.proxy(proxy: SourceProxy) {
    when (proxy) {
        SourceProxy.Off -> {}

        SourceProxy.Incomplete -> blockRequests("The proxy isn't set up")

        is SourceProxy.Ready -> when {
            proxy.type == ProxyType.SOCKS ->
                blockRequests("SOCKS proxies aren't supported on the desktop yet")

            proxy.username.isNotEmpty() ->
                blockRequests("Proxies with a sign in aren't supported on the desktop yet")

            else -> engine {
                this.proxy = ProxyBuilder.http(
                    URLBuilder(
                        protocol = URLProtocol.HTTP,
                        host = proxy.host,
                        port = proxy.port
                    ).build()
                )
            }
        }
    }
}

/** Fails every request of the client with [reason]. */
private fun HttpClientConfig<*>.blockRequests(reason: String) {
    install(createClientPlugin("BlockRequests") { onRequest { _, _ -> throw IOException(reason) } })
}
