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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_import_lyrics_file
import me.knighthat.kreate3.composeapp.resources.action_reload
import me.knighthat.kreate3.composeapp.resources.constant_lyrics_sync_line
import me.knighthat.kreate3.composeapp.resources.constant_lyrics_sync_none
import me.knighthat.kreate3.composeapp.resources.constant_lyrics_sync_word
import me.knighthat.kreate3.composeapp.resources.error_lyrics_load
import me.knighthat.kreate3.composeapp.resources.screen_lyrics_status_from
import me.knighthat.kreate3.composeapp.resources.screen_lyrics_status_missing
import me.knighthat.kreate3.composeapp.resources.snackbar_this_song
import me.knighthat.kreate3.database.model.Lyrics
import me.knighthat.kreate3.database.repository.SongRepository
import me.knighthat.kreate3.export.EmbeddedLyrics
import me.knighthat.kreate3.lyrics.LyricsFinder
import me.knighthat.kreate3.lyrics.SyncedLyrics
import me.knighthat.kreate3.lyrics.coarsenedTo
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.model.LyricsSync
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.playback.songTitle
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.PlayerText
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.asString
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.sourceName
import me.knighthat.kreate3.ui.screen.detail.itemName
import me.knighthat.kreate3.ui.theme.forLyrics
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val TAG = "LyricsPage"

/**
 * What the buttons under the tabs change on the lyrics page, made for one song. The page tells
 * them what it [shown], they ask it for other lyrics with [request] and to show them timed less
 * finely with [sync].
 */
@Stable
internal class LyricsControls {

    /** Lyrics asked for instead of the usual ones, `null` for the usual ones. */
    var request by mutableStateOf<LyricsRequest?>(null)

    /** The lyrics on the page, `null` while there are none. */
    var shown by mutableStateOf<LyricsState.Found?>(null)

    /** How finely [shown] is drawn, `null` as it loaded. */
    var sync by mutableStateOf<LyricsSync?>(null)

    /** Goes up each time the stored lyrics changed under the page, which loads them again. */
    var revision by mutableIntStateOf(0)
        private set

    /** Loads the lyrics again, the stored ones changed. */
    fun reload() {
        revision++
    }

    /** Back to the usual lyrics, drawn as they load. */
    fun reset() {
        request = null
        sync = null
    }
}

/** What the inline icon of the change source button reads as, and where it goes in the hint. */
private const val CHANGE_SOURCE_MARK = "⇄"

/**
 * Sizes the lyrics' text can take, in percent, see [Preferences.LYRICS_TEXT_SIZE]: any whole
 * percent between the ends from settings, the player's buttons step by [IntProgression.step].
 */
internal val LYRICS_TEXT_SIZES = 80..200 step 10

/** How [LyricsSync] is shown to the user. */
internal val LyricsSync.labelRes: StringResource
    get() = when (this) {
        LyricsSync.WORD -> Res.string.constant_lyrics_sync_word
        LyricsSync.LINE -> Res.string.constant_lyrics_sync_line
        LyricsSync.NONE -> Res.string.constant_lyrics_sync_none
    }

/**
 * The lyrics of [item], with who provides them under them. Timed lyrics follow the song, see
 * [SyncedLyricsList]. They load once the page shows, see [loadLyrics]. When the source has none or
 * can't be reached, a button fetches them again. The buttons under the tabs ask for other lyrics and change how they show, see
 * [controls]. The text is as large as [Preferences.LYRICS_TEXT_SIZE] says.
 *
 * @param isPlaying whether [item] is playing, timed lyrics follow it while it does
 * @param isShown whether any part of the page is on screen, which a load waits for: the pager also
 * makes the page ahead of a swipe. A load that started goes on when this turns `false`
 * @param controls made for [item]
 * @param embedded reads the lyrics tag of a song on the device, see [loadLyrics]
 * @param scope stores the lyrics found, the page may be gone by then
 */
