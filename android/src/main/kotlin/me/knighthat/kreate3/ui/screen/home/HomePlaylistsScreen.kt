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

package me.knighthat.kreate3.ui.screen.home

import android.content.res.Resources
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_look_up
import me.knighthat.kreate3.composeapp.resources.action_search
import me.knighthat.kreate3.composeapp.resources.action_skip
import me.knighthat.kreate3.composeapp.resources.dialog_title_look_up_songs
import me.knighthat.kreate3.composeapp.resources.dialog_title_search_songs
import me.knighthat.kreate3.composeapp.resources.menu_create_playlist
import me.knighthat.kreate3.composeapp.resources.menu_import_from_file
import me.knighthat.kreate3.composeapp.resources.menu_monthly
import me.knighthat.kreate3.composeapp.resources.menu_shortcut_random
import me.knighthat.kreate3.composeapp.resources.screen_home_hint_sort
import me.knighthat.kreate3.composeapp.resources.screen_playlists_hint_search
import me.knighthat.kreate3.composeapp.resources.screen_title_playlists
import me.knighthat.kreate3.composeapp.resources.semantic_open_random_playlist
import me.knighthat.kreate3.composeapp.resources.semantic_play_random_playlist
import me.knighthat.kreate3.composeapp.resources.snackbar_nothing_to_pick_playlists
import me.knighthat.kreate3.composeapp.resources.song
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.constant.QueueAction
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistListSort
import me.knighthat.kreate3.playlist.CreatedPlaylist
import me.knighthat.kreate3.playlist.ImportStep
import me.knighthat.kreate3.playlist.ImportingPlaylist
import me.knighthat.kreate3.playlist.SearchCount
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.source.youtube.searchTime
import me.knighthat.kreate3.ui.component.ConfigEntry
import me.knighthat.kreate3.ui.component.ConfigSheet
import me.knighthat.kreate3.ui.component.FilterField
import me.knighthat.kreate3.ui.component.ImportingPlaylistItem
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.LabeledIconButton
import me.knighthat.kreate3.ui.component.ListOrderButton
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.PendingPlaylistItem
import me.knighthat.kreate3.ui.component.PlaylistItem
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.RequirementChip
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SortSheet
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.previewPlaylists
import me.knighthat.kreate3.ui.component.rememberQueueActions
import me.knighthat.kreate3.ui.screen.account.sheetFilters
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes


private const val PLAYLIST_ITEM_SIZE = 220

/** Types a playlist file may have: CSV, which some file managers call plain text. */
private val PLAYLIST_FILE_TYPES =
    arrayOf("text/csv", "text/comma-separated-values", "application/csv", "text/plain")

/**
 * Every playlist of the active user, as many to a row as fit.
 */
