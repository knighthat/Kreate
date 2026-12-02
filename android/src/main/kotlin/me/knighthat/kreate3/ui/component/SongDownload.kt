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

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_remove_from_cache
import me.knighthat.kreate3.composeapp.resources.dialog_body_cached_song_move
import me.knighthat.kreate3.composeapp.resources.dialog_body_cached_song_worse_1
import me.knighthat.kreate3.composeapp.resources.dialog_title_cached_song
import me.knighthat.kreate3.composeapp.resources.menu_download
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.semantic_cached
import me.knighthat.kreate3.composeapp.resources.semantic_downloaded
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.download.DownloadPlan
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.download.SongStorage
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.GlobalPreferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/**
 * Where the songs are kept on the device, by their key ([SongDownloads.key]), see
 * [SongDownloads.songs]. Empty unless provided, like in previews.
 */
val LocalSongStorage = compositionLocalOf<Map<String, SongStorage>> { emptyMap() }

/**
 * Where the song of [item] is kept, `null` for one kept nowhere and for anything not a song of a
 * server or YouTube.
 */
val MediaItem.storage: SongStorage?
    @Composable
    get() {
        val origin = origin?.takeIf { it != Origin.LOCAL } ?: return null
        if (mediaMetadata.isPlayable != true) return null
        return LocalSongStorage.current[SongDownloads.key(origin, mediaId)]
    }

/** The [ItemBadge] of a song downloaded or cached, nothing for any other [storage]. */
@Composable
fun StorageBadge(storage: SongStorage?, size: Dp = BADGE_SIZE) = when (storage) {
    SongStorage.DOWNLOADED ->
        ItemBadge(
            R.drawable.downloaded,
            stringResource(Res.string.semantic_downloaded),
            size = size
        )

    SongStorage.CACHED ->
        ItemBadge(R.drawable.cloud_done, stringResource(Res.string.semantic_cached), size = size)

    SongStorage.DOWNLOADING, SongStorage.PAUSED, null -> Unit
}

/**
 * The download button of the song menu for [item], drawn by [button], with the dialogs it opens.
 * Nothing for a song on the device or anything not a song.
 *
 * Not kept: downloads it. Cached: asks whether to move the copy to the downloads (downloading
 * it again when it is worse than the quality set now) or remove it from the cache. Downloading
 * or downloaded: asks to stop or delete the download. While downloads are off
 * ([GlobalPreferences.MEDIA3_DOWNLOAD_SIZE] is `0`) the button is disabled for a song not kept, and a
 * cached one can only be removed from the cache.
 */
