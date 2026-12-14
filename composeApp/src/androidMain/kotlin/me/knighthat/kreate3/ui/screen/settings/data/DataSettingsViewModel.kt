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

package me.knighthat.kreate3.ui.screen.settings.data

import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import co.touchlab.kermit.Logger
import coil3.SingletonImageLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.AppRestarter
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.snackbar_database_cleaned_up
import me.knighthat.kreate3.composeapp.resources.snackbar_database_not_cleaned_up
import me.knighthat.kreate3.composeapp.resources.snackbar_database_nothing_to_clean_up
import me.knighthat.kreate3.composeapp.resources.snackbar_listening_history_cleared
import me.knighthat.kreate3.composeapp.resources.snackbar_listening_history_not_cleared
import me.knighthat.kreate3.composeapp.resources.snackbar_search_history_cleared
import me.knighthat.kreate3.composeapp.resources.snackbar_search_history_not_cleared
import me.knighthat.kreate3.database.repository.CleanupRepository
import me.knighthat.kreate3.database.repository.HistoryRepository
import me.knighthat.kreate3.database.repository.SongRepository
import me.knighthat.kreate3.database.toFilePathOrNull
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.imageCacheDir
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.notification.undoMessage
import me.knighthat.kreate3.playback.SongCaches
import me.knighthat.kreate3.preferences.GlobalPreferences
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.source.CoverFiles
import me.knighthat.kreate3.source.PickedCovers
import me.knighthat.kreate3.ui.component.StorageUse
import me.knighthat.kreate3.ui.component.fileSize
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.storageUse
import me.knighthat.kreate3.ui.screen.account.WHILE_SHOWN
import okio.FileSystem
import okio.Path
import org.jetbrains.compose.resources.getString
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds

/**
 * The room the image disk cache, the song cache and the song downloads take, looked at again
 * every few seconds while the page shows, and wiping them. The caches are shared by every user,
 * the downloads are told apart by user. [deviceStorage] puts them with the downloaded covers and
 * the lyrics against the device's storage. Also clears the search and listening histories and
 * cleans up the database.
 *
 * @param scope the app's global scope, a wipe goes on when the page closes
 */