@Composable
fun HomePlaylistsScreen(
    onOpen: (MediaItem) -> Unit,
    onCreate: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: HomePlaylistsViewModel = koinViewModel(),
) {
    val pulling by viewModel.pulling.collectAsStateWithLifecycle()
    val choices by viewModel.filter.choices.collectAsStateWithLifecycle()
    val origins by viewModel.filter.choice.collectAsStateWithLifecycle()
    val query by viewModel.search.text.collectAsStateWithLifecycle()
    val shown by viewModel.shown.collectAsStateWithLifecycle()
    val fuzzy by viewModel.search.fuzzy.collectAsStateWithLifecycle()
    val minChars by Preferences.FUZZY_SEARCH_MIN_CHARS.collectAsStateWithLifecycle()
    val offersMonthly by viewModel.offersMonthly.collectAsStateWithLifecycle()
    val monthly by viewModel.monthly.collectAsStateWithLifecycle()
    val playRandom = rememberQueueActions(viewModel::randomSongs)
    val notifier = LocalNotifier.current
    val nothingToPick = stringResource(Res.string.snackbar_nothing_to_pick_playlists)
    val scope = rememberCoroutineScope()
    val importFrom = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        uri?.let(viewModel::importFile)
    }
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val created by viewModel.created.collectAsStateWithLifecycle()
    val searchesPerSecond by Preferences.YOUTUBE_SEARCHES_PER_SECOND.state
        .collectAsStateWithLifecycle()
    pendingImport?.let {
        if (it.tracks > 0) {
            SearchSongsDialog(
                songs = it.tracks,
                name = it.playlists.singleOrNull()?.name,
                searchTime = searchTime(it.tracks, searchesPerSecond),
                onAnswer = viewModel::answerSearch,
            )
        } else {
            LookUpSongsDialog(
                songs = it.youTubeSongs,
                searchTime = searchTime(it.youTubeSongs, searchesPerSecond),
                onAnswer = viewModel::answerLookUp,
            )
        }
    }

    // Each visit to the tab, the items of the external sources are fetched again
    LaunchedEffect(Unit) { viewModel.refresh() }

    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val reversed by viewModel.reversed.collectAsStateWithLifecycle()

    HomePlaylistsContent(
        playlists = shown,
        importing = importing,
        created = created,
        choices = choices,
        origins = origins,
        monthly = monthly,
        offersMonthly = offersMonthly,
        onToggleOrigin = viewModel.filter::toggle,
        query = query,
        onQueryChange = viewModel.search::type,
        fuzzy = fuzzy,
        onFuzzyChange = viewModel.search::setFuzzy,
        minChars = minChars,
        onToggleMonthly = viewModel::toggleMonthly,
        onOpen = onOpen,
        onRandom = {
            scope.launch {
                val picked = viewModel.random()
                if (picked != null)
                    onOpen(picked)
                else
                    notifier.post(nothingToPick)
            }
        },
        onPlayRandom = { playRandom(QueueAction.PLAY) },
        onCreate = onCreate,
        onImport = { importFrom.launch(PLAYLIST_FILE_TYPES) },
        onSearch = onSearch,
        onProfile = onProfile,
        onSettings = onSettings,
        refreshing = pulling,
        onRefresh = viewModel::pull,
        sort = sort,
        reversed = reversed,
        onSortChange = { picked -> Preferences.HOME_PLAYLISTS_SORT.update { picked } },
        onToggleOrder = { Preferences.HOME_PLAYLISTS_REVERSED.update { !it } },
        modifier = modifier,
        contentPadding = contentPadding,
    )
}

/**
 * Asks whether to look the [songs] YouTube songs of a playlist file up again before importing.
 * [onAnswer] gets `true` to look them up, `false` to import them as they are, `null` to drop the
 * import (Cancel, or the dialog dismissed).
 *
 * @param searchTime how long the lookup takes at most: when YouTube no longer has any of [songs],
 * each is searched for, paced by `BatchSearches`
 */
@Composable
private fun LookUpSongsDialog(
    songs: Int,
    searchTime: Duration,
    onAnswer: (Boolean?) -> Unit,
) = KreateDialog(
    onDismissRequest = { onAnswer(null) },
    title = { Text(stringResource(Res.string.dialog_title_look_up_songs)) },
    text = {
        val resources = LocalResources.current
        Text(
            stringResource(
                R.string.dialog_body_look_up_songs,
                pluralStringResource(Res.plurals.song, songs, songs),
                stringResource(Res.string.source_ytm),
            ) + "\n\n" + stringResource(
                R.string.dialog_body_look_up_songs_1,
                resources.roughLength(searchTime),
            )
        )
    },
    // One under the other, like the old app's downloads dialog
    confirmButton = {
        Column(horizontalAlignment = Alignment.End) {
            TextButton(onClick = { onAnswer(true) }) {
                Text(stringResource(Res.string.action_look_up))
            }
            TextButton(onClick = { onAnswer(false) }) { Text(stringResource(Res.string.action_skip)) }
            TextButton(onClick = { onAnswer(null) }) {
                Text(stringResource(Res.string.action_cancel))
            }
        }
    },
)

/**
 * Asks whether to search YouTube for the [songs] tracks of another service's playlist file (an
 * Exportify one), which go in only as the songs found, with the playlist's [name] to change
 * first (not focused until tapped; Search is off while it is blank). [onAnswer] gets the name to
 * search, `null` to drop the import (Cancel, or the dialog dismissed).
 *
 * @param name the name the file gives its one playlist, `null` for a file of several (no field
 * then: [onAnswer] gets an empty name, which keeps theirs)
 * @param searchTime how long the searching takes at most: tracks already in the library aren't
 * searched for
 */
