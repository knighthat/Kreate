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

package me.knighthat.kreate3.ui.screen.account

import android.content.Context
import android.net.ConnectivityManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_clear_all
import me.knighthat.kreate3.composeapp.resources.action_download_all
import me.knighthat.kreate3.composeapp.resources.action_select
import me.knighthat.kreate3.composeapp.resources.action_select_all
import me.knighthat.kreate3.composeapp.resources.dialog_body_download_selected
import me.knighthat.kreate3.composeapp.resources.dialog_body_old_app_downloads_1
import me.knighthat.kreate3.composeapp.resources.dialog_title_download_selected
import me.knighthat.kreate3.composeapp.resources.dialog_title_old_app_downloads
import me.knighthat.kreate3.composeapp.resources.screen_old_app_downloads_hint_selection
import me.knighthat.kreate3.composeapp.resources.screen_old_app_downloads_status_loading
import me.knighthat.kreate3.composeapp.resources.screen_old_app_downloads_status_nothing_found
import me.knighthat.kreate3.composeapp.resources.screen_title_old_app_downloads
import me.knighthat.kreate3.composeapp.resources.semantic_drag_to_move
import me.knighthat.kreate3.composeapp.resources.song
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.playback.isMetered
import me.knighthat.kreate3.ui.component.CoverIcon
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.Tooltip
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.screen.detail.DetailScaffold
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Whether a network is there and it is metered; [isMetered] alone says so with none too. */
private fun Context.isOnMeteredNetwork(): Boolean =
    getSystemService<ConnectivityManager>()?.activeNetwork != null && isMetered()

/** Room the list keeps after its last song for the download button over it. */
private val BUTTON_SPACE = 88.dp

/** Key of the hint's row, no song id has spaces. */
private const val HINT_KEY = "selection hint"

/** Where the hint shows the icon of the download button. */
private const val DOWNLOAD_ICON = "download"

/** Where the hint shows the icon of the drag handle. */
private const val HANDLE_ICON = "handle"

/** Put in the hint's text where an icon goes, characters no translation has in its words. */
private const val DOWNLOAD_MARK = '\uFFFC'
private const val HANDLE_MARK = '\uFFFD'

/**
 * The songs that were downloaded before, to pick the ones to download. A tap picks a song or takes
 * it back. Picked songs go above the others with their covers darkened under a drag handle, which
 * sets the order they download in, the top one first. A floating button, there once a song is
 * picked, asks to confirm, then downloads them and leaves. The back arrow and the system back
 * leave too, downloading nothing and forgetting the list.
 *
 * @param onBack leaves the page
 * @param contentPadding room the list adds after its rows, e.g. so the last one can scroll clear
 * of what floats over the screen
 */
@Composable
fun LegacyDownloadsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: LegacyDownloadsViewModel = koinViewModel(),
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirming by rememberSaveable { mutableStateOf(false) }
    val discard = {
        viewModel.discard()
        onBack()
    }
    BackHandler(onBack = discard)

    LegacyDownloadsContent(
        songs = songs,
        selected = selected,
        loading = loading,
        onBack = discard,
        onToggle = viewModel::toggle,
        onMove = viewModel::move,
        onClear = viewModel::clear,
        onSelectAll = viewModel::selectAll,
        onDownload = { confirming = true },
        modifier = modifier,
        contentPadding = contentPadding,
    )

    if (confirming)
        ConfirmDownloadDialog(
            count = selected.size,
            leavesSome = selected.size < loading.total,
            metered = remember(context) { context.isOnMeteredNetwork() },
            onConfirm = {
                confirming = false
                viewModel.download()
                onBack()
            },
            onDismiss = { confirming = false },
        )
}

