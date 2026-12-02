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

package me.knighthat.kreate3.ui.component

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.menu_export
import me.knighthat.kreate3.composeapp.resources.snackbar_this_song
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.download.SongStorage
import me.knighthat.kreate3.export.SongExport
import me.knighthat.kreate3.export.SongExporter
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.playback.QueuedSong
import me.knighthat.kreate3.playback.songTitle
import me.knighthat.kreate3.ui.screen.detail.itemName
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val TAG = "SongExport"

/** Asks where to make the file of a [SongExport]. */
private class CreateSongFile : ActivityResultContract<SongExport, Uri?>() {

    override fun createIntent(context: Context, input: SongExport): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.mimeType)
            .putExtra(Intent.EXTRA_TITLE, input.fileName)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data?.takeIf { resultCode == Activity.RESULT_OK }
}

/**
 * The song menu's row writing a downloaded song to a file the user picks the place of, grayed
 * out while [item] isn't downloaded. Nothing for a song on the device or anything not a song.
 * The file is written on the app's scope, a message tells how it went.
 *
 * @param onDone runs once the place is picked, the picker is left or the export can't start,
 * like to close the menu
 */
@Composable
internal fun SongExportRow(item: MediaItem, onDone: () -> Unit) {
    val origin = item.origin?.takeIf { it != Origin.LOCAL } ?: return
    if (item.mediaMetadata.isPlayable != true) return
    val exporter = koinInject<SongExporter>()
    val downloads = koinInject<SongDownloads>()
    val appScope = koinInject<CoroutineScope>()
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val songs by downloads.songs.collectAsStateWithLifecycle()
    val storage = songs[SongDownloads.key(origin, item.mediaId)]
    val scope = rememberCoroutineScope()
    var preparing by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<SongExport?>(null) }
    val title = item.songTitle()

    suspend fun quotedName() = itemName(title, Res.string.snackbar_this_song).get()

    suspend fun failed() = notifier.post(
        resources.getString(R.string.error_export_song, quotedName())
    )

    val picker = rememberLauncherForActivityResult(CreateSongFile()) { file ->
        val export = picking
        picking = null
        if (file != null && export != null) {
            appScope.launch {
                val shown = quotedName()
                val written = exporter.write(export, file)
                // The file picker just closed: the app's screen may not show messages again yet,
                // and a message posted before it does would be dropped
                notifier.awaitScreen()
                notifier.post(
                    if (written)
                        resources.getString(R.string.snackbar_song_exported, shown)
                    else
                        resources.getString(R.string.error_export_song, shown)
                )
            }
        }
        onDone()
    }

    ExportRow(
        enabled = storage == SongStorage.DOWNLOADED,
        loading = preparing || picking != null,
    ) {
        preparing = true
        scope.launch {
            val export = try {
                exporter.plan(QueuedSong(origin, item.mediaId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't prepare the export of ${item.mediaId}" }
                null
            }
            preparing = false
            if (export == null) {
                failed()
                onDone()
                return@launch
            }
            picking = export
            try {
                picker.launch(export)
            } catch (e: ActivityNotFoundException) {
                Logger.w(e, TAG) { "No file picker to export with" }
                picking = null
                failed()
                onDone()
            }
        }
    }
}

@Composable
private fun ExportRow(enabled: Boolean, loading: Boolean, onClick: () -> Unit) = MenuRow(
    icon = R.drawable.download,
    label = stringResource(Res.string.menu_export),
    enabled = enabled,
    loading = loading,
    onClick = onClick,
)

//<editor-fold defaultstate="collapsed" desc="Previews">
/** The row for a downloaded song, while its file is prepared, and for one not downloaded. */
@OptIn(ExperimentalMaterial3Api::class)
@ComponentPreviews
@Composable
private fun ExportRowPreview() = PreviewTheme {
    Surface(color = BottomSheetDefaults.ContainerColor) {
        Column {
            ExportRow(enabled = true, loading = false, onClick = {})
            ExportRow(enabled = true, loading = true, onClick = {})
            ExportRow(enabled = false, loading = false, onClick = {})
        }
    }
}
//</editor-fold>
