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

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Process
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import me.knighthat.kreate3.backup.Backup
import me.knighthat.kreate3.backup.LegacyBackup
import me.knighthat.kreate3.database.ActiveUser
import me.knighthat.kreate3.database.DatabasePlatform
import me.knighthat.kreate3.database.databaseModule
import me.knighthat.kreate3.download.downloadModule
import me.knighthat.kreate3.font.FontFiles
import me.knighthat.kreate3.logging.AppLog
import me.knighthat.kreate3.logging.CrashHandler
import me.knighthat.kreate3.logging.KermitCoilLogger
import me.knighthat.kreate3.lyrics.LyricsSource
import me.knighthat.kreate3.lyrics.lyricsModule
import me.knighthat.kreate3.musicbrainz.MusicBrainz
import me.knighthat.kreate3.notification.DownloadNotifications
import me.knighthat.kreate3.notification.ListenFailureMessages
import me.knighthat.kreate3.notification.LocalScanNotifications
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.notification.PlaylistImportNotifications
import me.knighthat.kreate3.notification.SystemMessages
import me.knighthat.kreate3.notification.SystemNotifications
import me.knighthat.kreate3.notification.createNotificationChannels
import me.knighthat.kreate3.playback.PlaybackLifecycle
import me.knighthat.kreate3.playback.playbackModule
import me.knighthat.kreate3.playlist.CreatedPlaylists
import me.knighthat.kreate3.playlist.PlaylistImportNotifier
import me.knighthat.kreate3.playlist.PlaylistImporter
import me.knighthat.kreate3.preferences.AppDirectories
import me.knighthat.kreate3.preferences.GlobalPreferences
import me.knighthat.kreate3.preferences.preferencesModule
import me.knighthat.kreate3.presence.PresenceState
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.providerModule
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.provider.youtube.YouTubeSabr
import me.knighthat.kreate3.scrobble.LISTENBRAINZ
import me.knighthat.kreate3.scrobble.ListenFailureReporter
import me.knighthat.kreate3.scrobble.jellyfinScrobbleModule
import me.knighthat.kreate3.scrobble.listenBrainzModule
import me.knighthat.kreate3.scrobble.openSubsonicScrobbleModule
import me.knighthat.kreate3.scrobble.scrobbleModule
import me.knighthat.kreate3.source.ArtistPictures
import me.knighthat.kreate3.source.CoverFiles
import me.knighthat.kreate3.source.DeviceReactions
import me.knighthat.kreate3.source.DeviceReactionsImpl
import me.knighthat.kreate3.source.KmpUriMapper
import me.knighthat.kreate3.source.PickedCovers
import me.knighthat.kreate3.source.SongStore
import me.knighthat.kreate3.source.SourceNetworkClient
import me.knighthat.kreate3.source.jellyfin.JellyfinCoverFetcher
import me.knighthat.kreate3.source.local.LocalCoverFetcher
import me.knighthat.kreate3.source.local.LocalCoverKeyer
import me.knighthat.kreate3.source.local.LocalScanNotifier
import me.knighthat.kreate3.source.opensubsonic.OpenSubsonicCoverFetcher
import me.knighthat.kreate3.source.opensubsonic.OpenSubsonicLyricsSource
import me.knighthat.kreate3.source.youtube.BatchSearches
import me.knighthat.kreate3.source.youtube.YouTubeLyricsSource
import me.knighthat.kreate3.ui.navigation.RouteResults
import me.knighthat.kreate3.ui.screen.player.PictureInPicture
import me.knighthat.kreate3.ui.screen.player.StatsForNerdsSwitch
import me.knighthat.kreate3.ui.screen.setupCompletedFile
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidApplication
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.bind
import org.koin.dsl.module
import java.util.Locale
import kotlin.concurrent.thread

class KreateApplication : Application(), SingletonImageLoader.Factory, AppRestarter {

    /**
     * Starts the app over in a new process, the current one ends. The task is cleared and started
     * again the way the launcher starts it, [configure] can add to that start, like an action and
     * extras for the new [KreateActivity] to read.
     */
    override fun restartApp() = restart()