@Composable
internal fun SongDownloadAction(
    item: MediaItem,
    button: @Composable (icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) -> Unit,
) {
    val origin = item.origin?.takeIf { it != Origin.LOCAL } ?: return
    if (item.mediaMetadata.isPlayable != true) return
    val downloads = koinInject<SongDownloads>()
    val songs by downloads.songs.collectAsStateWithLifecycle()
    val storage = songs[SongDownloads.key(origin, item.mediaId)]
    val downloadLimit by GlobalPreferences.MEDIA3_DOWNLOAD_SIZE.collectAsStateWithLifecycle()
    val downloadsOff = downloadLimit <= 0
    val scope = rememberCoroutineScope()
    var plan by remember { mutableStateOf<DownloadPlan?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val title = item.mediaMetadata.title?.toString().orEmpty()

    fun download() = downloads.download(item)

    button(storage.icon, stringResource(storage.labelRes), !downloadsOff || storage != null) {
        when (storage) {
            null -> download()
            SongStorage.CACHED -> scope.launch { plan = downloads.plan(origin, item.mediaId) }
            SongStorage.DOWNLOADING, SongStorage.PAUSED, SongStorage.DOWNLOADED -> deleting = true
        }
    }

    plan?.let {
        CachedSongDialog(
            plan = it,
            qualityLabel = { quality -> stringResource(quality.labelRes(origin)) },
            onDownload = if (downloadsOff) null else ({
                plan = null
                download()
            }),
            onRemove = {
                plan = null
                downloads.removeCached(origin, item.mediaId)
            },
            onDismiss = { plan = null },
        )
    }
    if (deleting)
        DeleteDownloadDialog(
            title = title,
            isRunning = storage == SongStorage.DOWNLOADING || storage == SongStorage.PAUSED,
            onResume = if (storage == SongStorage.PAUSED) {
                {
                    deleting = false
                    downloads.resume(origin, item.mediaId)
                }
            } else {
                null
            },
            onDelete = {
                deleting = false
                downloads.delete(origin, item.mediaId)
            },
            onDismiss = { deleting = false },
        )
}

/** The icon of the download button for a song kept as [this], see [SongDownloadAction]. */
@get:DrawableRes
internal val SongStorage?.icon: Int
    get() = when (this) {
        null -> R.drawable.download
        SongStorage.CACHED -> R.drawable.cloud_done
        SongStorage.DOWNLOADING, SongStorage.PAUSED -> R.drawable.downloading
        SongStorage.DOWNLOADED -> R.drawable.downloaded
    }

/** The label of the download button for a song kept as [this], see [SongDownloadAction]. */
@get:StringRes
internal val SongStorage?.labelRes: Int
    get() = when (this) {
        null -> R.string.menu_shortcut_download
        SongStorage.CACHED -> R.string.menu_shortcut_cached
        SongStorage.DOWNLOADING -> R.string.menu_shortcut_downloading
        SongStorage.PAUSED -> R.string.menu_shortcut_paused
        SongStorage.DOWNLOADED -> R.string.menu_shortcut_downloaded
    }

/** What [this] quality means for the songs of [origin]. */
private fun StreamQuality.labelRes(origin: Origin): Int =
    if (origin == Origin.YOUTUBE) youTubeLabelRes else openSubsonicLabelRes

/**
 * Asks what to do with a cached song: move it to the downloads, or remove it from the cache.
 * When the cached copy is worse than the quality set now, it warns that the song is downloaded
 * again in that quality.
 */
@Composable
private fun CachedSongDialog(
    plan: DownloadPlan,
    qualityLabel: @Composable (StreamQuality) -> String,
    onDownload: (() -> Unit)?,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.dialog_title_cached_song)) },
    text = {
        val cached = plan.cached
        if (plan.movesCache || cached == null) {
            Text(stringResource(Res.string.dialog_body_cached_song_move))
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(Res.string.dialog_body_cached_song_worse_1),
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    stringResource(
                        R.string.dialog_body_cached_song_worse_2,
                        qualityLabel(cached),
                        qualityLabel(plan.quality),
                    )
                )
            }
        }
    },
    confirmButton = {
        DialogButtons(onDismiss) {
            if (onDownload != null)
                TextButton(onClick = onDownload) {
                    Text(
                        stringResource(
                            if (plan.movesCache)
                                R.string.action_move_to_downloads
                            else
                                R.string.action_download
                        )
                    )
                }
            TextButton(onClick = onRemove) {
                Text(stringResource(Res.string.action_remove_from_cache))
            }
        }
    },
)

/**
 * Asks to delete the download of the song called [title], or to stop it while [isRunning]. A
 * paused one can be resumed instead, with [onResume].
 */
@Composable
private fun DeleteDownloadDialog(
    title: String,
    isRunning: Boolean,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    onResume: (() -> Unit)? = null,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = {
        Text(
            stringResource(
                if (isRunning)
                    R.string.dialog_title_stop_download
                else
                    R.string.dialog_title_delete_download
            )
        )
    },
    text = {
        Text(
            stringResource(
                if (isRunning)
                    R.string.dialog_body_stop_download
                else
                    R.string.dialog_body_delete_download,
                stringResource(Res.string.quoted, title),
            )
        )
    },
    confirmButton = {
        DialogButtons(onDismiss) {
            if (onResume != null)
                TextButton(onClick = onResume) { Text(stringResource(R.string.action_resume)) }
            TextButton(onClick = onDelete) {
                Text(
                    stringResource(if (isRunning) R.string.action_stop else R.string.action_delete)
                )
            }
        }
    },
)