@Composable
private fun SearchSongsDialog(
    songs: Int,
    name: String?,
    searchTime: Duration,
    onAnswer: (String?) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf(name.orEmpty()) }
    val canSearch = name == null || draft.isNotBlank()

    KreateDialog(
        onDismissRequest = { onAnswer(null) },
        title = { Text(stringResource(Res.string.dialog_title_search_songs)) },
        text = {
            val resources = LocalResources.current
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    stringResource(
                        R.string.dialog_body_search_songs,
                        pluralStringResource(Res.plurals.song, songs, songs),
                        stringResource(Res.string.source_ytm),
                    ) + "\n\n" + stringResource(
                        R.string.dialog_body_search_songs_1,
                        resources.roughLength(searchTime),
                    )
                )
                if (name != null)
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        label = { Text(stringResource(R.string.name)) },
                        singleLine = true,
                        isError = draft.isBlank(),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
            }
        },
        // One under the other, like the look-up dialog's
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = { onAnswer(draft) }, enabled = canSearch) {
                    Text(stringResource(Res.string.action_search))
                }
                TextButton(onClick = { onAnswer(null) }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            }
        },
    )
}

/**
 * `30 seconds`, `4 minutes`, `1 hour, 5 minutes`: [length] in the locale's own words, rounded up
 * to whole seconds under a minute and to whole minutes from there.
 */
private fun Resources.roughLength(length: Duration): String {
    val seconds = length.inWholeSeconds + if (length.inWholeMilliseconds % 1000 > 0) 1 else 0
    val shown = if (seconds < 60) {
        listOf(Measure(seconds.coerceAtLeast(1), MeasureUnit.SECOND))
    } else {
        ((seconds + 59) / 60).minutes.toComponents { hours, minutes, _, _ ->
            listOf(Measure(hours, MeasureUnit.HOUR), Measure(minutes, MeasureUnit.MINUTE))
                .filter { it.number.toLong() > 0 }
        }
    }
    return MeasureFormat.getInstance(configuration.locales[0], MeasureFormat.FormatWidth.WIDE)
        .formatMeasures(*shown.toTypedArray())
}

/**
 * @param importing the playlists of files not made yet, above all the others
 * @param created the playlists just made on YouTube that it doesn't list yet, under [importing]
 * @param playlists the stored playlists and the live ones of the sources as one list, in the tab's order
 * @param monthly whether the playlists show by being monthly ones
 * @param offersMonthly whether [monthly] can be changed: the app's own playlists show
 * @param onImport asks for a playlist file to make local playlists of
 */