    internal fun restart(configure: Intent.() -> Unit = {}) {
        // The enabled launcher icon, see AppIcon
        val component = packageManager.getLaunchIntentForPackage(packageName)
            ?.component
            ?: ComponentName(this, KreateActivity::class.java)
        startActivity(Intent.makeRestartActivityTask(component).apply(configure))
        // The system queued the new start already, a fresh process picks it up
        Runtime.getRuntime().exit(0)
    }

    /**
     * [restart] once playback stopped and what the player saves is written, see
     * [PlaybackLifecycle.restartAround]. Runs in the global scope, leaving the screen doesn't stop it.
     */
    override fun restartAfterPlayback(): Job = get<CoroutineScope>().launch {
        get<PlaybackLifecycle>().restartAround { restart() }
    }

    // In the language picked in the app, see AppLanguage
    override fun attachBaseContext(newBase: Context) =
        super.attachBaseContext(AppLanguage.wrap(newBase))

    @OptIn(ExperimentalCoilApi::class)
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            // Detail in debug builds, a line per problem in release ones
            .logger(KermitCoilLogger(detailed = BuildConfig.DEBUG))
            .components {
                // Before the network fetcher, server covers look like any address but need the sign in
                add(OpenSubsonicCoverFetcher.Factory(get<OpenSubsonicProvider>()))
                add(JellyfinCoverFetcher.Factory(get<JellyfinProvider>()))
                add(
                    NetworkFetcher.Factory(
                        networkClient = {
                            SourceNetworkClient(
                                get<HttpClient>(),
                                get<YouTubeProvider>()
                            )
                        }
                    )
                )
                add(LocalCoverKeyer())
                add(LocalCoverFetcher.Factory())
                // A downloaded cover's small copy where it is drawn small
                add(CoverFiles.Mapper(get()))
                // Last of the mappers of addresses: Coil doesn't know this kind
                add(KmpUriMapper())
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(
                        context,
                        AppRestart.readOnce(GlobalPreferences.IMAGE_MEMORY_CACHE_PERCENT)
                    )
                    .build()
            }
            .diskCache {
                val directory = imageCacheDir()
                val size = AppRestart.readOnce(GlobalPreferences.IMAGE_DISK_CACHE)
                if (size <= 0) {
                    // Turned off, what it kept goes
                    thread(name = "ImageCacheClear") {
                        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                        FileSystem.SYSTEM.deleteRecursively(directory)
                    }
                    return@diskCache null
                }

                DiskCache.Builder()
                    .directory(directory)
                    .maxSizeBytes(size)
                    .build()
            }
            .build()