/**
 * The [actions] of a dialog one under the other, at its end, the main one first, then Cancel,
 * which calls [onDismiss]. Side by side they wrapped unevenly.
 */
@Composable
private fun DialogButtons(onDismiss: () -> Unit, actions: @Composable () -> Unit) = Column(
    horizontalAlignment = Alignment.End,
    modifier = Modifier.fillMaxWidth(),
) {
    actions()
    TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
}

/**
 * How far each unfinished download is, from 0 to 1, by its song's key ([SongDownloads.key]), see
 * [SongDownloads.progress]. Empty outside [ProvideDownloadProgress] and while it isn't active.
 */
val LocalDownloadProgress = compositionLocalOf<Map<String, Float>> { emptyMap() }

/**
 * Provides [LocalDownloadProgress] to [content] while [active], for the covers of
 * [DownloadCoverOverlay]: the downloads are only polled while they show.
 */
@Composable
internal fun ProvideDownloadProgress(active: Boolean, content: @Composable () -> Unit) {
    val progress = if (active) collectDownloadProgress() else emptyMap()
    CompositionLocalProvider(LocalDownloadProgress provides progress, content = content)
}

@Composable
private fun collectDownloadProgress(): Map<String, Float> {
    val downloads = koinInject<SongDownloads>()
    val progress = remember(downloads) { downloads.progress() }
    return progress.collectAsStateWithLifecycle(emptyMap()).value
}

/**
 * A download button over the cover of [item] while [shown], for [SongItem]'s
 * `thumbnailOverlay`, like the drag handle of [CoverEditOverlay]. Nothing for a song on the
 * device or anything not a song.
 *
 * Not kept or cached: downloads it, moving the cached copy when it is as good as the quality set
 * now, else downloading it again in that quality ([SongDownloads.plan]); off while downloads are
 * off ([GlobalPreferences.MEDIA3_DOWNLOAD_SIZE] is `0`). Downloaded: deletes the download at once.
 * Being downloaded: a ring fills with its progress
 * ([ProvideDownloadProgress]); waiting for its turn: the ring spins; both cancel it. Paused: the
 * ring stands where it stopped, a tap resumes it.
 *
 * @param onCover whether the row shows the cover, which darkens under the button; rows without
 * one (an album's tracks) show the button alone in the colors of the row, like [DragHandle]
 */
@Composable
internal fun BoxScope.DownloadCoverOverlay(
    item: MediaItem,
    shown: Boolean,
    onCover: Boolean = true,
) = AnimatedVisibility(
    visible = shown && item.downloadable,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = Modifier.matchParentSize(),
) {
    SongDownloadCover(item, onCover)
}

/** Whether [this] is a song [DownloadCoverOverlay] has a button for: of a server or YouTube. */
internal val MediaItem.downloadable: Boolean
    get() = origin.let { it != null && it != Origin.LOCAL } && mediaMetadata.isPlayable == true

/**
 * The option of a sheet that turns the songs' covers into download buttons
 * ([DownloadCoverOverlay]), see [ConfigToggle].
 */
@Composable
internal fun DownloadButtonsToggle(
    checked: Boolean,
    enabled: Boolean = true,
    onToggle: () -> Unit,
) = ConfigToggle(
    icon = R.drawable.download,
    label = stringResource(Res.string.menu_download),
    checked = checked,
    enabled = enabled,
    onToggle = onToggle,
)

/** The button of [DownloadCoverOverlay], read from the app. */
@Composable
private fun SongDownloadCover(item: MediaItem, onCover: Boolean) {
    val origin = item.origin?.takeIf { it != Origin.LOCAL } ?: return
    if (item.mediaMetadata.isPlayable != true) return
    val key = SongDownloads.key(origin, item.mediaId)
    val storage = LocalSongStorage.current[key]
    val progress = LocalDownloadProgress.current[key]
    val downloads = koinInject<SongDownloads>()
    val downloadLimit by GlobalPreferences.MEDIA3_DOWNLOAD_SIZE.collectAsStateWithLifecycle()

    DownloadCover(storage, progress, canDownload = downloadLimit > 0, onCover = onCover) {
        when (storage) {
            null, SongStorage.CACHED -> downloads.download(item)
            SongStorage.DOWNLOADING -> downloads.delete(origin, item.mediaId)
            SongStorage.PAUSED -> downloads.resume(origin, item.mediaId)
            SongStorage.DOWNLOADED -> downloads.delete(origin, item.mediaId)
        }
    }
}

