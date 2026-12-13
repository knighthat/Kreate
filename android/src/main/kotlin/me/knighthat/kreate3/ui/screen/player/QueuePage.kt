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

package me.knighthat.kreate3.ui.screen.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_clear
import me.knighthat.kreate3.composeapp.resources.dialog_body_clear_the_queue_1
import me.knighthat.kreate3.composeapp.resources.dialog_body_clear_the_queue_2
import me.knighthat.kreate3.composeapp.resources.dialog_body_clear_the_queue_3
import me.knighthat.kreate3.composeapp.resources.dialog_title_clear_the_queue
import me.knighthat.kreate3.composeapp.resources.semantic_clear_the_queue
import me.knighthat.kreate3.composeapp.resources.semantic_go_to_the_song_playing
import me.knighthat.kreate3.composeapp.resources.semantic_loading_more_songs
import me.knighthat.kreate3.composeapp.resources.semantic_lock_the_order
import me.knighthat.kreate3.composeapp.resources.semantic_remove_from_the_queue
import me.knighthat.kreate3.composeapp.resources.semantic_remove_songs
import me.knighthat.kreate3.composeapp.resources.semantic_stop_removing_songs
import me.knighthat.kreate3.composeapp.resources.semantic_unlock_to_move_songs
import me.knighthat.kreate3.composeapp.resources.snackbar_removed_from_queue
import me.knighthat.kreate3.composeapp.resources.snackbar_turn_shuffle_off
import me.knighthat.kreate3.notification.undoMessage
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.CoverEditOverlay
import me.knighthat.kreate3.ui.component.DownloadButtonsToggle
import me.knighthat.kreate3.ui.component.DownloadCoverOverlay
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.MoreSheetButton
import me.knighthat.kreate3.ui.component.ProvideDownloadProgress
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.clearUndoable
import me.knighthat.kreate3.ui.component.stopUndoable
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/** Key of the row after the last song, where the queue shows that more songs are coming. */
private const val LOADING_KEY = "loading_more"

/** How strongly the song playing stands out from the rest of the queue. */
private const val CURRENT_HIGHLIGHT_ALPHA = 0.16f

/**
 * A song of the queue, [key] tells apart the same song queued more than once.
 *
 * @param index where it is in the queue the controller sent
 */
private data class QueueEntry(val key: String, val item: MediaItem, val index: Int)

/** The queue's songs, the same song counted on each time it comes again. */
private fun List<MediaItem>.toEntries(): List<QueueEntry> {
    val seen = HashMap<String, Int>()
    return mapIndexed { index, item ->
        val count = (seen[item.mediaId] ?: 0) + 1
        seen[item.mediaId] = count
        QueueEntry("${item.mediaId}#$count", item, index)
    }
}

/**
 * Every song of the queue, the one playing highlighted, in the order they play: shuffled while
 * shuffle is on, see [PlaybackController.shuffledOrder]. It opens with that song near the top,
 * the one before it above. Tapping a song plays it. In [mode] the covers turn into handles to
 * drag songs to another place, or into buttons to remove them. While the queue has more to give
 * ([PlaybackController.continuation]), scrolling to its end asks for the next part, with a
 * spinner under the last song until it is there.
 *
 * @param currentIndex where the song playing is in the queue, `-1` when none is
 * @param downloadButtons whether the covers are download buttons ([DownloadCoverOverlay]), never
 * with a [mode] on; their progress comes from a [ProvideDownloadProgress] around the page
 */