    override fun onCreate() {
        super.onCreate()

        // The crash screen's process shows that screen and nothing else of the app
        if (CrashHandler.isCrashProcess()) return

        // First, so what the rest of the startup logs and any crash of it are kept
        AppLog.install(this)
        CrashHandler.install(this)

        // Songs YouTube sends in parts are asked for first in the debug build only, for now
        YouTubeSabr.enabled = true

        // Before anything opens the files it replaces
        Backup.applyPendingRestore(this)

        // Before anything notifies, a notification on a missing channel doesn't show
        createNotificationChannels()
        // A scan's progress left by a killed process, before the work starts again
        LocalScanNotifications(this).clearStale()
        DownloadNotifications(this).clearStale()
        PlaylistImportNotifications(this).clearStale()

        startKoin {
            androidContext(this@KreateApplication)

            modules(
                module {
                    // Lives as long as the process; use for work that must outlive any screen
                    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }

                    // Messages for the user, as system notifications while no screen shows them
                    single { SystemNotifications(androidContext()) } bind SystemMessages::class
                    single { Notifier(get<SystemMessages>(), get()) }
                    // Answers of pages opened for one, see rememberRouteResult
                    single { RouteResults() }
                    // What the picture-in-picture window shows
                    single { PictureInPicture() }
                    single { StatsForNerdsSwitch() }
                    single { LocalScanNotifications(androidContext()) } bind LocalScanNotifier::class
                    // Why listens couldn't be sent to ListenBrainz
                    single<ListenFailureReporter>(LISTENBRAINZ) {
                        ListenFailureMessages(
                            context = androidContext(),
                            notifier = get(),
                            service = R.string.listenbrainz,
                            rejectedReason = R.string.error_reason_token_rejected,
                        )
                    }
                    single<AppRestarter> { androidApplication() as KreateApplication }
                    single<LanguageSelector> {
                        LanguageSelector { scope, languageTag ->
                            AppLanguage.select(
                                androidContext(),
                                scope,
                                languageTag?.let(Locale::forLanguageTag),
                            )
                        }
                    }

                    // Covers kept as files: downloaded ones and the user's own
                    single { CoverFiles(androidContext()) }
                    single { PickedCovers(androidContext(), get(), get()) }
                    // Fonts the user picked
                    single { FontFiles(androidContext()) }

                    // Creates the database users of the profiles, and tells the database who is active
                    val isSetup = FileSystem.SYSTEM.exists(setupCompletedFile())
                    single(createdAtStart = isSetup) {
                        ProfileUserSync(
                            get(),
                            get(),
                            get()
                        )
                    } bind ActiveUser::class

                    // Lyrics of YouTube and OpenSubsonic songs, the app knows both the lyrics and the providers
                    single { YouTubeLyricsSource(get()) } bind LyricsSource::class
                    single { OpenSubsonicLyricsSource(get()) } bind LyricsSource::class

                    single { Backup(get(), get(), get()) }
                    single { LegacyBackup(get(), get(), get()) }

                    // Stores songs fetched live once the user keeps something about them
                    single { SongStore(get(), get(), get(), get(), get()) }
                    // Local playlists made out of playlist files
                    single { BatchSearches(get()) }
                    single { PlaylistImportNotifications(androidContext()) } bind PlaylistImportNotifier::class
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
                    // YouTube playlists just made, shown until its library lists them
                    single { CreatedPlaylists(get(), get()) }
                    single<DeviceReactions> { DeviceReactionsImpl(get(), get(), get(), get()) }
                    // Pictures of artists stored from song credits, which carry none
                    single { ArtistPictures(get(), get(), get()) }
                    // Recordings and their releases, for the song details page
                    single { MusicBrainz(get(), get(), BuildConfig.VERSION_NAME) }
                    single { ProfileSwitcher(androidContext(), get(), get(), get(), get(), get()) }
                    // What the app is doing, for Discord's presence where the build has it
                    single { PresenceState() }
                    // Where the database is kept and how Room opens it
                    single { DatabasePlatform(androidContext()) }
                    // Where the preferences keep their files
                    single {
                        AppDirectories(
                            files = androidContext().filesDir.toOkioPath(),
                            noBackupFiles = androidContext().noBackupFilesDir.toOkioPath(),
                        )
                    }
                },
                databaseModule,
                preferencesModule,
                providerModule,
                lyricsModule(BuildConfig.VERSION_NAME),
                networkModule(BuildConfig.DEBUG),
                playbackModule,
                downloadModule,
                scrobbleModule,
                listenBrainzModule(BuildConfig.VERSION_NAME),
                openSubsonicScrobbleModule,
                jellyfinScrobbleModule,
                viewModelModule
            )
            // Discord's presence and Shazam's song recognition, none in the foss build
            modules(nonFreeNetModules(FileSystem.SYSTEM.exists(setupCompletedFile())))
            // What only this build has (src/<platform>), e.g. patreon's Patreon sign in
            modules(platformModule)
        }

        // The level, size and count the user picked, and the crash logs that outlived their time
        AppLog.follow(get<CoroutineScope>())
        CrashHandler.deleteExpired(this, get<CoroutineScope>())

        // Covers whose file is gone, like after a backup from another device was restored
        get<CoroutineScope>().launch { get<CoverFiles>().forgetMissing(get()) }

        // Each profile's language, a restored one too
        AppLanguage.follow(this, get(), get())
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // A language picked in the system's settings while the app runs
        AppLanguage.takeFromSystem(this)
    }
}