/**
 * The cover darkened under what a tap on it does for a song kept as [storage], see
 * [DownloadCoverOverlay].
 *
 * @param progress how far its download is, from 0 to 1, `null` when not known
 * @param canDownload whether downloads are on, the download icon is dimmed and off otherwise
 * @param onCover see [DownloadCoverOverlay]
 */
@Composable
private fun DownloadCover(
    storage: SongStorage?,
    progress: Float?,
    canDownload: Boolean,
    onCover: Boolean = true,
    onClick: () -> Unit,
) {
    val color = if (onCover) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val click = Modifier.clickable(enabled = enabled(storage, canDownload), onClick = onClick)
    Tooltip(downloadDescription(storage)) {
        if (onCover) {
            CoverScrim(click) { DownloadIcon(storage, progress, canDownload, color) }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.small)
                    .then(click),
            ) { DownloadIcon(storage, progress, canDownload, color) }
        }
    }
}

/** Whether the button of a song kept as [storage] takes taps, see [DownloadCover]. */
private fun enabled(storage: SongStorage?, canDownload: Boolean): Boolean =
    canDownload || (storage != null && storage != SongStorage.CACHED)

/** What a tap on the button of a song kept as [storage] does, for accessibility. */
@Composable
private fun downloadDescription(storage: SongStorage?): String = stringResource(
    when (storage) {
        null, SongStorage.CACHED -> R.string.semantic_download
        SongStorage.DOWNLOADING -> R.string.semantic_cancel_download
        SongStorage.PAUSED -> R.string.semantic_resume_download
        SongStorage.DOWNLOADED -> R.string.semantic_delete_download
    }
)

/** What [DownloadCover] shows in [color] in the middle of its button. */
@Composable
private fun DownloadIcon(
    storage: SongStorage?,
    progress: Float?,
    canDownload: Boolean,
    color: Color,
) {
    val description = downloadDescription(storage)
    when (storage) {
        null, SongStorage.CACHED -> Icon(
            painterResource(R.drawable.download),
            contentDescription = description,
            tint = color.copy(alpha = if (canDownload) 1f else DISABLED_ICON_ALPHA),
        )

        SongStorage.DOWNLOADED -> Icon(
            painterResource(R.drawable.delete),
            contentDescription = description,
            tint = color,
        )

        SongStorage.DOWNLOADING, SongStorage.PAUSED -> {
            DownloadRing(if (storage == SongStorage.PAUSED) progress ?: 0f else progress, color)
            Icon(
                painterResource(
                    if (storage == SongStorage.PAUSED)
                        R.drawable.play_arrow
                    else
                        R.drawable.close
                ),
                contentDescription = description,
                tint = color,
                modifier = Modifier.size(RING_ICON_SIZE),
            )
        }
    }
}

/** A ring in [color] filled to [progress] (0 to 1), spinning when it is `null`. */
@Composable
private fun DownloadRing(progress: Float?, color: Color) {
    val track = color.copy(alpha = RING_TRACK_ALPHA)
    if (progress == null) {
        CircularProgressIndicator(
            color = color,
            trackColor = track,
            strokeWidth = RING_STROKE,
            modifier = Modifier.size(RING_SIZE),
        )
    } else {
        // It hears from the downloads about every second, the ring moves between
        val shown by animateFloatAsState(progress, label = "download progress")
        CircularProgressIndicator(
            progress = { shown },
            color = color,
            trackColor = track,
            strokeWidth = RING_STROKE,
            gapSize = 0.dp,
            modifier = Modifier.size(RING_SIZE),
        )
    }
}

/** The size of the ring of a download over a cover, see [DownloadRing]. */
private val RING_SIZE = 36.dp

private val RING_STROKE = 3.dp