@OptIn(UnstableApi::class)
class DataSettingsViewModel(
    private val context: Context,
    private val caches: SongCaches,
    private val downloads: SongDownloads,
    private val covers: CoverFiles,
    songs: SongRepository,
    private val history: HistoryRepository,
    private val cleanup: CleanupRepository,
    private val notifier: Notifier,
    private val scope: CoroutineScope,
    private val restarter: AppRestarter,
) : ViewModel() {

    private val loader = SingletonImageLoader.get(context)

    /** Counts the wipes, each one looks at the room again at once. */
    private val wiped = MutableStateFlow(0)

    /** Comes again every [INTERVAL] while the page shows, and after a wipe. */
    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    private val ticks: Flow<Unit> = wiped.transformLatest {
        while (true) {
            emit(Unit)
            delay(INTERVAL)
        }
    }

    /** The overview of the downloads, shared by [songDownloads] and [deviceStorage]. */
    private val overview = downloads.overview().shareIn(viewModelScope, WHILE_SHOWN, 1)

    /** The image disk cache out of [GlobalPreferences.IMAGE_DISK_CACHE], `null` until known. */
    val imageCache: StateFlow<StorageUse?> =
        combine(
            ticks,
            GlobalPreferences.IMAGE_DISK_CACHE.state,
            Preferences.BINARY_SIZES.state,
        ) { _, limit, binary ->
            val used = loader.diskCache?.size ?: imageCacheFiles()
            storageUse(used, used, limit, binary) { context.cacheDir.usableSpace }
        }.watched()

    /** The song cache out of [GlobalPreferences.MEDIA3_CACHE_SIZE], `null` until known. */
    val songCache: StateFlow<StorageUse?> =
        combine(
            ticks,
            GlobalPreferences.MEDIA3_CACHE_SIZE.state,
            Preferences.BINARY_SIZES.state,
        ) { _, limit, binary ->
            val used = caches.cache.cacheSpace
            storageUse(used, used, limit, binary) { context.cacheDir.usableSpace }
        }.watched()

    /**
     * The song downloads out of [GlobalPreferences.MEDIA3_DOWNLOAD_SIZE], the active user's and every
     * user's, `null` until known.
     */
    val songDownloads: StateFlow<StorageUse?> =
        combine(
            overview,
            GlobalPreferences.MEDIA3_DOWNLOAD_SIZE.state,
            Preferences.BINARY_SIZES.state,
        ) { overview, limit, binary ->
            storageUse(overview.userBytes, overview.allBytes, limit, binary) {
                context.noBackupFilesDir.usableSpace
            }
        }.watched()

    /**
     * What the app keeps against the device's storage, every user's, with what the rest of the
     * device takes; `null` until known.
     */
    val deviceStorage: StateFlow<DeviceStorage?> =
        combine(
            ticks,
            overview,
            songs.lyricsBytes(),
            Preferences.BINARY_SIZES.state,
        ) { _, overview, lyrics, binary ->
            val device = StatFs(Environment.getDataDirectory().path)
            val parts = mapOf(
                StoragePart.IMAGE_CACHE to (loader.diskCache?.size ?: imageCacheFiles()),
                StoragePart.SONG_CACHE to caches.cache.cacheSpace,
                StoragePart.SONG_DOWNLOADS to overview.allBytes,
                StoragePart.DOWNLOAD_COVERS to covers.downloads.filesSize(),
                StoragePart.LYRICS to lyrics,
            )
            val size: suspend (Long) -> String = { bytes -> fileSize(bytes, binary).get() }
            val used = device.totalBytes - device.availableBytes
            DeviceStorage(
                totalBytes = device.totalBytes,
                usedBytes = used,
                parts = parts.map { (part, bytes) -> PartUse(part, bytes, size(bytes)) },
                total = size(device.totalBytes),
                used = size(used),
                app = size(parts.values.sum()),
            )
        }.watched()

    /**
     * Deletes every image the disk cache keeps, the files of a cache turned off too, and with
     * [memory] the images decoded in memory, which load again from where they come from.
     */
    fun clearImageCache(memory: Boolean) = wipe {
        if (memory) loader.memoryCache?.clear()
        loader.diskCache?.clear() ?: FileSystem.SYSTEM.deleteRecursively(context.imageCacheDir())
    }

    /** Deletes every song the song cache keeps, see [SongCaches.clear]. */
    fun clearSongCache() = wipe { caches.clear() }

    /** Deletes every user's downloads, see [SongDownloads.deleteAll]. */
    fun deleteAllDownloads() {
        downloads.deleteAll()
    }

    /** Forgets every search of the active user, saying how it went. */
    fun clearSearchHistory() = scope.launch {
        val message = try {
            history.clearSearches()
            Res.string.snackbar_search_history_cleared
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't clear the search history" }
            Res.string.snackbar_search_history_not_cleared
        }
        notifier.post(getString(message))
    }

    /**
     * Takes every play of the active user out of the history, saying so with an Undo that puts
     * them back.
     */
    fun clearListeningHistory() = scope.launch {
        try {
            val removed = history.clearPlays()
            val text = getString(Res.string.snackbar_listening_history_cleared)
            if (removed.isEmpty()) {
                notifier.post(text)
                return@launch
            }
            notifier.post(undoMessage(text) {
                scope.launch {
                    try {
                        history.restorePlays(removed)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Logger.w(e, TAG) { "Couldn't put back ${removed.size} plays" }
                    }
                }
            })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't clear the listening history" }
            notifier.post(getString(Res.string.snackbar_listening_history_not_cleared))
        }
    }

    /**
     * Deletes what no user keeps, see [CleanupRepository.cleanUp], and the pictures of the
     * playlists it deleted, saying how it went.
     */
    fun cleanUpDatabase() = scope.launch {
        val message = try {
            val result = cleanup.cleanUp()
            withContext(Dispatchers.IO) {
                result.playlists.forEach {
                    val owner = PickedCovers.ownerOf(it.playlistId)
                    if (covers.isPickedBy(it.userId, owner, it.thumbnail))
                        it.thumbnail?.toFilePathOrNull()
                            ?.let { file -> FileSystem.SYSTEM.delete(file, mustExist = false) }
                }
            }
            Logger.i(tag = TAG) { "Cleaned up the database: $result" }
            if (result.isEmpty)
                Res.string.snackbar_database_nothing_to_clean_up
            else
                Res.string.snackbar_database_cleaned_up
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't clean up the database" }
            Res.string.snackbar_database_not_cleaned_up
        }
        notifier.post(getString(message))
    }

    /** Restarts the app once the settings are written, see [AppRestarter.restartAfterPlayback]. */
    fun restart() = scope.launch {
        Preferences.flush()
        restarter.restartAfterPlayback()
    }

    private fun wipe(block: () -> Unit) = scope.launch(Dispatchers.IO) {
        block()
        wiped.update { it + 1 }
    }

    /** The room the image cache's files take while there is no disk cache to ask. */
    private fun imageCacheFiles(): Long = context.imageCacheDir().filesSize()

    /** The bytes of the files under this folder, 0 while it doesn't exist (nothing wrote there yet). */
    private fun Path.filesSize(): Long {
        if (!FileSystem.SYSTEM.exists(this)) return 0L

        return FileSystem.SYSTEM.listRecursively(this).sumOf {
            FileSystem.SYSTEM.metadataOrNull(it)?.takeIf { meta -> meta.isRegularFile }?.size ?: 0L
        }
    }

    private fun <T> Flow<T>.watched(): StateFlow<T?> =
        distinctUntilChanged()
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, WHILE_SHOWN, null)

    private companion object {
        const val TAG = "DataSettings"

        /** How often the room of the caches is looked at again, they grow as songs play. */
        val INTERVAL = 2.seconds
    }
}
