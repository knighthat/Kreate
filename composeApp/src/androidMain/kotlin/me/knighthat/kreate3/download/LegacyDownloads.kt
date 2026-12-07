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

package me.knighthat.kreate3.download

import android.content.Context
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import me.knighthat.kreate3.composeapp.R
import me.knighthat.kreate3.database.isFile
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.provider.youtube.YouTubeItem
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.youtube.toMediaItem
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.ui.component.toMediaItem
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath

/**
 * The songs the old Kreate app had downloaded, which the user is asked to download again after
 * importing it. The old app's list of YouTube Music ids is kept in [FILE_NAME] under
 * `noBackupFilesDir` until the user decides.
 *
 * Only songs some profile has in its library are offered, and they are downloaded from what the
 * library knows of them: a downloaded file that no user marks is
 * deleted at the next start (`SongDownloads` `sweep`). The files are made once and shared; then
 * every profile that has a song in its library gets it marked as downloaded
 * ([UserSongRepository.markDownloadedForEveryUser]), and the others get nothing.
 */
class LegacyDownloads(
    private val context: Context,
    private val userSongs: UserSongRepository,
    private val downloads: SongDownloads,
    private val youTube: YouTubeProvider,
    private val notifier: Notifier,
    private val scope: CoroutineScope,
) {

    private val file: Path get() = context.noBackupFilesDir.toOkioPath() / FILE_NAME

    private val _pending = MutableStateFlow<List<String>>(emptyList())

    /** The offered songs as the library has them, so that nothing is looked up to download them. */
    private var known: Map<String, MediaItem> = emptyMap()

    /** The ids to offer, none while there is nothing to decide. */
    val pending: StateFlow<List<String>> = _pending.asStateFlow()

    /**
     * Reads the kept list and offers the songs a profile has in its library. A list with none of
     * them is deleted. Call it once the database is there.
     */
    suspend fun load() = withContext(Dispatchers.IO) {
        val text = file.takeIf { FileSystem.SYSTEM.isFile(it) }
            ?.let { FileSystem.SYSTEM.read(it) { readUtf8() } }
            ?: return@withContext
        val ids = parseLegacyDownloadIds(text)
        val inLibrary = userSongs.inAnyLibrary(ids).mapNotNull { it.toMediaItem() }
            .associateBy { it.mediaId }
        val offered = ids.filter { it in inLibrary }
        if (offered.isEmpty()) FileSystem.SYSTEM.delete(file, mustExist = false)
        known = inLibrary
        _pending.value = offered
    }

    /** The offered songs that need no lookup, those not from YouTube, as the library has them. */
    fun stored(): List<MediaItem> =
        _pending.value.mapNotNull(known::get).filter { it.origin != Origin.YOUTUBE }

    /** Ids of the offered songs of YouTube Music, to show with [details]. */
    fun youTubeIds(): List<String> =
        _pending.value.filter { known[it]?.origin == Origin.YOUTUBE }

    /**
     * The details of [ids] as songs to show, a hundred to a request, in the order asked. A song
     * YouTube doesn't know, or has no title for anymore, shows as the library has it.
     *
     * @throws YouTubeException when YouTube can't be reached
     */
    suspend fun details(ids: List<String>): List<MediaItem> {
        val found = youTube.songDetailsOf(ids)
            .map { YouTubeItem.SongItem(it).toMediaItem(youTube) }
            .filterNot { it.mediaMetadata.title.isNullOrBlank() }
            .associateBy { it.mediaId }
        return ids.mapNotNull { found[it] ?: known[it] }
    }

    /**
     * Downloads every offered song on the app's own scope. The songs are in the library, so
     * nothing is looked up: a download that fails shows in its notification.
     */
    fun downloadAll() {
        val items = _pending.value.mapNotNull(known::get)
        _pending.value = emptyList()
        known = emptyMap()
        scope.launch {
            notifier.post(started(items.size))
            FileSystem.SYSTEM.delete(file, mustExist = false)
            queue(items)
        }
    }

    /**
     * Downloads [items], songs the user picked, and forgets the rest of the list. With none
     * picked nothing is downloaded and the list is forgotten all the same.
     */
    fun download(items: List<MediaItem>) {
        _pending.value = emptyList()
        known = emptyMap()
        scope.launch {
            FileSystem.SYSTEM.delete(file, mustExist = false)
            if (items.isEmpty()) return@launch
            notifier.post(started(items.size))
            queue(items)
        }
    }

    /** Forgets the list, nothing is downloaded. */
    fun dismiss() {
        _pending.value = emptyList()
        scope.launch(Dispatchers.IO) { FileSystem.SYSTEM.delete(file, mustExist = false) }
    }

    private suspend fun started(count: Int): String =
        context.getString(
            R.string.snackbar_old_app_downloads_started,
            context.resources.getQuantityString(R.plurals.song, count, count)
        )

    /** Makes the files, then marks the ones that are there for the users who have them. */
    private suspend fun queue(items: List<MediaItem>) {
        val accepted = items.filter { downloads.downloadUnmarked(it) }.map { it.mediaId }
        userSongs.markDownloadedForEveryUser(accepted)
    }

    companion object {

        const val FILE_NAME = "legacy_downloads.json"

        /** Songs asked for in one request. */
        const val BATCH = 100

    }
}

/** Song ids of any origin, YouTube's are 11 characters, OpenSubsonic servers choose their own. */
private val SONG_ID = Regex("\\S{1,200}")

/**
 * The ids in the old app's `downloaded.json`, a JSON array of YouTube Music ids, or in the list a
 * backup leaves (`Backup`), which can hold OpenSubsonic ids too. Anything that is
 * not an id (text without spaces) is skipped, text that is not such an array gives none.
 */
fun parseLegacyDownloadIds(text: String): List<String> = try {
    Json.parseToJsonElement(text).jsonArray
        .mapNotNull {
            runCatching { it.jsonPrimitive.takeIf(JsonPrimitive::isString)?.content }.getOrNull()
        }
        .filter(SONG_ID::matches)
        .distinct()
} catch (_: Exception) {
    emptyList()
}
