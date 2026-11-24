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

package me.knighthat.kreate3.tv

import android.app.Application
import android.content.pm.ApplicationInfo
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.NetworkFetcher
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import me.knighthat.kreate3.logging.KermitCoilLogger
import me.knighthat.kreate3.networkModule
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.preferences.AppDirectories
import me.knighthat.kreate3.preferences.preferencesModule
import me.knighthat.kreate3.provider.HttpClientFactory
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.KmpUriMapper
import me.knighthat.kreate3.source.SourceNetworkClient
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

class KreateApplication : Application(), SingletonImageLoader.Factory {

    private val isDebuggable: Boolean
        get() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    @OptIn(ExperimentalCoilApi::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .logger(KermitCoilLogger(detailed = isDebuggable))
            .components {
                // YouTube's pictures go through its client, any other through the app's
                add(
                    NetworkFetcher.Factory(
                        networkClient = {
                            SourceNetworkClient(get<HttpClient>(), get<YouTubeProvider>())
                        }
                    )
                )
                // Last of the mappers of addresses: Coil doesn't know this kind
                add(KmpUriMapper())
            }
            .memoryCache {
                MemoryCache.Builder().maxSizePercent(context, MEMORY_CACHE_PERCENT).build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.toOkioPath() / "image_cache")
                    .maxSizeBytes(DISK_CACHE_BYTES)
                    .build()
            }
            .build()

    override fun onCreate() {
        super.onCreate()

        startKoin {
            androidContext(this@KreateApplication)

            modules(
                module {
                    // Lives as long as the process; use for work that must outlive any screen
                    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

                    // The TV app never runs in the background, so no system notifications: a
                    // message goes to the screen or is dropped
                    single { Notifier(scope = get()) }

                    // Where the preferences keep their files
                    single {
                        AppDirectories(
                            files = filesDir.toOkioPath(),
                            noBackupFiles = noBackupFilesDir.toOkioPath(),
                        )
                    }
                },
                preferencesModule,
                networkModule(isDebuggable),
                // YouTube's home feed and the OpenSubsonic sign in for now; the phone's
                // providerModule needs the database
                module {
                    // Signs in and trusts certificates, the library isn't here (no database)
                    single { OpenSubsonicProvider(get<OkHttpClient>(), get<Json>()) }
                    single {
                        YouTubeProvider(
                            get<OkHttpClient>(),
                            get<HttpClientFactory>(),
                            get<Json>(),
                            // Plays nothing on TV yet, so no PO tokens
                            null
                        )
                    }
                },
            )
        }
    }

    private companion object {
        const val MEMORY_CACHE_PERCENT = 0.15
        const val DISK_CACHE_BYTES = 128L * 1024 * 1024
    }
}
