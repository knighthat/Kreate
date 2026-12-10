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

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.dialog_title_delete_all_downloads
import me.knighthat.kreate3.composeapp.resources.menu_delete_all
import me.knighthat.kreate3.composeapp.resources.screen_downloaded_hint_search
import me.knighthat.kreate3.composeapp.resources.screen_home_hint_sort
import me.knighthat.kreate3.composeapp.resources.screen_title_downloaded
import me.knighthat.kreate3.composeapp.resources.section_header_in_progress
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.download.DownloadStage
import me.knighthat.kreate3.download.DownloadWait
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.ConfigButton
import me.knighthat.kreate3.ui.component.ConfigEntry
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.LabeledIconButton
import me.knighthat.kreate3.ui.component.ListOrderButton
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.RequirementChip
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SectionTitle
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.SortSheet
import me.knighthat.kreate3.ui.component.StorageUsage
import me.knighthat.kreate3.ui.component.StorageUse
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.previewItem
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.rememberQueueActions
import me.knighthat.kreate3.ui.component.rememberSongTap
import me.knighthat.kreate3.ui.screen.detail.DetailScaffold
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The songs the active user downloaded whole, most recently downloaded first, under the room
 * the downloads take and the downloads not whole yet. A tap plays the list from the song.
 *
 * @param onOpenQueue opens every download not whole yet, see [DownloadQueueScreen]
 * @param contentPadding room the list adds after its rows, e.g. so the last one can scroll clear
 * of what floats over the screen
 */
