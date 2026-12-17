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
import android.os.Build
import androidx.media3.common.MediaItem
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
import me.knighthat.kreate3.ProfileUserSync
import me.knighthat.kreate3.database.ActiveUser
import me.knighthat.kreate3.database.DatabasePlatform
import me.knighthat.kreate3.database.databaseModule
import me.knighthat.kreate3.download.KeptSongs
import me.knighthat.kreate3.logging.KermitCoilLogger
import me.knighthat.kreate3.lyrics.LyricsSource
import me.knighthat.kreate3.lyrics.lyricsModule
import me.knighthat.kreate3.networkModule
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.playback.SongCaches
import me.knighthat.kreate3.playback.playbackCoreModule
import me.knighthat.kreate3.playlist.CreatedPlaylists
import me.knighthat.kreate3.playlist.ImportStep
import me.knighthat.kreate3.playlist.PlaylistImportNotifier
import me.knighthat.kreate3.playlist.PlaylistImporter
import me.knighthat.kreate3.playlist.PlaylistOutcome
import me.knighthat.kreate3.playlist.SearchCount
import me.knighthat.kreate3.preferences.AppDirectories
import me.knighthat.kreate3.preferences.preferencesModule
import me.knighthat.kreate3.provider.HttpClientFactory
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.provider.jellyfin.JellyfinLibrary
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.jellyfin.jellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicLibrary
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeAccountStore
import me.knighthat.kreate3.provider.youtube.YouTubeLibrary
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.provider.youtube.webPoTokens
import me.knighthat.kreate3.scrobble.openSubsonicScrobbleModule
import me.knighthat.kreate3.source.CollectionSongs
import me.knighthat.kreate3.source.CoverFiles
import me.knighthat.kreate3.source.DeviceReactions
import me.knighthat.kreate3.source.DeviceReactionsImpl
import me.knighthat.kreate3.source.KmpUriMapper
import me.knighthat.kreate3.source.PickedCovers
import me.knighthat.kreate3.source.SongStore
import me.knighthat.kreate3.source.SourceNetworkClient
import me.knighthat.kreate3.source.jellyfin.JellyfinCoverFetcher
import me.knighthat.kreate3.source.opensubsonic.OpenSubsonicCoverFetcher
import me.knighthat.kreate3.source.opensubsonic.OpenSubsonicLyricsSource
import me.knighthat.kreate3.source.youtube.BatchSearches
import me.knighthat.kreate3.source.youtube.YouTubeLyricsSource
import me.knighthat.kreate3.tv.playback.PlaybackService
import me.knighthat.kreate3.ui.navigation.Tab
import me.knighthat.kreate3.ui.screen.detail.JellyfinAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.JellyfinArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.JellyfinPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.LocalAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.LocalArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.LocalPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicPlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubeAlbumDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubeArtistDetailViewModel
import me.knighthat.kreate3.ui.screen.detail.YouTubePlaylistDetailViewModel
import me.knighthat.kreate3.ui.screen.home.HomeAlbumsViewModel
import me.knighthat.kreate3.ui.screen.home.HomeArtistsViewModel
import me.knighthat.kreate3.ui.screen.home.HomePlaylistsViewModel
import me.knighthat.kreate3.ui.screen.home.HomeSongsViewModel
import me.knighthat.kreate3.ui.screen.search.SearchResultsViewModel
import me.knighthat.kreate3.ui.screen.search.SearchViewModel
import me.knighthat.kreate3.ui.screen.settings.network.youtube.YouTubeAccountViewModel
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

class KreateApplication : Application(), SingletonImageLoader.Factory {