@Composable
internal fun LyricsPage(
    item: MediaItem,
    isPlaying: Boolean,
    isShown: Boolean,
    controller: PlaybackController,
    controls: LyricsControls,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    songs: SongRepository = koinInject(),
    finder: LyricsFinder = koinInject(),
    embedded: EmbeddedLyrics = koinInject(),
    scope: CoroutineScope = koinInject(),
) {
    val latestIsShown by rememberUpdatedState(isShown)
    var attempt by remember(item.mediaId) { mutableIntStateOf(0) }
    // Set by the buttons that fetch again, for the next load alone
    var fetchAgain by remember(item.mediaId) { mutableStateOf(false) }
    val request = controls.request
    val revision = controls.revision
    val state by produceState<LyricsState>(
        LyricsState.Loading,
        item.mediaId,
        attempt,
        request,
        revision,
    ) {
        value = LyricsState.Loading
        snapshotFlow { latestIsShown }.first { it }
        val remote = fetchAgain
        fetchAgain = false
        val query = item.lyricsQuery()
        val save: (Lyrics) -> Unit = { lyrics ->
            scope.launch {
                try {
                    songs.saveLyrics(lyrics)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Like a song of YouTube that isn't stored yet, it is fetched again next time
                    Logger.w(e, TAG) { "Couldn't store the lyrics of ${lyrics.songId}" }
                }
            }
        }
        value = if (query == null) {
            // Nothing to look up, the user may still have imported some
            songs.lyricsOf(item.mediaId, LyricsProvider.FILE).first()
                ?.let {
                    shown(
                        it.lyrics,
                        it.source.sourceName().get(),
                        it.credit,
                        LyricsSettings.current()
                    )
                }
                ?: LyricsState.Missing
        } else {
            loadLyrics(
                query = query,
                request = request,
                settings = LyricsSettings.current(),
                remote = remote,
                finder = finder,
                stored = { songs.lyricsOf(item.mediaId, it).first() },
                save = save,
                embedded = { embedded.read(item.mediaId) },
            )
        }
    }
    LaunchedEffect(controls, state) {
        controls.shown = state as? LyricsState.Found
        // Timed differently, other lyrics are drawn as they load
        controls.sync = null
    }

    val textSize by Preferences.LYRICS_TEXT_SIZE.collectAsStateWithLifecycle()
    val centerEnds by Preferences.LYRICS_CENTER_ENDS.collectAsStateWithLifecycle()
    val centered by Preferences.LYRICS_CENTERED.collectAsStateWithLifecycle()
    val outlined by Preferences.PLAYER_TEXT_OUTLINE_LYRICS.collectAsStateWithLifecycle()
    val outlineWidth by Preferences.PLAYER_TEXT_OUTLINE_WIDTH.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val scaled = remember(density, textSize) {
        Density(density.density, density.fontScale * textSize / 100f)
    }
    val import = rememberLyricsImport(item, controls)
    CompositionLocalProvider(LocalDensity provides scaled) {
        LyricsPageContent(
            state = state,
            songTitle = item.songTitle(),
            sync = controls.sync,
            isPlaying = isPlaying,
            controller = controller,
            contentPadding = contentPadding,
            centerEnds = centerEnds,
            centered = centered,
            outlineWidth = if (outlined) outlineWidth else 0,
            onFetchAgain = {
                fetchAgain = true
                attempt++
            },
            onImport = import,
            modifier = modifier,
        )
    }
}

/**
 * What [LyricsPage] shows for [state], found lyrics timed no more finely than [sync] when it
 * isn't `null`.
 */