@Composable
internal fun QueuePage(
    controller: PlaybackController,
    currentIndex: Int,
    mode: CoverEditMode,
    downloadButtons: Boolean,
    listState: LazyListState,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val queue by controller.queue.collectAsStateWithLifecycle()
    val outlined by Preferences.PLAYER_TEXT_OUTLINE_QUEUE.collectAsStateWithLifecycle()
    val outlineWidth by Preferences.PLAYER_TEXT_OUTLINE_WIDTH.collectAsStateWithLifecycle()
    val continuation by controller.continuation.collectAsStateWithLifecycle()
    val loadingMore by controller.isLoadingMore.collectAsStateWithLifecycle()
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val removedFromQueue = stringResource(Res.string.snackbar_removed_from_queue)
    val shuffledOrder by controller.shuffledOrder.collectAsStateWithLifecycle()
    val queued = remember(queue) { queue.toEntries() }
    // An order that doesn't count the queue's songs is the one before the queue changed, the
    // queue's own shows until the new one comes
    val shown = remember(queued, shuffledOrder) {
        shuffledOrder?.takeIf { it.size == queued.size }?.map(queued::get) ?: queued
    }
    val isShuffledOrder = shown !== queued
    // Changed at once by the finger, the controller follows and the next queue it sends agrees
    var entries by remember(shown) { mutableStateOf(shown) }
    // By key, it stays on the song playing while the songs move around it
    val currentKey = queued.getOrNull(currentIndex)?.key
    // A drag handle keeps the callbacks it was first composed with, they find the song by key
    // in these instead of trusting the index and the list they caught then
    val latestEntries by rememberUpdatedState(entries)

    /**
     * Where [entry] is in the controller's queue, which runs the calls in order. In the queue's
     * order, that is its row once the songs moved or removed here are. In the shuffled one, the
     * songs removed here before it in the queue have moved it up.
     */
    fun positionOf(entry: QueueEntry): Int {
        if (!isShuffledOrder) return latestEntries.indexOfFirst { it.key == entry.key }
        val kept = latestEntries.mapTo(HashSet()) { it.key }
        return entry.index - queued.count { it.index < entry.index && it.key !in kept }
    }

    var dragFrom by remember { mutableIntStateOf(-1) }
    val haptics = LocalHapticFeedback.current
    val reorder = rememberReorderableLazyListState(listState, contentPadding) { from, to ->
        entries = entries.toMutableList().apply { add(to.index, removeAt(from.index)) }
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    val highlight = MaterialTheme.colorScheme.primary.copy(alpha = CURRENT_HIGHLIGHT_ALPHA)
    val lifted = MaterialTheme.colorScheme.surfaceContainerHighest

    // Asked again after each part, the new songs push the row off the screen; a part that failed
    // is asked again once the row comes back
    val endShown by remember(listState) {
        derivedStateOf { listState.layoutInfo.visibleItemsInfo.any { it.key == LOADING_KEY } }
    }
    LaunchedEffect(endShown, continuation, entries.size) {
        if (endShown && continuation != null) controller.loadMore()
    }

    LazyColumn(
        state = listState,
        contentPadding = contentPadding,
        modifier = modifier.fillMaxSize(),
    ) {
        items(entries, key = { it.key }) { entry ->
            ReorderableItem(reorder, key = entry.key) { isDragging ->
                val background = Modifier
                    // Opaque, the songs it passes over don't show through it
                    .then(if (isDragging) Modifier.background(lifted) else Modifier)
                    .then(if (entry.key == currentKey) Modifier.background(highlight) else Modifier)

                SongItem(
                    item = entry.item,
                    onClick = { controller.jumpTo(positionOf(entry)) },
                    modifier = background,
                    hasMenu = false,
                    outlineWidth = if (outlined) outlineWidth else 0,
                    thumbnailOverlay = {
                        CoverEditOverlay(
                            mode = mode,
                            handle = Modifier.draggableHandle(
                                onDragStarted = {
                                    dragFrom = latestEntries.indexOfFirst { it.key == entry.key }
                                    haptics.performHapticFeedback(
                                        HapticFeedbackType.GestureThresholdActivate
                                    )
                                },
                                onDragStopped = {
                                    val to = latestEntries.indexOfFirst { it.key == entry.key }
                                    if (dragFrom >= 0 && to >= 0 && to != dragFrom)
                                        controller.move(dragFrom, to)
                                    dragFrom = -1
                                },
                            ),
                            removeDescription = stringResource(Res.string.semantic_remove_from_the_queue),
                            onRemove = {
                                // Before it leaves the list, which the next tap counts it out of
                                val position = positionOf(entry)
                                entries = entries.filterNot { it.key == entry.key }
                                controller.remove(position)
                                notifier.post {
                                    undoMessage(removedFromQueue) {
                                        controller.add(listOf(entry.item), position)
                                    }
                                }
                            },
                        )
                        DownloadCoverOverlay(entry.item, shown = downloadButtons)
                    },
                )
            }
        }
        if (continuation != null)
            item(key = LOADING_KEY) {
                val description = stringResource(Res.string.semantic_loading_more_songs)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp),
                ) {
                    if (loadingMore)
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(24.dp)
                                .semantics { contentDescription = description },
                        )
                }
            }
    }
}