    private val isDebuggable: Boolean
        get() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    @OptIn(ExperimentalCoilApi::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .logger(KermitCoilLogger(detailed = isDebuggable))
            .components {
                // Before the network fetcher, server covers look like any address but need the
                // sign in, and nothing reaches the server while it is off
                add(OpenSubsonicCoverFetcher.Factory(get<OpenSubsonicProvider>()))
                add(JellyfinCoverFetcher.Factory(get<JellyfinProvider>()))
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
                // The library: the database of this app's own data, its user being the active
                // profile's
                module {
                    single { DatabasePlatform(androidContext()) }
                    single(createdAtStart = true) {
                        ProfileUserSync(get(), get(), get())
                    } bind ActiveUser::class
                },
                databaseModule,
                // The phone's providerModule binds the songs of the device and PO tokens, TV has
                // neither
                module {
                    single { OpenSubsonicProvider(get<OkHttpClient>(), get<Json>()) }
                    // The sign in, the library, search and the pages of its albums and artists
                    single {
                        val context = androidContext()
                        val app = context.packageManager.getPackageInfo(context.packageName, 0)
                        jellyfinProvider(
                            get<OkHttpClient>(),
                            get<Json>(),
                            Build.MODEL,
                            app.versionName.orEmpty(),
                        )
                    }
                    single {
                        YouTubeProvider(
                            get<OkHttpClient>(),
                            get<HttpClientFactory>(),
                            get<Json>(),
                            // The website's clients need them to stream
                            webPoTokens(androidContext())
                        )
                    }
                    // Songs of the device aren't played on TV
                    single {
                        Providers(
                            listOf(
                                get<YouTubeProvider>(),
                                get<OpenSubsonicProvider>(),
                                get<JellyfinProvider>(),
                            )
                        )
                    }
                    // Bring the likes of the sources into the library, like on the phone
                    single { OpenSubsonicLibrary(get(), get(), get(), get(), get(), get()) }
                    single { JellyfinLibrary(get(), get(), get(), get(), get(), get()) }
                    single { YouTubeLibrary(get(), get(), get(), get(), get(), get()) }
                    // Who is signed in and which channel is acted as, the settings' account row
                    single { YouTubeAccountStore(get(), get()) }
                },
                // Playing: the phone's player and controller, songs streamed and never kept, the
                // lyrics of every source
                module {
                    includes(playbackCoreModule(PlaybackService::class.java))
                    single { SongCaches.streamingOnly(androidContext()) }
                    // Stores a song played live in the catalog before the saved queue points at it
                    single { SongStore(get(), get(), get(), get(), get()) }
                    single { YouTubeLyricsSource(get()) } bind LyricsSource::class
                    single { OpenSubsonicLyricsSource(get()) } bind LyricsSource::class
                },
                lyricsModule(
                    packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
                ),
                // Plays of server songs are reported to it, TV tells no other service
                openSubsonicScrobbleModule,
                // What the library tabs' view models need
                module {
                    // TV neither downloads nor caches songs
                    single<KeptSongs> { KeptSongs.None }
                    // Only the random play of the config sheet asks for them, TV has no sheet
                    single<CollectionSongs> { NoCollectionSongs }
                    single { BatchSearches(get()) }
                    // TV has no file picker to import with, and no system notifications
                    single<PlaylistImportNotifier> { SilentPlaylistImports }
                    single {
                        PlaylistImporter(
                            androidContext(),
                            get(),
                            get(),
                            get(),
                            get(),
                            get(),
                            get()
                        )
                    }
                    single { CreatedPlaylists(get(), get()) }

                    viewModelOf(::HomeSongsViewModel)
                    viewModelOf(::HomeAlbumsViewModel)
                    viewModelOf(::HomeArtistsViewModel)
                    viewModelOf(::HomePlaylistsViewModel)
                    viewModelOf(::YouTubeAccountViewModel)
                },
                // What the album, artist and playlist pages' view models need
                module {
                    // Bookmarks and follows while signed out of YouTube, kept in the library
                    single<DeviceReactions> { DeviceReactionsImpl(get(), get(), get(), get()) }
                    // A playlist's page only reads them, TV has no picture to pick
                    single { CoverFiles(androidContext()) }
                    single { PickedCovers(androidContext(), get(), get()) }

                    viewModelOf(::LocalAlbumDetailViewModel)
                    viewModelOf(::LocalArtistDetailViewModel)
                    viewModelOf(::LocalPlaylistDetailViewModel)
                    viewModelOf(::JellyfinAlbumDetailViewModel)
                    viewModelOf(::JellyfinArtistDetailViewModel)
                    viewModelOf(::JellyfinPlaylistDetailViewModel)
                    viewModelOf(::OpenSubsonicAlbumDetailViewModel)
                    viewModelOf(::OpenSubsonicArtistDetailViewModel)
                    viewModelOf(::OpenSubsonicPlaylistDetailViewModel)
                    viewModelOf(::YouTubeAlbumDetailViewModel)
                    viewModelOf(::YouTubeArtistDetailViewModel)
                    viewModelOf(::YouTubePlaylistDetailViewModel)

                    // The search screen's suggestions and its results
                    viewModelOf(::SearchViewModel)
                    viewModelOf(::SearchResultsViewModel)
                },
            )
        }
    }

    private object NoCollectionSongs : CollectionSongs {

        override suspend fun songsOf(tab: Tab, item: MediaItem): List<MediaItem> = emptyList()
    }

    private object SilentPlaylistImports : PlaylistImportNotifier {

        override fun progress(
            importId: Long,
            names: List<String>,
            step: ImportStep,
            searched: SearchCount?,
        ) = Unit

        override fun cancelProgress(importId: Long) = Unit

        override fun result(key: Long, outcome: PlaylistOutcome) = Unit
    }

    private companion object {
        const val MEMORY_CACHE_PERCENT = 0.15
        const val DISK_CACHE_BYTES = 128L * 1024 * 1024
    }
}