@Composable
private fun LyricsPageContent(
    state: LyricsState,
    songTitle: String?,
    sync: LyricsSync?,
    isPlaying: Boolean,
    controller: PlaybackController,
    contentPadding: PaddingValues,
    centerEnds: Boolean,
    centered: Boolean,
    outlineWidth: Int,
    onFetchAgain: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = itemName(songTitle, Res.string.snackbar_this_song).asString()
    when (val shown = state) {
        is LyricsState.Found -> {
            val footer = listOfNotNull(
                stringResource(Res.string.screen_lyrics_status_from, shown.source),
                shown.credit
            ).joinToString("\n")
            val content by produceState(shown.content, shown, sync) {
                value = if (sync == null)
                    shown.content
                else
                    withContext(Dispatchers.Default) { shown.content.coarsenedTo(sync) }
            }
            val drawn = content
            if (drawn is SyncedLyrics) {
                SyncedLyricsList(
                    drawn, footer, isPlaying, controller, contentPadding, modifier, centerEnds,
                    centered, outlineWidth,
                )
            } else BoxWithConstraints(modifier.fillMaxSize()) {
                // Half of what shows between the page's padding
                val half = ((maxHeight - contentPadding.calculateTopPadding() -
                        contentPadding.calculateBottomPadding()) / 2).coerceAtLeast(0.dp)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(contentPadding)
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    // Half the page, the first line can be scrolled down to its middle
                    if (centerEnds) Spacer(Modifier.height(half))
                    PlayerText(
                        text = drawn.text,
                        outlineWidth = outlineWidth,
                        style = MaterialTheme.typography.titleLarge.forLyrics(),
                        fontWeight = FontWeight.SemiBold,
                        textAlign = if (centered) TextAlign.Center else null,
                        textModifier = if (centered) Modifier.fillMaxWidth() else Modifier,
                    )
                    Spacer(Modifier.height(24.dp))
                    PlayerText(
                        text = footer,
                        outlineWidth = outlineWidth,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = if (centered) TextAlign.Center else null,
                        textModifier = if (centered) Modifier.fillMaxWidth() else Modifier,
                    )
                    if (centerEnds) Spacer(Modifier.height(half))
                }
            }
        }

        else -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(24.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (shown) {
                    LyricsState.Loading -> CircularProgressIndicator()
                    LyricsState.Missing -> {
                        Message(
                            stringResource(Res.string.screen_lyrics_status_missing, song),
                            outlineWidth
                        )
                        ImportButton(onImport)
                    }
                    is LyricsState.Unavailable -> {
                        Message(
                            stringResource(
                                R.string.screen_lyrics_status_unavailable,
                                shown.source,
                                song
                            ),
                            outlineWidth,
                        )
                        val hint = stringResource(
                            R.string.screen_lyrics_hint_change_source,
                            CHANGE_SOURCE_MARK
                        )
                        Message(
                            buildAnnotatedString {
                                // The icon takes the place of the mark, wherever the translation puts it
                                val start = hint.indexOf(CHANGE_SOURCE_MARK)
                                if (start < 0) {
                                    append(hint)
                                } else {
                                    append(hint.substring(0, start))
                                    appendInlineContent(CHANGE_SOURCE_ICON, CHANGE_SOURCE_MARK)
                                    append(hint.substring(start + CHANGE_SOURCE_MARK.length))
                                }
                            },
                            outlineWidth,
                        )
                        Button(onClick = onFetchAgain) { Text(stringResource(Res.string.action_reload)) }
                        ImportButton(onImport)
                    }

                    else -> {
                        Message(stringResource(Res.string.error_lyrics_load), outlineWidth)
                        TextButton(onClick = onFetchAgain) { Text(stringResource(R.string.action_retry)) }
                    }
                }
            }
        }
    }
}

/** Imports lyrics from a file, offered where no source had any. */
@Composable
private fun ImportButton(onImport: () -> Unit) = TextButton(onClick = onImport) {
    Text(stringResource(Res.string.action_import_lyrics_file))
}

@Composable
private fun Message(text: String, outlineWidth: Int) =
    Message(AnnotatedString(text), outlineWidth)

/**
 * [text] of a message of the page, with the icon of a button in it at [CHANGE_SOURCE_ICON],
 * outlined while [outlineWidth] (in dp) is above `0`.
 */
@Composable
private fun Message(text: AnnotatedString, outlineWidth: Int) {
    val style = MaterialTheme.typography.bodyLarge
    val icon = InlineTextContent(Placeholder(1.2.em, 1.2.em, PlaceholderVerticalAlign.TextCenter)) {
        // Described by the text around it
        Icon(painterResource(R.drawable.swap_horiz), contentDescription = null)
    }
    Box {
        if (outlineWidth > 0)
            Text(
                text = text,
                modifier = Modifier.semantics { hideFromAccessibility() },
                color = MaterialTheme.colorScheme.surface,
                textAlign = TextAlign.Center,
                // Only the text is outlined, the icon is drawn once by the text above it
                inlineContent = mapOf(
                    CHANGE_SOURCE_ICON to InlineTextContent(icon.placeholder) {}
                ),
                style = style.copy(
                    drawStyle = Stroke(
                        width = with(LocalDensity.current) { outlineWidth.dp.toPx() },
                        join = StrokeJoin.Round,
                    ),
                ),
            )
        Text(
            text = text,
            style = style,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            inlineContent = mapOf(CHANGE_SOURCE_ICON to icon),
        )
    }
}

/** Where a message shows the icon of the Change source button, see [LyricsButtons]. */
private const val CHANGE_SOURCE_ICON = "changeSource"

//<editor-fold defaultstate="collapsed" desc="Previews">
@ScreenPreviews
@Composable
private fun LyricsMessagesPreview() = PreviewTheme {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxSize()
            // A bright cover behind, where the outline matters
            .background(Brush.verticalGradient(listOf(Color.White, Color(0xFFE91E63), Color.Black)))
            .padding(24.dp),
    ) {
        Message("LRCLIB has no lyrics for \"Song\".", outlineWidth = 4)
        Message(
            buildAnnotatedString {
                append("Press ")
                appendInlineContent(CHANGE_SOURCE_ICON, CHANGE_SOURCE_MARK)
                append(" Change source below to pick another source.")
            },
            outlineWidth = 4,
        )
    }
}
//</editor-fold>