@Composable
private fun LegacyDownloadsContent(
    songs: List<MediaItem>,
    selected: List<String>,
    loading: LegacyLoading,
    onBack: () -> Unit,
    onToggle: (String) -> Unit,
    onMove: (from: String, to: String) -> Unit,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    // Picked songs first, in the order they download in, then the others as they were found
    val picked = remember(selected) { selected.toSet() }
    val shown = remember(songs, selected) {
        val byId = songs.associateBy { it.mediaId }
        selected.mapNotNull(byId::get) + songs.filterNot { it.mediaId in picked }
    }

    DetailScaffold(
        title = stringResource(Res.string.screen_title_old_app_downloads),
        onBack = onBack,
        modifier = modifier,
        contentPadding = contentPadding,
        actions = {
            TextButton(onClick = onClear, enabled = selected.isNotEmpty()) {
                Text(stringResource(Res.string.action_clear_all))
            }
            TextButton(onClick = onSelectAll, enabled = selected.size < songs.size) {
                Text(stringResource(Res.string.action_select_all))
            }
        },
        floatingActionButton = {
            if (selected.isNotEmpty()) {
                val description = stringResource(R.string.semantic_download)
                // Above what floats over the screen, like the mini player
                Box(Modifier.padding(bottom = contentPadding.calculateBottomPadding())) {
                    Tooltip(description) {
                        FloatingActionButton(onClick = onDownload) {
                            Icon(
                                painterResource(R.drawable.download),
                                contentDescription = description
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        val listPadding = PaddingValues(
            top = padding.calculateTopPadding(),
            bottom = padding.calculateBottomPadding() + BUTTON_SPACE,
        )
        val listState = rememberLazyListState()
        val haptics = LocalHapticFeedback.current
        val reorder = rememberReorderableLazyListState(listState, listPadding) { from, to ->
            // Their indices count the hint too, the songs are found by key
            val fromId = from.key as? String
            val toId = to.key as? String
            // Only picked songs drag and take a drop
            if (fromId != null && toId != null) {
                onMove(fromId, toId)
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
        val lifted = MaterialTheme.colorScheme.surfaceContainerHighest

        LazyColumn(
            state = listState,
            contentPadding = listPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (songs.isNotEmpty())
                item(key = HINT_KEY) { Hint() }

            // Nothing to show yet: the loading takes the page
            if (songs.isEmpty() && loading.isLoading)
                item(key = "loading") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillParentMaxWidth()
                            .padding(vertical = 96.dp),
                    ) {
                        CircularProgressIndicator()
                        LoadingText(loading)
                    }
                }

            if (loading.failed)
                item(key = "failed") {
                    Text(
                        stringResource(
                            R.string.screen_old_app_downloads_status_failed,
                            stringResource(Res.string.source_ytm)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

            if (songs.isEmpty() && !loading.isLoading && !loading.failed)
                item(key = "empty") {
                    Text(
                        stringResource(Res.string.screen_old_app_downloads_status_nothing_found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                    )
                }

            items(shown, key = { it.mediaId }) { item ->
                val id = item.mediaId
                val isPicked = id in picked
                ReorderableItem(reorder, key = id, enabled = isPicked) { isDragging ->
                    SongItem(
                        item = item,
                        onClick = {
                            // The list would follow the first row in view as it moves away
                            listState.requestScrollToItem(
                                listState.firstVisibleItemIndex,
                                listState.firstVisibleItemScrollOffset,
                            )
                            onToggle(id)
                        },
                        // Opaque, the songs it passes over don't show through it
                        modifier = if (isDragging) Modifier.background(lifted) else Modifier,
                        hasMenu = false,
                        thumbnailOverlay = if (isPicked) {
                            {
                                CoverIcon(
                                    icon = R.drawable.drag_handle,
                                    description = stringResource(Res.string.semantic_drag_to_move),
                                    modifier = Modifier.draggableHandle(
                                        onDragStarted = {
                                            haptics.performHapticFeedback(
                                                HapticFeedbackType.GestureThresholdActivate
                                            )
                                        },
                                    ),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }

            // More songs are coming, seen once the list is scrolled to its end
            if (songs.isNotEmpty() && loading.isLoading)
                item(key = "loading more") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(
                            16.dp,
                            Alignment.CenterHorizontally
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                        LoadingText(loading)
                    }
                }
        }
    }
}

/** How to pick songs and order them, with the icons it names in the text. */
@Composable
private fun Hint() {
    val text = stringResource(
        Res.string.screen_old_app_downloads_hint_selection,
        DOWNLOAD_MARK,
        HANDLE_MARK
    )
    val placeholder = Placeholder(1.2.em, 1.2.em, PlaceholderVerticalAlign.TextCenter)
    Text(
        // A translation may name the icons in another order
        text = buildAnnotatedString {
            for (char in text)
                when (char) {
                    DOWNLOAD_MARK -> appendInlineContent(DOWNLOAD_ICON)
                    HANDLE_MARK -> appendInlineContent(HANDLE_ICON)
                    else -> append(char)
                }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        inlineContent = mapOf(
            DOWNLOAD_ICON to InlineTextContent(placeholder) {
                Icon(
                    painterResource(R.drawable.download),
                    contentDescription = stringResource(R.string.semantic_download),
                )
            },
            // The text already says it's the handle
            HANDLE_ICON to InlineTextContent(placeholder) {
                Icon(painterResource(R.drawable.drag_handle), contentDescription = null)
            },
        ),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun LoadingText(loading: LegacyLoading) = Text(
    stringResource(
        Res.string.screen_old_app_downloads_status_loading,
        loading.found,
        loading.total
    ),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

/**
 * Asks before the [count] picked songs are downloaded.
 *
 * @param leavesSome whether songs of the list aren't picked, they are not offered again
 */
@Composable
private fun ConfirmDownloadDialog(
    count: Int,
    leavesSome: Boolean,
    metered: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = KreateDialog(
    onDismissRequest = onDismiss,
    title = {
        Text(
            stringResource(
                Res.string.dialog_title_download_selected,
                pluralStringResource(Res.plurals.song, count, count)
            )
        )
    },
    text = if (leavesSome || metered) {
        {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (leavesSome)
                    Text(stringResource(Res.string.dialog_body_download_selected))
                if (metered)
                    Text(
                        text = stringResource(Res.string.dialog_body_old_app_downloads_1),
                        color = MaterialTheme.colorScheme.error,
                    )
            }
        }
    } else {
        null
    },
    confirmButton = {
        TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_download)) }
    },
    dismissButton = {
        TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
    },
)

/**
 * Tells how many songs were downloaded before the import or restore and asks what to do. Only the last button
 * closes it, a tap outside or the back button doesn't. On a metered network it warns about the
 * cost.
 */
@Composable
fun LegacyDownloadsDialog(
    count: Int,
    onDownloadAll: () -> Unit,
    onSelect: () -> Unit,
    onSkip: () -> Unit,
) {
    val context = LocalContext.current
    val metered = remember(context) { context.isOnMeteredNetwork() }
    LegacyDownloadsDialog(count, metered, onDownloadAll, onSelect, onSkip)
}

@Composable
private fun LegacyDownloadsDialog(
    count: Int,
    metered: Boolean,
    onDownloadAll: () -> Unit,
    onSelect: () -> Unit,
    onSkip: () -> Unit,
) = KreateDialog(
    onDismissRequest = {},
    title = { Text(stringResource(Res.string.dialog_title_old_app_downloads)) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(
                    R.string.dialog_body_old_app_downloads,
                    pluralStringResource(Res.plurals.song, count, count)
                )
            )
            if (metered)
                Text(
                    text = stringResource(Res.string.dialog_body_old_app_downloads_1),
                    color = MaterialTheme.colorScheme.error,
                )
        }
    },
    // One under the other, three labels don't fit side by side
    confirmButton = {
        Column(horizontalAlignment = Alignment.End) {
            TextButton(onClick = onDownloadAll) { Text(stringResource(Res.string.action_download_all)) }
            TextButton(onClick = onSelect) { Text(stringResource(Res.string.action_select)) }
            TextButton(onClick = onSkip) { Text(stringResource(R.string.action_close)) }
        }
    },
)

//<editor-fold defaultstate="collapsed" desc="Previews">
@ScreenPreviews
@Composable
private fun LegacyDownloadsPreview() = PreviewTheme {
    val songs = previewSongs(Origin.YOUTUBE)
    LegacyDownloadsContent(
        songs = songs,
        selected = listOf(songs[2].mediaId, songs[0].mediaId),
        loading = LegacyLoading(found = songs.size, done = 200, total = 340),
        onBack = {},
        onToggle = {},
        onMove = { _, _ -> },
        onClear = {},
        onSelectAll = {},
        onDownload = {},
    )
}

@ScreenPreviews
@Composable
private fun LegacyDownloadsDialogPreview() = PreviewTheme {
    LegacyDownloadsDialog(
        count = 128,
        metered = false,
        onDownloadAll = {},
        onSelect = {},
        onSkip = {})
}

@ScreenPreviews
@Composable
private fun LegacyDownloadsMeteredDialogPreview() = PreviewTheme {
    LegacyDownloadsDialog(
        count = 128,
        metered = true,
        onDownloadAll = {},
        onSelect = {},
        onSkip = {})
}

@ScreenPreviews
@Composable
private fun ConfirmDownloadDialogPreview() = PreviewTheme {
    ConfirmDownloadDialog(
        count = 12,
        leavesSome = true,
        metered = true,
        onConfirm = {},
        onDismiss = {})
}
//</editor-fold>
