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

import android.content.Context
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.provider.local.LocalProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicLibrary
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicServer
import me.knighthat.kreate3.provider.youtube.PoTokenProviderFactory
import me.knighthat.kreate3.provider.youtube.WebPoTokenProvider
import me.knighthat.kreate3.provider.youtube.YouTubeAccountStore
import me.knighthat.kreate3.provider.youtube.YouTubeLibrary
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import okhttp3.OkHttpClient
import org.koin.dsl.module

/**
 * Pass it to `initKoin` to make [Providers] and every [Provider] available. A new provider needs
 * to be added here and to `Origin`.
 */
val providerModule = module {
    single { LocalProvider(get(), get(), get()) }
    single {
        val context = get<Context>()
        YouTubeProvider(
            get<OkHttpClient>(),
            get<HttpClientFactory>(),
            get<Json>(),
            PoTokenProviderFactory { client -> WebPoTokenProvider(context, client) }
        )
    }
    single { OpenSubsonicProvider(get(), get()) }
    // The scope is the app's long lived one
    single { OpenSubsonicLibrary(get(), get(), get(), get(), get(), get()) }
    single { YouTubeLibrary(get(), get(), get(), get(), get(), get()) }
    // Who is signed in to each source, asked at the app's start and when the settings change
    single(createdAtStart = true) { YouTubeAccountStore(get(), get()) }
    single(createdAtStart = true) {
        OpenSubsonicServer.also { it.follow(get(), get<OpenSubsonicProvider>()) }
    }
    single {
        Providers(
            listOf(
                get<LocalProvider>(),
                get<YouTubeProvider>(),
                get<OpenSubsonicProvider>()
            )
        )
    }
}
