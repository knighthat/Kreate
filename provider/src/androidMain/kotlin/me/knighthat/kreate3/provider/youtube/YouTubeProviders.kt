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

import kotlinx.serialization.json.Json
import me.knighthat.kreate3.provider.HttpClientFactory
import okhttp3.OkHttpClient

/**
 * A provider that sends every request with a client derived from [base], through the active
 * profile's proxy, see [youTubeProxy], in the active profile's session.
 *
 * @param base the app's client
 * @param factory sets up the Ktor clients like the app's
 * @param poTokens makes the PO tokens playing needs, `null` plays without them
 * @param cookies the cookies of the signed in session, the active profile's while its YouTube
 * account is on by default; the setup wizard gives its own, nothing is enabled yet there
 */
fun YouTubeProvider(
    base: OkHttpClient,
    factory: HttpClientFactory,
    json: Json,
    poTokens: PoTokenProviderFactory?,
): YouTubeProvider = YouTubeProvider(OkHttpYouTubeClients(base, factory), json, poTokens)

/** Like the other, with the [cookies] the caller gives. */
fun YouTubeProvider(
    base: OkHttpClient,
    factory: HttpClientFactory,
    json: Json,
    poTokens: PoTokenProviderFactory?,
    cookies: suspend () -> String,
): YouTubeProvider = YouTubeProvider(OkHttpYouTubeClients(base, factory), json, poTokens, cookies)
