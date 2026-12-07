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

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.screen_history_status_paused
import me.knighthat.kreate3.composeapp.resources.screen_title_history
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.database.model.PeriodSummary
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.ui.component.AddToQueueButton
import me.knighthat.kreate3.ui.component.ConfigButton
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.ItemRowPlaceholder
import me.knighthat.kreate3.ui.component.LabeledIconButton
import me.knighthat.kreate3.ui.component.LoadingBlock
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.PlayAllButton
import me.knighthat.kreate3.ui.component.PlayNextButton
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.QueueActionButton
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SongItem
import me.knighthat.kreate3.ui.component.SongMenuAction
import me.knighthat.kreate3.ui.component.SortOrderButton
import me.knighthat.kreate3.ui.component.asString
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.playTapped
import me.knighthat.kreate3.ui.component.previewSongs
import me.knighthat.kreate3.ui.component.queue
import me.knighthat.kreate3.ui.screen.detail.DetailScaffold
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import java.util.TimeZone
import kotlin.random.Random
import kotlin.random.nextInt
import kotlin.time.Duration.Companion.minutes

/**
 * The songs the active user played, every play a row, most recent first, in groups by how long
 * ago under headers that stay on top while their group scrolls. A tap plays the song and the ones
 * below it in its group.
 *
 * @param contentPadding room the list adds after its rows, e.g. so the last one can scroll clear
 * of what floats over the screen
 */
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: HistoryViewModel = koinViewModel(),
) {
    val entries = viewModel.entries.collectAsLazyPagingItems()
    val summaries by viewModel.summaries.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val selected by viewModel.origins.collectAsStateWithLifecycle()
    val range by viewModel.range.collectAsStateWithLifecycle()
    val newestFirst by viewModel.newestFirst.collectAsStateWithLifecycle()
    val paused by Preferences.PLAYBACK_HISTORY_PAUSED.state.collectAsStateWithLifecycle()

    val playback = koinInject<PlaybackController>()
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    // The group (`null` for every group) and action still getting their songs
    var waiting by remember { mutableStateOf<Pair<Int?, QueueAction>?>(null) }

    HistoryContent(
        entries = entries,
        summaries = summaries,
        choices = choices,
        selected = selected,
        range = range,
        newestFirst = newestFirst,
        paused = paused,
        onBack = onBack,
        onToggleOrigin = viewModel::toggleOrigin,
        onPickRange = viewModel::pickRange,
        onToggleOrder = viewModel::toggleOrder,
        onResume = { Preferences.PLAYBACK_HISTORY_PAUSED.update(false) },
        onPlay = { row ->
            scope.launch {
                val songs = viewModel.songsFrom(row)
                // A group can be long, the controller can be called from any thread
                withContext(Dispatchers.Default) {
                    playback.playTapped(resources, row.item, songs, radio = false)
                }?.let(notifier::post)
            }
        },
        waiting = waiting,
        onQueue = { action, period ->
            // One at a time, a second tap would queue the songs twice
            if (waiting == null)
                scope.launch {
                    waiting = period to action
                    try {
                        val songs = viewModel.songs(period)
                        withContext(Dispatchers.Default) {
                            playback.queue(
                                resources,
                                action,
                                songs
                            )
                        }
                            ?.let(notifier::post)
                    } finally {
                        waiting = null
                    }
                }
        },
        onDelete = { viewModel.delete(it, notifier::post) },
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

/**
 * @param summaries how much was played in each group, by its index
 * @param onPlay plays the song of a row followed by the ones below it in its group
 * @param waiting the group (`null` for every group) and action still getting their songs
 * @param onQueue does an action with the songs of a group, of every group for `null`
 */
@Composable
private fun HistoryContent(
    entries: LazyPagingItems<HistoryEntry>,
    summaries: Map<Int, PeriodSummary>,
    choices: List<Origin>,
    selected: OriginChoice,
    range: HistoryRange?,
    newestFirst: Boolean,
    paused: Boolean,
    onBack: () -> Unit,
    onToggleOrigin: (Origin) -> Unit,
    onPickRange: (HistoryRange?) -> Unit,
    onToggleOrder: () -> Unit,
    onResume: () -> Unit,
    onPlay: (HistoryRow) -> Unit,
    waiting: Pair<Int?, QueueAction>?,
    onQueue: (QueueAction, period: Int?) -> Unit,
    onDelete: (HistoryRow) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val resources = LocalResources.current
    val filtered = range != null || !selected.isEmpty
    val empty = entries.loadState.refresh is LoadState.NotLoading && entries.itemCount == 0
    // Nothing to show until the first page is in
    val loadingFirstPage = entries.loadState.refresh is LoadState.Loading && entries.itemCount == 0
    val placeholders = rememberPlaceholderGroups()
    val listState = rememberLazyListState()

    // Another order or filter starts at the top, coming back to the page keeps the place
    val query = if (entries.itemCount > 0) entries.peek(0)?.query else null
    var shownQuery by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(query) {
        if (query == null || query == shownQuery) return@LaunchedEffect
        if (shownQuery != null) listState.scrollToItem(0)
        shownQuery = query
    }
    var options by rememberSaveable { mutableStateOf(false) }

    if (options)
        HistorySheet(
            choices = choices,
            selected = selected,
            range = range,
            onToggleOrigin = onToggleOrigin,
            onPickRange = onPickRange,
            onQueue = { onQueue(it, null) },
            onDismiss = { options = false },
        )

    DetailScaffold(
        title = stringResource(Res.string.screen_title_history),
        onBack = onBack,
        modifier = modifier,
        contentPadding = contentPadding,
        actions = {
            SortOrderButton(newestFirst, onToggleOrder)
            ConfigButton({ options = true })
        },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (paused)
                    item(key = "paused") { PausedBanner(onResume) }

                if (loadingFirstPage)
                    placeholderGroups(placeholders)

                if (empty)
                    item(key = "empty") {
                        Text(
                            stringResource(
                                if (filtered)
                                    R.string.screen_history_status_no_matches
                                else
                                    R.string.status_nothing_played
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillParentMaxSize()
                                .wrapContentSize(Alignment.Center),
                        )
                    }

                for (index in 0 until entries.itemCount) {
                    when (val entry = entries.peek(index)) {
                        is HistoryHeader -> stickyHeader(key = "${entry.query}:header:${entry.period}") {
                            GroupHeader(
                                bucket = entry.bucket,
                                summary = summaries[entry.period],
                                waiting = waiting?.takeIf { it.first == entry.period }?.second,
                                onQueue = { onQueue(it, entry.period) },
                            )
                        }

                        is HistoryRow -> item(key = "${entry.query}:${entry.playId}") {
                            // Reading the row loads the pages around it
                            val row = entries[index] as? HistoryRow ?: entry
                            SongItem(
                                item = row.item,
                                onClick = { onPlay(row) },
                                menuActions = listOf(
                                    SongMenuAction(
                                        resources.getString(R.string.menu_delete_from_history),
                                        R.drawable.delete,
                                    ) { onDelete(row) }
                                ),
                                trailing = {
                                    Text(row.time, style = MaterialTheme.typography.labelMedium)
                                },
                            )
                        }

                        null -> item { entries[index] }
                    }
                }
            }
        }
    }
}

/**
 * How long ago [bucket] is, with how many plays and songs, then for how long, of [summary] in a
 * subtitle line of a `ListItem`, with the quick actions of the group as its trailing content.
 */
@Composable
private fun GroupHeader(
    bucket: HistoryBucket,
    summary: PeriodSummary?,
    waiting: QueueAction?,
    onQueue: (QueueAction) -> Unit,
) {
    val resources = LocalResources.current
    val label = when (bucket.period) {
        HistoryPeriod.TODAY -> resources.getString(R.string.section_header_today)
        HistoryPeriod.YESTERDAY -> resources.getString(R.string.section_header_yesterday)
        HistoryPeriod.DAYS -> resources.ago(R.plurals.day, bucket.count)
        HistoryPeriod.WEEKS -> resources.ago(R.plurals.week, bucket.count)
        HistoryPeriod.MONTHS -> resources.ago(R.plurals.month, bucket.count)
        HistoryPeriod.YEARS -> resources.ago(R.plurals.year, bucket.count)
    }
    // Known once its query answers, the group's songs may not all be loaded
    val counts = summary?.let {
        listOf(
            resources.getQuantityString(R.plurals.play, it.plays, it.plays),
            resources.getQuantityString(R.plurals.song, it.songs, it.songs),
        ).joinToString(" · ")
    }
    val duration = summary?.let { timeSpent(it.timeSpent).asString() }

    GroupHeaderShell(
        label = label,
        supporting = if (counts != null && duration != null) {
            {
                Column {
                    Text(counts, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(duration, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            null
        },
    ) {
        PlayAllButton(
            { onQueue(QueueAction.PLAY) },
            loading = waiting == QueueAction.PLAY
        )
        PlayNextButton(
            { onQueue(QueueAction.PLAY_NEXT) },
            loading = waiting == QueueAction.PLAY_NEXT
        )
        AddToQueueButton(
            { onQueue(QueueAction.ENQUEUE) },
            loading = waiting == QueueAction.ENQUEUE
        )
    }
}

/**
 * The look of a group's header: [label], an optional [supporting] subtitle and [actions] after
 * them, over the background the rows scroll under, with a hairline below.
 */
@Composable
private fun GroupHeaderShell(
    label: String,
    supporting: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
) {
    // Rows scroll under it
    Column(Modifier.background(MaterialTheme.colorScheme.background)) {
        ListItem(
            supportingContent = supporting,
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                supportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier.padding(top = HEADER_TOP_PADDING),
        ) {
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        HorizontalDivider(
            thickness = Dp.Hairline,
            color = MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

/**
 * Stands in for a group's header while the first page loads: its [label], bars where the
 * subtitle goes and the quick actions, off.
 */
@Composable
private fun GroupHeaderPlaceholder(label: String) =
    GroupHeaderShell(
        label = label,
        supporting = {
            Column(
                // Two lines of the subtitle's height, so the real one doesn't move the rows
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 4.dp, bottom = 7.dp),
            ) {
                LoadingBlock(Modifier.size(width = 112.dp, height = 12.dp))
                LoadingBlock(Modifier.size(width = 72.dp, height = 12.dp))
            }
        },
    ) {
        QueueActionButton(QueueAction.PLAY, {}, enabled = false)
        QueueActionButton(QueueAction.PLAY_NEXT, {}, enabled = false)
        QueueActionButton(QueueAction.ENQUEUE, {}, enabled = false)
    }

/** A group of [PlaceholderGroup.rows] song placeholders under a header reading [label]. */
private data class PlaceholderGroup(val label: String, val rows: Int)

/**
 * The groups that stand in for the list while its first page loads: today, yesterday, this week
 * and a week ago, each with 3 to 10 rows picked at random once.
 */
@Composable
private fun rememberPlaceholderGroups(): List<PlaceholderGroup> {
    val resources = LocalResources.current
    return remember(resources) {
        listOf(
            resources.getString(R.string.section_header_today),
            resources.getString(R.string.section_header_yesterday),
            resources.getString(R.string.section_header_this_week),
            resources.ago(R.plurals.week, 1),
        ).map { PlaceholderGroup(it, Random.nextInt(PLACEHOLDER_ROWS)) }
    }
}

/** Rows a placeholder group has, 3 to 10. */
private val PLACEHOLDER_ROWS = 3..10

private fun LazyListScope.placeholderGroups(groups: List<PlaceholderGroup>) =
    groups.forEachIndexed { group, (label, rows) ->
        item(key = "placeholder:header:$group") {
            Box(Modifier.animateItem()) { GroupHeaderPlaceholder(label) }
        }
        items(rows, key = { "placeholder:row:$group:$it" }) {
            ItemRowPlaceholder(Modifier.animateItem())
        }
    }

/** Room above a [GroupHeader], setting a group apart from the rows of the one before. */
private val HEADER_TOP_PADDING = 16.dp

/** History is paused: new plays aren't added until [onResume]. */
@Composable
private fun PausedBanner(onResume: () -> Unit) =
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(
                MaterialTheme.colorScheme.secondaryContainer,
                RoundedCornerShape(12.dp)
            )
            .padding(start = 16.dp, end = 8.dp),
    ) {
        Text(
            stringResource(Res.string.screen_history_status_paused),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onResume) { Text(stringResource(R.string.action_resume)) }
    }

/**
 * What can be done with the history shown, in a sheet: Play all, Play next, Add to queue and
 * Shuffle as a row of buttons, then the origins to show and the days, by a preset or on the
 * calendar. A filter applies as soon as it's picked; a range on the calendar once its
 * last day is.
 */
@Composable
private fun HistorySheet(
    choices: List<Origin>,
    selected: OriginChoice,
    range: HistoryRange?,
    onToggleOrigin: (Origin) -> Unit,
    onPickRange: (HistoryRange?) -> Unit,
    onQueue: (QueueAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val now = remember { System.currentTimeMillis() }
    val zone = remember { TimeZone.getDefault() }
    val presets = remember(now, zone) {
        HistoryRangePreset.entries.map { RangePreset(it.labelRes, it.range(now, zone)) }
    }

    ConfigSheet(
        onDismiss = onDismiss,
        actions = { close ->
            @Composable
            fun Action(
                @DrawableRes icon: Int,
                @StringRes label: Int,
                @StringRes description: Int,
                onClick: () -> Unit,
            ) = LabeledIconButton(
                icon,
                stringResource(label),
                description = stringResource(description),
                onClick = onClick,
            )

            Action(
                R.drawable.play_arrow,
                R.string.menu_shortcut_play,
                R.string.semantic_play_displayed_songs,
            ) { close { onQueue(QueueAction.PLAY) } }
            Action(
                R.drawable.queue_play_next,
                R.string.menu_shortcut_add_next,
                R.string.semantic_add_songs_to_play_next,
            ) { close { onQueue(QueueAction.PLAY_NEXT) } }
            Action(
                R.drawable.playlist_add,
                R.string.menu_shortcut_add_last,
                R.string.semantic_add_songs_to_end_of_queue,
            ) { close { onQueue(QueueAction.ENQUEUE) } }
            Action(
                R.drawable.shuffle,
                R.string.menu_shortcut_shuffle,
                R.string.semantic_shuffle_displayed_songs,
            ) { close { onQueue(QueueAction.SHUFFLE) } }
        },
        options = {
            OriginFilter(choices, selected, onToggleOrigin)
            DateRangeFilter(range, presets, onPickRange)
        },
    )
}

private fun Resources.ago(plural: Int, count: Int): String =
    getString(R.string.status_ago, getQuantityString(plural, count, count))

@ScreenPreviews
@Composable
private fun HistoryPreview() = PreviewTheme {
    val songs = previewSongs()
    fun row(period: Int, index: Int, time: String) =
        HistoryRow(period, index.toLong(), songs[index % songs.size], time, query = 1)

    HistoryContent(
        entries = flowOf(
            PagingData.from(
                listOf(
                    HistoryHeader(0, HistoryBucket(HistoryPeriod.TODAY, 0), query = 1),
                    row(0, 0, "9:41 PM"),
                    row(0, 1, "7:30 PM"),
                    row(0, 2, "6:02 PM"),
                    HistoryHeader(1, HistoryBucket(HistoryPeriod.WEEKS, 2), query = 1),
                    row(1, 3, "8:01 PM"),
                    row(1, 4, "9:12 AM"),
                )
            )
        ).collectAsLazyPagingItems(),
        summaries = mapOf(
            0 to PeriodSummary(0, 3, 2, 18.minutes),
            1 to PeriodSummary(1, 2, 2, 72.minutes),
        ),
        choices = listOf(Origin.LOCAL, Origin.YOUTUBE),
        selected = OriginChoice(),
        range = null,
        newestFirst = true,
        paused = true,
        onBack = {},
        onToggleOrigin = {},
        onPickRange = {},
        onToggleOrder = {},
        onResume = {},
        onPlay = {},
        waiting = null,
        onQueue = { _, _ -> },
        onDelete = {},
    )
}

@ScreenPreviews
@Composable
private fun HistoryLoadingPreview() = PreviewTheme {
    HistoryContent(
        // Never answers, so the first page is still loading
        entries = flow<PagingData<HistoryEntry>> { awaitCancellation() }
            .collectAsLazyPagingItems(),
        summaries = emptyMap(),
        choices = listOf(Origin.LOCAL, Origin.YOUTUBE),
        selected = OriginChoice(),
        range = null,
        newestFirst = true,
        paused = false,
        onBack = {},
        onToggleOrigin = {},
        onPickRange = {},
        onToggleOrder = {},
        onResume = {},
        onPlay = {},
        waiting = null,
        onQueue = { _, _ -> },
        onDelete = {},
    )
}
