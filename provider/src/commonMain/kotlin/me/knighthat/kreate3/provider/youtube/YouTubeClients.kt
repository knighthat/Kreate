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
import me.knighthat.kreate3.provider.StreamClient
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.provider.SourceProxy
import me.knighthat.kreate3.provider.sourceProxy

/**
 * The proxy YouTube's requests go through now, see [Preferences.YOUTUBE_PROXY_ENABLED].
 */
suspend fun youTubeProxy(): SourceProxy =
    sourceProxy(
        Preferences.YOUTUBE_PROXY_ENABLED,
        Preferences.YOUTUBE_PROXY_TYPE,
        Preferences.YOUTUBE_PROXY_HOST,
        Preferences.YOUTUBE_PROXY_PORT,
        Secrets.YOUTUBE_PROXY_USERNAME,
        Secrets.YOUTUBE_PROXY_PASSWORD,
    )

/**
 * Whether [host] is one of YouTube's, which its pages, streams and pictures come from, so what
 * reads them outside the provider goes through YouTube's client too.
 */
fun isYouTubeHost(host: String): Boolean =
    YOUTUBE_DOMAINS.any { host == it || host.endsWith(".$it") }

private val YOUTUBE_DOMAINS =
    listOf("youtube.com", "googlevideo.com", "ytimg.com", "ggpht.com", "googleusercontent.com")

/**
 * The HTTP clients of YouTube, and only of it, so its proxy never reaches other requests. Without
 * a proxy they are the app's, sharing its connections.
 */
internal interface YouTubeClients {

    /** The client for the proxy now. */
    suspend fun current(): HttpClient

    /** What reads YouTube without Ktor, like the player: the client under [current]. */
    suspend fun currentStream(): StreamClient
}