/**
 * The buttons of [QueuePage]: back to the song playing, the switches of [mode], to move songs
 * and to remove them, one to clear the queue once confirmed, and ⋮, a sheet with Download, which
 * turns the covers into download buttons ([downloadButtons]). At most one of the modes and the
 * download buttons is on, the caller turns the others off.
 *
 * While [isShuffled], songs can't be moved: the page shows the shuffled order they play in,
 * moving would change the queue's own. The button looks off and tapping it says to turn shuffle
 * off first.
 */
@Composable
internal fun QueueButtons(
    controller: PlaybackController,
    mode: CoverEditMode,
    isShuffled: Boolean,
    onModeChange: (CoverEditMode) -> Unit,
    downloadButtons: Boolean,
    onDownloadButtonsChange: (Boolean) -> Unit,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier,
) {
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val turnShuffleOff = stringResource(Res.string.snackbar_turn_shuffle_off)
    val reordering = mode == CoverEditMode.REORDER
    val removing = mode == CoverEditMode.REMOVE
    var confirmClear by remember { mutableStateOf(false) }
    var sheetOpen by remember { mutableStateOf(false) }

    ModeButton(
        R.drawable.my_location,
        stringResource(Res.string.semantic_go_to_the_song_playing),
        isOn = false,
        onClick = onLocate
    )
    ModeButton(
        icon = if (reordering) R.drawable.lock_open else R.drawable.lock,
        description = when {
            isShuffled -> stringResource(Res.string.snackbar_turn_shuffle_off)
            reordering -> stringResource(Res.string.semantic_lock_the_order)
            else -> stringResource(Res.string.semantic_unlock_to_move_songs)
        },
        isOn = reordering,
        dimmed = isShuffled,
        onClick = {
            if (isShuffled)
                notifier.post(turnShuffleOff)
            else
                onModeChange(if (reordering) CoverEditMode.NONE else CoverEditMode.REORDER)
        },
    )
    ModeButton(
        icon = R.drawable.delete,
        description = if (removing) stringResource(Res.string.semantic_stop_removing_songs) else stringResource(
            Res.string.semantic_remove_songs
        ),
        isOn = removing,
        onClick = { onModeChange(if (removing) CoverEditMode.NONE else CoverEditMode.REMOVE) },
    )
    ModeButton(
        icon = R.drawable.clear_all,
        description = stringResource(Res.string.semantic_clear_the_queue),
        isOn = false,
        onClick = { confirmClear = true },
    )
    MoreSheetButton(onClick = { sheetOpen = true })

    if (sheetOpen)
        ConfigSheet(
            onDismiss = { sheetOpen = false },
            actions = null,
            options = {
                DownloadButtonsToggle(downloadButtons) { onDownloadButtonsChange(!downloadButtons) }
            },
        )

    if (confirmClear)
        ClearQueueDialog(
            onDismiss = { confirmClear = false },
            onConfirm = { removeCurrent ->
                confirmClear = false
                onModeChange(CoverEditMode.NONE)
                // Nothing is left to play then, the player closes by itself
                if (removeCurrent)
                    controller.stopUndoable(resources, notifier)
                else
                    controller.clearUndoable(resources, notifier)
            },
        )
}

/**
 * Asks before the queue is cleared. The song playing stays unless the box to remove it too is
 * checked, which says the player stops and closes then.
 *
 * @param onConfirm told whether the song playing goes too
 */
@Composable
private fun ClearQueueDialog(onDismiss: () -> Unit, onConfirm: (removeCurrent: Boolean) -> Unit) {
    var removeCurrent by remember { mutableStateOf(false) }

    KreateDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_title_clear_the_queue)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.dialog_body_clear_the_queue_1))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = removeCurrent,
                            role = Role.Checkbox,
                            onValueChange = { removeCurrent = it },
                        ),
                ) {
                    // The row takes the tap, the box only shows it
                    Checkbox(checked = removeCurrent, onCheckedChange = null)
                    Text(
                        text = stringResource(Res.string.dialog_body_clear_the_queue_2),
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                if (removeCurrent)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.warning),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(Res.string.dialog_body_clear_the_queue_3),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(removeCurrent) }) {
                Text(
                    stringResource(
                        Res.string.action_clear
                    )
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    )
}
