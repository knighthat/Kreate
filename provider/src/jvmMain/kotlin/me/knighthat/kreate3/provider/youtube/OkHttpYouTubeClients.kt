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

package me.knighthat.kreate3.provider.youtube

import io.ktor.client.HttpClient
import me.knighthat.kreate3.provider.HttpClientFactory
import me.knighthat.kreate3.provider.SourceProxy
import me.knighthat.kreate3.provider.StreamClient
import me.knighthat.kreate3.provider.proxy
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient

/**
 * The HTTP clients of YouTube, and only of it, so its proxy never reaches other requests. Without
 * a proxy they are the app's, sharing its connections.
 *
 * The clients are built again whenever the proxy changes, with new connections, so a connection
 * of the old proxy, or of none, is never used again.
 */
internal class OkHttpYouTubeClients(
    private val base: OkHttpClient,
    private val factory: HttpClientFactory,
    private val proxy: suspend () -> SourceProxy = ::youTubeProxy,
) : YouTubeClients {

    private class Clients(val proxy: SourceProxy, val okHttp: OkHttpClient, val ktor: HttpClient)

    private var clients: Clients? = null

    /**
     * The client for the proxy now. A replaced client is not closed, requests on it may still
     * run, and closing would stop the dispatcher it shares with [base].
     */
    override suspend fun current(): HttpClient = clients(proxy()).ktor

    override suspend fun currentStream(): StreamClient = currentOkHttp()

    /** The OkHttp client under [current]. */
    suspend fun currentOkHttp(): OkHttpClient = clients(proxy()).okHttp

    @Synchronized
    private fun clients(wanted: SourceProxy): Clients {
        clients?.takeIf { it.proxy == wanted }?.let { return it }

        val okHttp = base.newBuilder()
            .apply { if (wanted != SourceProxy.Off) connectionPool(ConnectionPool()) }
            .proxy(SOURCE, wanted)
            .build()
        return Clients(wanted, okHttp, factory.create(okHttp)).also { clients = it }
    }

    private companion object {
        const val SOURCE = "youtube"
    }
}