/** The size of the icon inside the ring, what a tap does. */
private val RING_ICON_SIZE = 18.dp

/** How much of the ring's track shows under its progress. */
private const val RING_TRACK_ALPHA = 0.3f

/** How much of the download icon shows while downloads are off. */
private const val DISABLED_ICON_ALPHA = 0.38f

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun StorageBadgePreview() = PreviewTheme {
    Surface {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StorageBadge(SongStorage.DOWNLOADED)
            StorageBadge(SongStorage.CACHED)
        }
    }
}

@ComponentPreviews
@Composable
private fun CachedSongDialogPreview() = PreviewTheme {
    CachedSongDialog(
        plan = DownloadPlan(cached = StreamQuality.HIGH, quality = StreamQuality.HIGH),
        qualityLabel = { stringResource(it.youTubeLabelRes) },
        onDownload = {},
        onRemove = {},
        onDismiss = {},
    )
}

/** Downloads are off, the song can only leave the cache. */
@ComponentPreviews
@Composable
private fun CachedSongDownloadsOffDialogPreview() = PreviewTheme {
    CachedSongDialog(
        plan = DownloadPlan(cached = StreamQuality.HIGH, quality = StreamQuality.HIGH),
        qualityLabel = { stringResource(it.youTubeLabelRes) },
        onDownload = null,
        onRemove = {},
        onDismiss = {},
    )
}

@ComponentPreviews
@Composable
private fun CachedSongWorseDialogPreview() = PreviewTheme {
    CachedSongDialog(
        plan = DownloadPlan(cached = StreamQuality.LOW, quality = StreamQuality.HIGH),
        qualityLabel = { stringResource(it.youTubeLabelRes) },
        onDownload = {},
        onRemove = {},
        onDismiss = {},
    )
}

@ComponentPreviews
@Composable
private fun DeleteDownloadDialogPreview() = PreviewTheme {
    DeleteDownloadDialog(title = "Neon Coast", isRunning = false, onDelete = {}, onDismiss = {})
}

@ComponentPreviews
@Composable
private fun PausedDownloadDialogPreview() = PreviewTheme {
    DeleteDownloadDialog(
        title = "Neon Coast",
        isRunning = true,
        onDelete = {},
        onDismiss = {},
        onResume = {},
    )
}

@ComponentPreviews
@Composable
private fun DownloadCoverPreview() = PreviewTheme {
    val songs = previewSongs(Origin.YOUTUBE)
    // Not kept, downloads off, downloaded, being downloaded, waiting, paused
    val states = listOf<Triple<SongStorage?, Float?, Boolean>>(
        Triple(null, null, true),
        Triple(SongStorage.CACHED, null, false),
        Triple(SongStorage.DOWNLOADED, null, true),
        Triple(SongStorage.DOWNLOADING, 0.6f, true),
        Triple(SongStorage.DOWNLOADING, null, true),
        Triple(SongStorage.PAUSED, 0.3f, true),
    )
    Surface {
        Column(modifier = Modifier.width(360.dp)) {
            states.forEachIndexed { index, (storage, progress, canDownload) ->
                SongItem(songs[index % songs.size], onClick = {}, thumbnailOverlay = {
                    DownloadCover(storage, progress, canDownload, onClick = {})
                })
            }
        }
    }
}

/** In rows without covers, like an album's tracks. */
@ComponentPreviews
@Composable
private fun DownloadCoverlessPreview() = PreviewTheme {
    val songs = previewSongs(Origin.YOUTUBE)
    val states = listOf<Pair<SongStorage?, Float?>>(
        null to null,
        SongStorage.DOWNLOADED to null,
        SongStorage.DOWNLOADING to 0.6f,
        SongStorage.DOWNLOADING to null,
    )
    Surface {
        Column(modifier = Modifier.width(360.dp)) {
            states.forEachIndexed { index, (storage, progress) ->
                SongItem(
                    songs[index % songs.size],
                    onClick = {},
                    showThumbnail = false,
                    thumbnailOverlay = {
                        DownloadCover(storage, progress, canDownload = true, onCover = false) {}
                    },
                )
            }
        }
    }
}
//</editor-fold>