@Composable
fun DownloadedScreen(
    onBack: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: DownloadedViewModel = koinViewModel(),
) {
    val songs by viewModel.songs.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val selected by viewModel.origins.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val reversed by viewModel.reversed.collectAsStateWithLifecycle()
    val disliked by viewModel.disliked.collectAsStateWithLifecycle()
    val hiddenByDisliked by viewModel.hiddenByDisliked.collectAsStateWithLifecycle()
    val storage by viewModel.storage.collectAsStateWithLifecycle()
    val unfinished by viewModel.unfinished.collectAsStateWithLifecycle()
    val waitingFor by viewModel.waitingFor.collectAsStateWithLifecycle()

    val shown: suspend () -> List<MediaItem> = { viewModel.songs.value.orEmpty().map { it.item } }
    val onPlay = rememberSongTap(radio = null, songs = shown)

    DownloadedContent(
        songs = songs,
        choices = choices,
        selected = selected,
        sort = sort,
        reversed = reversed,
        onSortChange = viewModel::pickSort,
        disliked = disliked,
        hiddenByDisliked = hiddenByDisliked,
        storage = storage,
        unfinished = unfinished,
        waitingFor = waitingFor,
        onBack = onBack,
        onOpenQueue = onOpenQueue,
        onToggleOrigin = viewModel::toggleOrigin,
        query = query,
        onQueryChange = viewModel.search::type,
        fuzzy = fuzzy,
        onFuzzyChange = viewModel.search::setFuzzy,
        minChars = minChars,
        onToggleOrder = viewModel::toggleOrder,
        onToggleDisliked = viewModel::toggleDisliked,
        onPlay = { onPlay(it.item) },
        onQueue = rememberQueueActions(shown),
        onDeleteAll = viewModel::deleteAll,
        unfinishedActions = unfinishedActions(viewModel),
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

@Composable
private fun DownloadedContent(
    songs: List<DownloadedRow>?,
    choices: List<Origin>,
    selected: OriginChoice,
    sort: List<DownloadedSort>,
    reversed: Boolean,
    onSortChange: (List<DownloadedSort>) -> Unit,
    disliked: Requirement,
    hiddenByDisliked: Boolean,
    storage: StorageUse?,
    unfinished: List<UnfinishedRow>,
    waitingFor: DownloadWait?,
    onBack: () -> Unit,
    onOpenQueue: () -> Unit,
    onToggleOrigin: (Origin) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    minChars: Int,
    onToggleOrder: () -> Unit,
    onToggleDisliked: () -> Unit,
    onPlay: (DownloadedRow) -> Unit,
    onQueue: (QueueAction) -> Unit,
    onDeleteAll: () -> Unit,
    unfinishedActions: UnfinishedActions,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    // Delete all and the empty text speak of what's shown while some songs are hidden
    val filtered = !selected.isEmpty || hiddenByDisliked || query.isNotBlank()
    val listState = rememberLazyListState()

    // Another order or filter starts at the top, coming back to the page keeps the place
    val shownFilter = "$sort $reversed $selected $disliked ${query.trim()}"
    var shownQuery by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(shownFilter) {
        if (shownQuery != null && shownQuery != shownFilter) listState.scrollToItem(0)
        shownQuery = shownFilter
    }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var configuring by rememberSaveable { mutableStateOf(false) }
    var sorting by rememberSaveable { mutableStateOf(false) }

    if (confirmDelete)
        DeleteAllDownloadsDialog(
            filtered = filtered,
            onConfirm = {
                confirmDelete = false
                onDeleteAll()
            },
            onDismiss = { confirmDelete = false },
        )

    DetailScaffold(
        title = stringResource(Res.string.screen_title_downloaded),
        onBack = onBack,
        modifier = modifier,
        contentPadding = contentPadding,
        actions = {
            ListOrderButton(reversed, onToggleOrder, onLongClick = { sorting = true })
            if (songs != null) ConfigButton({ configuring = true })
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding(),
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            storage?.let {
                item(key = "storage") {
                    StorageUsage(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }

            if (unfinished.isNotEmpty()) {
                // The ones downloaded and the next in line, the rest are on the queue's own screen
                val next = unfinished.firstOrNull { it.download.stage == DownloadStage.QUEUED }
                val running = unfinished
                    .filter { it.download.stage == DownloadStage.DOWNLOADING || it === next }
                    .ifEmpty { unfinished.take(1) }
                item(key = "in progress") {
                    SectionTitle(
                        stringResource(Res.string.section_header_in_progress),
                        onSeeMore = onOpenQueue.takeIf { running.size < unfinished.size },
                    )
                }
                waitingFor?.let { item(key = "waiting") { WaitingLine(it) } }
                items(running, key = { "unfinished:${it.download.item.mediaId}" }) {
                    UnfinishedItem(it, unfinishedActions, showBadges = true)
                }
            }

            // Where the source chips used to be, above the songs; nothing to search without any
            if (songs != null && (songs.isNotEmpty() || filtered))
                item(key = "search") {
                    FilterField(
                        text = query,
                        onTextChange = onQueryChange,
                        fuzzy = fuzzy,
                        onFuzzyChange = onFuzzyChange,
                        minChars = minChars,
                        hint = stringResource(Res.string.screen_downloaded_hint_search),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

            if (songs?.isEmpty() == true)
                item(key = "empty") {
                    Text(
                        stringResource(
                            if (filtered)
                                R.string.screen_downloaded_status_no_matches
                            else
                                R.string.screen_downloaded_status_nothing_downloaded
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                    )
                }

            items(songs.orEmpty(), key = { it.item.mediaId }) { row ->
                SongItem(
                    item = row.item,
                    onClick = { onPlay(row) },
                    trailing = { Text(row.file, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
    }

    if (sorting)
        SortSheet(
            choices = DownloadedSort.entries,
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            label = DownloadedSort::labelRes,
            icon = DownloadedSort::icon,
            hint = Res.string.screen_home_hint_sort,
        )

    if (configuring)
        DownloadedSheet(
            hasSongs = !songs.isNullOrEmpty(),
            choices = choices,
            origins = selected,
            onToggleOrigin = onToggleOrigin,
            disliked = disliked,
            onQueue = onQueue,
            onDeleteAll = { confirmDelete = true },
            onToggleDisliked = onToggleDisliked,
            onDismiss = { configuring = false },
        )
}

/**
 * The quick actions on the songs shown, the sources shown and the Disliked chip, then Delete all
 * as a row.
 */
@Composable
private fun DownloadedSheet(
    hasSongs: Boolean,
    choices: List<Origin>,
    origins: OriginChoice,
    onToggleOrigin: (Origin) -> Unit,
    disliked: Requirement,
    onQueue: (QueueAction) -> Unit,
    onDeleteAll: () -> Unit,
    onToggleDisliked: () -> Unit,
    onDismiss: () -> Unit,
) = ConfigSheet(
    onDismiss = onDismiss,
    filters = sheetFilters(choices, origins, onToggleOrigin) {
        RequirementChip(
            R.drawable.thumb_down,
            stringResource(R.string.menu_disliked),
            disliked,
            onToggleDisliked,
        )
    },
    actions = { close ->
        @Composable
        fun Queue(
            @DrawableRes icon: Int,
            @StringRes label: Int,
            @StringRes description: Int,
            action: QueueAction,
        ) = LabeledIconButton(
            icon,
            stringResource(label),
            description = stringResource(description),
            enabled = hasSongs,
        ) { close { onQueue(action) } }

        Queue(
            R.drawable.play_arrow,
            R.string.menu_shortcut_play,
            R.string.semantic_play_displayed_songs,
            QueueAction.PLAY,
        )
        Queue(
            R.drawable.shuffle,
            R.string.menu_shortcut_shuffle,
            R.string.semantic_shuffle_displayed_songs,
            QueueAction.SHUFFLE,
        )
        Queue(
            R.drawable.queue_play_next,
            R.string.menu_shortcut_add_next,
            R.string.semantic_add_songs_to_play_next,
            QueueAction.PLAY_NEXT,
        )
        Queue(
            R.drawable.playlist_add,
            R.string.menu_shortcut_add_last,
            R.string.semantic_add_songs_to_end_of_queue,
            QueueAction.ENQUEUE,
        )
    },
    lastEntries = { close ->
        ConfigEntry(
            R.drawable.delete,
            stringResource(Res.string.menu_delete_all),
            enabled = hasSongs,
        ) { close(onDeleteAll) }
    },
)

@Composable
private fun DeleteAllDownloadsDialog(
    filtered: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) = KreateDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.dialog_title_delete_all_downloads)) },
    text = {
        Text(
            stringResource(
                if (filtered)
                    R.string.dialog_body_delete_all_downloads_shown
                else
                    R.string.dialog_body_delete_all_downloads
            )
        )
    },
    confirmButton = {
        TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete)) }
    },
    dismissButton = {
        TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
    },
)

@ScreenPreviews
@Composable
private fun DownloadedPreview() = PreviewTheme {
    DownloadedSample(
        StorageUse(
            1_400_000_000, 2_900_000_000, 4_000_000_000, 4_000_000_000,
            "1.4 GB", "2.9 GB", "4.0 GB",
        )
    )
}

/** Only this user's downloads take room, see [StorageUse.shared]. */
@ScreenPreviews
@Composable
private fun DownloadedAloneProfilePreview() = PreviewTheme {
    DownloadedSample(
        StorageUse(
            1_400_000_000, 1_400_000_000, 4_000_000_000, 4_000_000_000,
            "1.4 GB", "1.4 GB", "4.0 GB",
        )
    )
}

@Composable
private fun DownloadedSample(storage: StorageUse) {
    val files = listOf("8.4 MB · High", "6.1 MB · High", "3.2 MB · Low", "41 MB · Original")
    val rows = (previewSongs() + previewSongs(Origin.YOUTUBE)).mapIndexed { index, item ->
        // A disliked song shows only with its toggle on, marked by its badge
        val disliked = index == 2
        DownloadedRow(
            if (disliked) {
                previewItem(
                    "A disliked song",
                    "Artist · Album",
                    origin = Origin.OPEN_SUBSONIC,
                    mediaType = MediaMetadata.MEDIA_TYPE_MUSIC,
                    disliked = true,
                )
            } else {
                item
            },
            files[index % files.size],
            disliked,
        )
    }

    DownloadedContent(
        songs = rows,
        choices = listOf(Origin.OPEN_SUBSONIC, Origin.YOUTUBE),
        selected = OriginChoice(),
        sort = listOf(DownloadedSort.DOWNLOADED_AT),
        reversed = true,
        onSortChange = {},
        disliked = Requirement.NEUTRAL,
        hiddenByDisliked = false,
        storage = storage,
        unfinished = previewUnfinished().take(3),
        waitingFor = null,
        onBack = {},
        onOpenQueue = {},
        onToggleOrigin = {},
        query = "",
        onQueryChange = {},
        fuzzy = true,
        onFuzzyChange = {},
        minChars = 3,
        onToggleOrder = {},
        onToggleDisliked = {},
        onPlay = {},
        onQueue = {},
        onDeleteAll = {},
        unfinishedActions = UnfinishedActions({}, {}),
    )
}