@Composable
private fun HomePlaylistsContent(
    playlists: SortedItems,
    importing: List<ImportingPlaylist>,
    created: List<CreatedPlaylist>,
    choices: List<Origin>,
    origins: OriginChoice,
    monthly: Requirement,
    offersMonthly: Boolean,
    onToggleOrigin: (Origin) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    fuzzy: Boolean,
    onFuzzyChange: (Boolean) -> Unit,
    minChars: Int,
    onToggleMonthly: () -> Unit,
    onOpen: (MediaItem) -> Unit,
    onRandom: () -> Unit,
    onPlayRandom: () -> Unit,
    onCreate: () -> Unit,
    onImport: () -> Unit,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    sort: List<PlaylistListSort>,
    reversed: Boolean,
    onSortChange: (List<PlaylistListSort>) -> Unit,
    onToggleOrder: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var sorting by rememberSaveable { mutableStateOf(false) }

    HomeScaffold(
        title = stringResource(Res.string.screen_title_playlists),
        modifier = modifier,
        contentPadding = contentPadding,
        onSearch = onSearch,
        onProfile = onProfile,
        onSettings = onSettings,
        refreshing = refreshing,
        onRefresh = onRefresh,
        search = {
            FilterField(
                text = query,
                onTextChange = onQueryChange,
                fuzzy = fuzzy,
                onFuzzyChange = onFuzzyChange,
                minChars = minChars,
                hint = stringResource(Res.string.screen_playlists_hint_search),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        sheet = { onDismiss ->
            val any =
                playlists.items.isNotEmpty()
            ConfigSheet(
                onDismiss = onDismiss,
                filters = sheetFilters(choices, origins, onToggleOrigin) {
                    RequirementChip(
                        R.drawable.date_range,
                        stringResource(Res.string.menu_monthly),
                        monthly,
                        onToggleMonthly,
                        enabled = offersMonthly,
                    )
                },
                actions = { close ->
                    LabeledIconButton(
                        R.drawable.casino,
                        stringResource(Res.string.menu_shortcut_random),
                        description = stringResource(Res.string.semantic_open_random_playlist),
                        enabled = any,
                    ) { close(onRandom) }
                    LabeledIconButton(
                        R.drawable.play_arrow,
                        stringResource(R.string.menu_shortcut_play),
                        description = stringResource(Res.string.semantic_play_random_playlist),
                        enabled = any,
                    ) { close(onPlayRandom) }
                },
                entries = { close ->
                    ConfigEntry(
                        R.drawable.add,
                        stringResource(Res.string.menu_create_playlist),
                    ) { close(onCreate) }
                    ConfigEntry(
                        R.drawable.upload,
                        stringResource(Res.string.menu_import_from_file),
                    ) { close(onImport) }
                },
            )
        },
        actions = {
            ListOrderButton(reversed, onToggleOrder, onLongClick = { sorting = true })
        },
    ) { padding ->
        val gridState = rememberLazyGridState()
        ScrollToTopOnOrder(gridState, playlists.order)
        KeepAtTopOnInsert(gridState, playlists.items)
        val waitingForYouTube = stringResource(
            R.string.status_waiting_for_source,
            stringResource(Res.string.source_ytm),
        )
        // The grid keeps its first item in view when items come in above it: scroll up when a
        // placeholder is made so it shows. Keys only grow, a larger one is a new placeholder;
        // one leaving doesn't move the grid, nor do those already there when the tab shows
        val newest = importing.maxOfOrNull { it.key } ?: -1L
        var newestImport by remember { mutableLongStateOf(newest) }
        LaunchedEffect(newest) {
            if (newest > newestImport) {
                newestImport = newest
                gridState.animateScrollToItem(0)
            }
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = PLAYLIST_ITEM_SIZE.dp),
            contentPadding = padding,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
        ) {
            items(importing, key = { "importing:${it.key}" }) {
                ImportingPlaylistItem(it.name, it.step, it.searched, Modifier.animateItem())
            }
            items(created, key = { "created:${it.key}" }) {
                PendingPlaylistItem(it.name, waitingForYouTube, Modifier.animateItem())
            }
            items(playlists.items, key = { it.listKey }) {
                PlaylistItem(it, onClick = { onOpen(it) }, modifier = Modifier.animateItem())
            }
        }
    }

    if (sorting)
        SortSheet(
            choices = PlaylistListSort.entries,
            selected = sort,
            onChange = onSortChange,
            onDismiss = { sorting = false },
            label = PlaylistListSort::labelRes,
            icon = PlaylistListSort::icon,
            hint = Res.string.screen_home_hint_sort,
        )
}

@ScreenPreviews
@Composable
private fun HomePlaylistsPreview() = PreviewTheme {
    HomePlaylistsContent(
        playlists = SortedItems(previewPlaylists() + previewPlaylists(Origin.YOUTUBE).take(3), ""),
        importing = listOf(
            ImportingPlaylist(0, "Imported mix", ImportStep.SEARCHING, SearchCount(3, 12))
        ),
        created = listOf(CreatedPlaylist(0, "PL0", "Late night")),
        choices = Origin.entries,
        origins = OriginChoice(),
        monthly = Requirement.NEUTRAL,
        offersMonthly = true,
        onToggleOrigin = {},
        query = "",
        onQueryChange = {},
        fuzzy = true,
        onFuzzyChange = {},
        minChars = 3,
        onToggleMonthly = {},
        onOpen = {},
        onRandom = {},
        onPlayRandom = {},
        onCreate = {},
        onImport = {},
        onSearch = {},
        onProfile = {},
        onSettings = {},
        refreshing = false,
        onRefresh = {},
        sort = listOf(PlaylistListSort.NAME),
        reversed = false,
        onSortChange = {},
        onToggleOrder = {},
    )
}
