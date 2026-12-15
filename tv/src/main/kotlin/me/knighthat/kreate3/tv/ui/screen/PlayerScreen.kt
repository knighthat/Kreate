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

package me.knighthat.kreate3.tv.ui.screen

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_lyrics_load
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.repeat
import me.knighthat.kreate3.composeapp.resources.repeat_one
import me.knighthat.kreate3.composeapp.resources.screen_lyrics_status_from
import me.knighthat.kreate3.composeapp.resources.screen_lyrics_status_missing
import me.knighthat.kreate3.composeapp.resources.screen_lyrics_status_unavailable
import me.knighthat.kreate3.composeapp.resources.second
import me.knighthat.kreate3.composeapp.resources.semantic_pause
import me.knighthat.kreate3.composeapp.resources.semantic_play
import me.knighthat.kreate3.composeapp.resources.semantic_previous
import me.knighthat.kreate3.composeapp.resources.semantic_skip_next
import me.knighthat.kreate3.composeapp.resources.snackbar_this_song
import me.knighthat.kreate3.composeapp.resources.tab_lyrics
import me.knighthat.kreate3.composeapp.resources.tab_queue
import me.knighthat.kreate3.database.model.Lyrics
import me.knighthat.kreate3.database.repository.SongRepository
import me.knighthat.kreate3.lyrics.LyricsFinder
import me.knighthat.kreate3.lyrics.PlainLyrics
import me.knighthat.kreate3.lyrics.SyncedLyrics
import me.knighthat.kreate3.model.LyricsProvider
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.playback.RepeatMode
import me.knighthat.kreate3.playback.songTitle
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.source.youtube.HEADER_ARTWORK
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.component.NextUpPill
import me.knighthat.kreate3.tv.ui.component.UNSELECTED_ALPHA
import me.knighthat.kreate3.tv.ui.component.cardCover
import me.knighthat.kreate3.tv.ui.component.horizontalPageSlide
import me.knighthat.kreate3.ui.component.formatDuration
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.songThumbnailModels
import me.knighthat.kreate3.ui.component.sourceName
import me.knighthat.kreate3.ui.screen.player.LyricsSettings
import me.knighthat.kreate3.ui.screen.player.LyricsState
import me.knighthat.kreate3.ui.screen.player.loadLyrics
import me.knighthat.kreate3.ui.screen.player.lyricsQuery
import me.knighthat.kreate3.ui.screen.player.shown
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import me.knighthat.kreate3.composeapp.R as AppR
import org.jetbrains.compose.resources.painterResource as resourcePainter

private const val TAG = "PlayerScreen"

/** How far the seek buttons move in the song. */
private val SEEK_STEP = 10.seconds

/** How long the controls stay after the last key while the music plays. */
private val CONTROLS_TIMEOUT = 5.seconds

/** How much of a song is left when the one after it is announced. */
private val NEXT_UP_LEAD = 5.seconds

/** How often the time left of the song is read while the next one isn't announced yet. */
private val NEXT_UP_CHECK = 250.milliseconds

/** How much black lies over the blurred cover behind everything. */
private const val BACKDROP_DIM = 0.6f

/** Share of the height the cover takes at most. */
private const val COVER_HEIGHT_FRACTION = 0.5f

/** Share of its side's width the cover takes at most, the texts get the rest. */
private const val COVER_WIDTH_FRACTION = 0.4f

/** How visible the album is under the artist, a step dimmer. */
private const val ALBUM_ALPHA = 0.4f

/** How visible a lyrics line is that isn't being sung. */
private const val LYRICS_IDLE_ALPHA = 0.35f

/** How far one press of Up or Down scrolls lyrics without timing. */
private const val LYRICS_SCROLL_STEP = 240f

/** How visible a button is that has nothing to do. */
private const val DISABLED_ALPHA = 0.2f

/**
 * How far into a song previous takes it back to its start instead of to the song before it,
 * Media3's default for `seekToPrevious`.
 */
private val MAX_RESTART_POSITION = 3.seconds

/** What takes the screen's other half beside the song, see [PlayerScreen]. */
private enum class PlayerPanel { QUEUE, LYRICS }

/**
 * What plays, full screen over its cover blurred and dimmed: the cover and, beside it, the title,
 * artist and album, together in the middle of the screen.
 *
 * The controls are hidden until a key of the remote is pressed; that first press only shows them,
 * on the seek bar for Left or Right, on Play/Pause for the others. They hide again [CONTROLS_TIMEOUT] after the last key while the music plays,
 * or with Back. In the middle: previous (back to the song's start, or the song before it when it
 * has only just started), rewind and forward by 10 seconds, play/pause and next; Queue and Lyrics
 * at the end. Up from them gives the cursor to the line of where the song is, Left and Right
 * there seek. Either of those splits the screen: the song on the left half, the queue or the
 * lyrics on the right, which keep the cursor until Back closes them and returns it to their
 * button. Unless background playback is on ([Preferences.TV_BACKGROUND_PLAYBACK]), leaving it
 * stops the music and empties the queue.
 *
 * With [NEXT_UP_LEAD] left of a song, the one after it is announced in a [NextUpPill] at the top
 * end, which takes the cursor: OK skips to that song, Back closes the pill until the song nears its
 * end again. It waits while the queue or the lyrics are open, and doesn't come while one song
 * repeats.
 *
 * @param safePadding the screen's overscan: the background runs under it, the contents keep clear
 * @param onEmpty closes the screen once the queue it showed is emptied, like leaving the app
 * stopped it
 */
@Composable
fun PlayerScreen(
    safePadding: PaddingValues,
    onEmpty: () -> Unit,
    modifier: Modifier = Modifier,
    playback: PlaybackController = koinInject(),
    providers: Providers = koinInject(),
) {
    val state by playback.state.collectAsStateWithLifecycle()
    val item = state.current

    var panel by rememberSaveable { mutableStateOf<PlayerPanel?>(null) }
    // Pressed open or closed by the viewer; a paused song keeps the controls up regardless
    var isRevealed by remember { mutableStateOf(false) }
    val areControlsShown = isRevealed || !state.isPlaying
    // Counts the keys pressed, each one puts off hiding the controls
    var presses by remember { mutableIntStateOf(0) }
    // The panel just closed, its button gets the cursor back
    var closedPanel by remember { mutableStateOf<PlayerPanel?>(null) }

    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val nextUpFocus = remember { FocusRequester() }
    val seekFocus = remember { FocusRequester() }
    // Left or Right showed the controls: the cursor goes to the seek bar
    var revealedSideways by remember { mutableStateOf(false) }
    val panelFocus = remember { PlayerPanel.entries.associateWith { FocusRequester() } }

    // Where the song is in the order the queue plays, for the buttons, the slide's direction and
    // the song up next
    val queue by playback.queue.collectAsStateWithLifecycle()
    val order by playback.shuffledOrder.collectAsStateWithLifecycle()
    val playedAt = order?.indexOf(state.index) ?: state.index
    val repeatsAll = state.repeatMode == RepeatMode.ALL && queue.isNotEmpty()
    val hasPrevious = repeatsAll || playedAt > 0
    val hasNext = repeatsAll || playedAt in 0 until queue.lastIndex

    // The song that follows by itself, none while one repeats or the queue is a single song
    val upNext = when {
        state.repeatMode == RepeatMode.ONE -> null
        playedAt in 0 until queue.lastIndex -> playedAt + 1
        repeatsAll && queue.lastIndex > 0 -> 0
        else -> null
    }?.let { queue.getOrNull(order?.getOrNull(it) ?: it) }
    val songKey = item?.mediaId to state.index
    // Only kept up to date while the song is ending
    var millisLeft by remember { mutableLongStateOf(0L) }
    var isEnding by remember(songKey) { mutableStateOf(false) }
    var isNextUpClosed by remember(songKey) { mutableStateOf(false) }
    LaunchedEffect(songKey) {
        while (true) {
            val left = playback.duration()?.let { it - playback.position() }
            if (left != null && left <= NEXT_UP_LEAD.inWholeMilliseconds) {
                millisLeft = left
                isEnding = true
                withFrameMillis {}
            } else {
                isEnding = false
                // Taken back from the end, the pill may come again
                if (left != null) isNextUpClosed = false
                delay(NEXT_UP_CHECK)
            }
        }
    }
    // The panel keeps the cursor until Back, the pill waits for it
    val nextUp = upNext.takeIf { isEnding && !isNextUpClosed && panel == null }
    val isNextUpShown = nextUp != null

    LaunchedEffect(areControlsShown, panel, isNextUpShown) {
        // The controls, panels and pill are laid out a frame after they are composed
        withFrameNanos {}
        when {
            // The panel gives the cursor to what it shows
            panel != null -> Unit
            isNextUpShown -> nextUpFocus.requestFocus()
            areControlsShown -> {
                val target = closedPanel?.let(panelFocus::getValue)
                    ?: if (revealedSideways) seekFocus else playFocus
                target.requestFocus()
                closedPanel = null
                revealedSideways = false
            }

            else -> rootFocus.requestFocus()
        }
    }
    // Pausing opens the controls for good; they hide again 5 s after playing resumes
    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) isRevealed = true
    }
    LaunchedEffect(isRevealed, presses, state.isPlaying, panel) {
        if (!isRevealed || !state.isPlaying || panel != null) return@LaunchedEffect
        delay(CONTROLS_TIMEOUT)
        isRevealed = false
    }

    // Without background playback, the music and its queue go with the screen
    DisposableEffect(playback) {
        onDispose { if (!Preferences.TV_BACKGROUND_PLAYBACK.value) playback.stop() }
    }
    // Nothing left to show. Not before a song came: the screen opens as the queue is still sent
    var hadSong by remember { mutableStateOf(false) }
    LaunchedEffect(item == null) {
        if (item != null)
            hadSong = true
        else if (hadSong)
            onEmpty()
    }

    BackHandler(enabled = isNextUpShown || panel != null || (isRevealed && state.isPlaying)) {
        val open = panel
        if (isNextUpShown) {
            isNextUpClosed = true
        } else if (open != null) {
            closedPanel = open
            panel = null
            isRevealed = true
        } else {
            isRevealed = false
        }
    }

    val cover = remember(item) { item?.let { coverOf(it, providers) } }
    val direction = LocalLayoutDirection.current

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                presses++
                // The first press shows the controls and does nothing else, unless the pill
                // has the cursor
                if (areControlsShown || panel != null || isNextUpShown || it.key !in REVEAL_KEYS)
                    return@onPreviewKeyEvent false
                revealedSideways = it.key == Key.DirectionLeft || it.key == Key.DirectionRight
                isRevealed = true
                true
            }
            // Holds the cursor while nothing else is shown, so the keys come here
            .focusRequester(rootFocus)
            .focusable(enabled = !areControlsShown && panel == null)
    ) {
        Crossfade(cover, label = "backdrop") { BlurredField(it, Modifier.fillMaxSize()) }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = BACKDROP_DIM))
        )

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val half = maxWidth / 2
            val songWidth by animateDpAsState(if (panel != null) half else maxWidth)

            // The next song comes in from the end, an earlier one from the start
            AnimatedContent(
                targetState = item to playedAt,
                contentKey = { (song, _) -> song?.mediaId },
                transitionSpec = {
                    val [_, from] = initialState
                    val [_, to] = targetState
                    // Repeating the queue, its first song after its last is the next one
                    val wrapped = from == queue.lastIndex && to == 0
                    horizontalPageSlide(forward = to >= from || wrapped)
                },
                label = "song",
                modifier = Modifier
                    .width(songWidth)
                    .fillMaxHeight()
            ) { (song, _) ->
                NowPlaying(
                    item = song,
                    cover = remember(song) { song?.let { coverOf(it, providers) } },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(safePadding)
                )
            }

            AnimatedVisibility(
                visible = panel != null,
                enter = fadeIn() + slideInHorizontally { it / 2 },
                exit = fadeOut() + slideOutHorizontally { it / 2 },
                modifier = Modifier
                    .offset(x = half)
                    .width(half)
                    .fillMaxHeight()
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(
                            start = 24.dp,
                            top = safePadding.calculateTopPadding(),
                            end = safePadding.calculateEndPadding(direction),
                            bottom = safePadding.calculateBottomPadding()
                        )
                ) {
                    // Kept while it slides out, after panel is already null
                    var shown by remember { mutableStateOf(panel) }
                    panel?.let { shown = it }
                    when (shown) {
                        PlayerPanel.QUEUE -> QueuePanel(playback)
                        PlayerPanel.LYRICS -> item?.let { LyricsPanel(it, playback) }
                        null -> Unit
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = areControlsShown && panel == null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Controls(
                playback = playback,
                isPlaying = state.isPlaying,
                repeatMode = state.repeatMode,
                isShuffled = state.isShuffled,
                hasPrevious = hasPrevious,
                hasNext = hasNext,
                playFocus = playFocus,
                seekFocus = seekFocus,
                panelFocus = panelFocus,
                onOpen = { panel = it },
                modifier = Modifier
                    .fillMaxWidth()
                    // Keeps the buttons readable over a bright cover
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))
                        )
                    )
                    .padding(
                        start = safePadding.calculateStartPadding(direction),
                        top = 48.dp,
                        end = safePadding.calculateEndPadding(direction),
                        bottom = safePadding.calculateBottomPadding()
                    )
            )
        }

        AnimatedVisibility(
            visible = isNextUpShown,
            enter = fadeIn() + slideInHorizontally { it / 2 },
            exit = fadeOut() + slideOutHorizontally { it / 2 },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(
                    top = safePadding.calculateTopPadding(),
                    end = safePadding.calculateEndPadding(direction)
                )
        ) {
            // Kept while it leaves, after nextUp is already null or the song after it
            var shown by remember { mutableStateOf(nextUp) }
            nextUp?.let { shown = it }
            shown?.let {
                NextUpPill(
                    item = it,
                    millisLeft = { millisLeft },
                    lead = NEXT_UP_LEAD,
                    onClick = playback::next,
                    modifier = Modifier.focusRequester(nextUpFocus)
                )
            }
        }
    }
}

/** What Coil loads for the big cover of [item]: its source's 1440 one, else what it carries. */
private fun coverOf(item: MediaItem, providers: Providers): Any? =
    songThumbnailModels(item, providers, HEADER_ARTWORK).firstOrNull() ?: item.cardCover

/** Keys whose first press shows the controls. */
private val REVEAL_KEYS = setOf(
    Key.DirectionUp,
    Key.DirectionDown,
    Key.DirectionLeft,
    Key.DirectionRight,
    Key.DirectionCenter,
    Key.Enter,
    Key.NumPadEnter,
)

/** The cover and, beside it, the title, artist and album, together in the middle of [modifier]. */
@Composable
private fun NowPlaying(item: MediaItem?, cover: Any?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        if (item == null) return@BoxWithConstraints
        val metadata = item.mediaMetadata
        val coverSize = min(maxHeight * COVER_HEIGHT_FRACTION, maxWidth * COVER_WIDTH_FRACTION)
        val shape = RoundedCornerShape(12.dp)

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(coverSize)
                    .shadow(16.dp, shape)
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.1f))
            ) {
                Icon(
                    painter = painterResource(AppR.drawable.music_note),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.3f),
                    modifier = Modifier.size(coverSize / 3)
                )
                if (cover != null)
                    AsyncImage(
                        model = cover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = metadata.title?.toString().orEmpty(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                metadata.artist?.let {
                    Text(
                        text = it.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White.copy(alpha = UNSELECTED_ALPHA + 0.2f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                metadata.albumTitle?.let {
                    Text(
                        text = it.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = ALBUM_ALPHA),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Where the song is, then the buttons: previous, rewind, play/pause, forward and next in the
 * middle, Queue and Lyrics at the end.
 */
@Composable
private fun Controls(
    playback: PlaybackController,
    isPlaying: Boolean,
    repeatMode: RepeatMode,
    isShuffled: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    playFocus: FocusRequester,
    seekFocus: FocusRequester,
    panelFocus: Map<PlayerPanel, FocusRequester>,
    onOpen: (PlayerPanel) -> Unit,
    modifier: Modifier = Modifier,
) {
    var position by remember { mutableLongStateOf(playback.position()) }
    var duration by remember { mutableStateOf(playback.duration()) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis {}
            position = playback.position()
            duration = playback.duration()
        }
    }
    val seekBy: (Duration) -> Unit = { step ->
        val end = duration ?: Long.MAX_VALUE
        playback.seekTo((playback.position() + step.inWholeMilliseconds).coerceIn(0, end))
    }
    val dimmed = Color.White.copy(alpha = UNSELECTED_ALPHA + 0.2f)
    val seekStepSeconds = SEEK_STEP.inWholeSeconds.toInt()
    val seekStepLabel = pluralStringResource(Res.plurals.second, seekStepSeconds, seekStepSeconds)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = formatDuration(position).orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = dimmed
            )
            SeekBar(
                progress = { duration?.takeIf { it > 0 }?.let { position.toFloat() / it } ?: 0f },
                onSeek = seekBy,
                downTo = playFocus,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(seekFocus)
            )
            Text(
                text = formatDuration(duration).orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = dimmed
            )
        }

        Box(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                PlayerButton(
                    painter = resourcePainter(
                        if (repeatMode == RepeatMode.ONE) Res.drawable.repeat_one else Res.drawable.repeat
                    ),
                    label = androidx.compose.ui.res.stringResource(
                        when (repeatMode) {
                            RepeatMode.OFF -> R.string.semantic_repeat_off
                            RepeatMode.ONE -> R.string.semantic_repeat_one
                            RepeatMode.ALL -> R.string.semantic_repeat_all
                        }
                    ),
                    onClick = playback::cycleRepeat,
                    expand = true,
                    active = repeatMode != RepeatMode.OFF
                )
                PlayerButton(
                    painter = painterResource(AppR.drawable.shuffle),
                    label = androidx.compose.ui.res.stringResource(
                        if (isShuffled) R.string.semantic_shuffle_on else R.string.semantic_shuffle_off
                    ),
                    onClick = playback::toggleShuffle,
                    expand = true,
                    active = isShuffled
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                // Without a song before it, previous only takes the song back to its start
                PlayerButton(
                    R.drawable.skip_previous,
                    stringResource(Res.string.semantic_previous),
                    playback::previous,
                    enabled = hasPrevious || position.milliseconds > MAX_RESTART_POSITION,
                    fallback = playFocus
                )
                PlayerButton(
                    R.drawable.fast_rewind,
                    androidx.compose.ui.res.stringResource(R.string.semantic_rewind, seekStepLabel),
                    { seekBy(-SEEK_STEP) }
                )
                PlayerButton(
                    icon = if (isPlaying) R.drawable.pause else AppR.drawable.play_arrow,
                    label = stringResource(
                        if (isPlaying) Res.string.semantic_pause else Res.string.semantic_play
                    ),
                    onClick = playback::togglePlay,
                    size = 72.dp,
                    modifier = Modifier.focusRequester(playFocus)
                )
                PlayerButton(
                    R.drawable.fast_forward,
                    androidx.compose.ui.res.stringResource(
                        R.string.semantic_fast_forward,
                        seekStepLabel
                    ),
                    { seekBy(SEEK_STEP) }
                )
                PlayerButton(
                    R.drawable.skip_next,
                    stringResource(Res.string.semantic_skip_next),
                    playback::next,
                    enabled = hasNext,
                    fallback = playFocus
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                PlayerButton(
                    AppR.drawable.queue_music,
                    stringResource(Res.string.tab_queue),
                    { onOpen(PlayerPanel.QUEUE) },
                    modifier = Modifier.focusRequester(panelFocus.getValue(PlayerPanel.QUEUE)),
                    expand = true
                )
                PlayerButton(
                    R.drawable.lyrics,
                    stringResource(Res.string.tab_lyrics),
                    { onOpen(PlayerPanel.LYRICS) },
                    modifier = Modifier.focusRequester(panelFocus.getValue(PlayerPanel.LYRICS)),
                    expand = true
                )
            }
        }
    }
}

/**
 * Where the song is, as a line that takes the cursor (Up from the buttons): it thickens and shows
 * a knob while it has it, Left and Right then move the song by [SEEK_STEP] (held, they repeat).
 * Down goes back to [downTo].
 */
@Composable
private fun SeekBar(
    progress: () -> Float,
    onSeek: (Duration) -> Unit,
    downTo: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val thickness by animateDpAsState(if (isFocused) 8.dp else 4.dp)
    val knob by animateDpAsState(if (isFocused) 9.dp else 0.dp)

    Canvas(
        modifier
            .height(24.dp)
            .focusProperties { down = downTo }
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (it.key) {
                    Key.DirectionLeft -> onSeek(-SEEK_STEP)
                    Key.DirectionRight -> onSeek(SEEK_STEP)
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .focusable(interactionSource = interactionSource)
    ) {
        val y = size.height / 2
        val stroke = thickness.toPx()
        val reached = size.width * progress().coerceIn(0f, 1f)
        drawLine(
            color = Color.White.copy(alpha = 0.2f),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White,
            start = Offset(0f, y),
            end = Offset(reached, y),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        if (knob > 0.dp) drawCircle(Color.White, knob.toPx(), Offset(reached, y))
    }
}

/**
 * A round icon button of the player: dimmed, undimmed with an outline while it has the cursor, no
 * fill. One that can [expand] grows its [label] out beside the icon while it has the cursor, like
 * a top bar tab, for icons that look alike. One that isn't [enabled] is grayed out and the cursor
 * skips it; turning off while it has the cursor (the queue ends), it hands the cursor to
 * [fallback]. One that is [active] (a mode that's on) shows in the primary color.
 */
@Composable
private fun PlayerButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    expand: Boolean = false,
    enabled: Boolean = true,
    active: Boolean = false,
    fallback: FocusRequester? = null,
) = PlayerButton(
    painter = painterResource(icon),
    label = label,
    onClick = onClick,
    modifier = modifier,
    size = size,
    expand = expand,
    enabled = enabled,
    active = active,
    fallback = fallback
)

/** The [PlayerButton] of an icon that is already a [painter], like a shared compose resource. */
@Composable
private fun PlayerButton(
    painter: Painter,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    expand: Boolean = false,
    enabled: Boolean = true,
    active: Boolean = false,
    fallback: FocusRequester? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    // Still focused as it turns off: the cursor would be lost with it
    if (!enabled && isFocused && fallback != null) SideEffect { fallback.requestFocus() }
    val outline by animateColorAsState(if (isFocused) Color.White else Color.Transparent)
    val content by animateColorAsState(
        when {
            !enabled -> Color.White.copy(alpha = DISABLED_ALPHA)
            active -> MaterialTheme.colorScheme.primary
            isFocused -> Color.White
            else -> Color.White.copy(alpha = UNSELECTED_ALPHA + 0.2f)
        }
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(size)
            .widthIn(min = size)
            .clip(CircleShape)
            .border(2.dp, outline, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            // The icon sits in the middle of the circle while the label is hidden
            .padding(horizontal = size / 4)
    ) {
        Icon(
            painter = painter,
            contentDescription = if (isFocused && expand) null else label,
            tint = content,
            modifier = Modifier.size(size / 2)
        )
        AnimatedVisibility(
            visible = isFocused && expand,
            enter = expandHorizontally(),
            exit = shrinkHorizontally()
        ) {
            // Measured at its full width while the button is still narrow, else the text wraps
            // and the height animates too
            Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true)) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = label,
                    color = content,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
}

/**
 * The queue in the order it plays, the song playing undimmed. The cursor starts on it; picking a
 * song plays it. More of the queue is asked for at its end, like the phone's.
 */
@Composable
private fun QueuePanel(playback: PlaybackController) {
    val queue by playback.queue.collectAsStateWithLifecycle()
    val order by playback.shuffledOrder.collectAsStateWithLifecycle()
    val state by playback.state.collectAsStateWithLifecycle()
    val continuation by playback.continuation.collectAsStateWithLifecycle()
    val isLoadingMore by playback.isLoadingMore.collectAsStateWithLifecycle()

    // Positions in the queue, in the order they play; a shuffled order a moment out of date may
    // point past the queue
    val played = remember(queue, order) {
        order?.filter { it in queue.indices } ?: queue.indices.toList()
    }
    val listState = rememberLazyListState()
    val currentFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        val row = played.indexOf(playback.state.value.index).coerceAtLeast(0)
        listState.scrollToItem(row)
        withFrameNanos {}
        // An empty queue has no row to focus: the list itself holds the cursor
        runCatching { currentFocus.requestFocus() }
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(4.dp),
        modifier = Modifier
            .fillMaxSize()
            .focusable(enabled = played.isEmpty())
    ) {
        itemsIndexed(played, key = { _, index -> index }) { row, index ->
            val isCurrent = index == state.index
            QueueRow(
                item = queue[index],
                isCurrent = isCurrent,
                onClick = { playback.jumpTo(index) },
                modifier = Modifier
                    .animateItem()
                    .then(if (isCurrent) Modifier.focusRequester(currentFocus) else Modifier)
            )
            // The queue goes on: its next part comes once the list reaches its end
            if (row == played.lastIndex && continuation != null)
                LaunchedEffect(queue.size) { playback.loadMore() }
        }
        if (isLoadingMore)
            item(key = "loading") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            }
    }
}

/** A song of the queue: cover, title, artist and length; outlined while it has the cursor. */
@Composable
private fun QueueRow(
    item: MediaItem,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val outline by animateColorAsState(if (isFocused) Color.White else Color.Transparent)
    val shape = RoundedCornerShape(8.dp)
    val metadata = item.mediaMetadata
    val cover = remember(item) { item.cardCover }
    val content =
        if (isCurrent || isFocused) Color.White else Color.White.copy(alpha = UNSELECTED_ALPHA)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isCurrent) Color.White.copy(alpha = 0.1f) else Color.Transparent)
            .border(3.dp, outline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            Icon(
                painter = painterResource(AppR.drawable.music_note),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.3f),
                modifier = Modifier.size(24.dp)
            )
            if (cover != null)
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = metadata.title?.toString().orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
                color = content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            metadata.artist?.let {
                Text(
                    text = it.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = content.copy(alpha = content.alpha * 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (isCurrent)
            Icon(
                painter = painterResource(AppR.drawable.play_arrow),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        else
            formatDuration(metadata.durationMs)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = content)
            }
    }
}

/**
 * Lyrics of the song playing, from the source the settings name, like the phone's page: timed
 * ones follow the song, the line sung undimmed in the middle. Up and Down move a mark over the
 * lines and Enter plays from the marked one, after which they follow the song again; lyrics
 * without timing scroll with Up and Down.
 */
@Composable
private fun LyricsPanel(
    item: MediaItem,
    playback: PlaybackController,
    songs: SongRepository = koinInject(),
    finder: LyricsFinder = koinInject(),
    scope: CoroutineScope = koinInject(),
) {
    val lyrics by produceState<LyricsState>(LyricsState.Loading, item.mediaId) {
        value = LyricsState.Loading
        value = lyricsOf(item, songs, finder, scope)
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        focus.requestFocus()
    }
    val song = item.songTitle()?.let { stringResource(Res.string.quoted, it) }
        ?: stringResource(Res.string.snackbar_this_song)

    Column(Modifier.fillMaxSize()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (val shown = lyrics) {
                LyricsState.Loading -> {
                    CircularProgressIndicator(color = Color.White)
                    LyricsMessage(null, focus)
                }

                is LyricsState.Found -> when (val content = shown.content) {
                    is SyncedLyrics -> SyncedLines(content, playback, focus)
                    is PlainLyrics -> PlainText(content.text, focus)
                }

                LyricsState.Missing -> LyricsMessage(
                    stringResource(Res.string.screen_lyrics_status_missing, song),
                    focus
                )

                is LyricsState.Unavailable -> LyricsMessage(
                    stringResource(Res.string.screen_lyrics_status_unavailable, shown.source, song),
                    focus
                )

                LyricsState.Failed -> LyricsMessage(
                    stringResource(Res.string.error_lyrics_load),
                    focus
                )
            }
        }
        (lyrics as? LyricsState.Found)?.let {
            Text(
                text = stringResource(Res.string.screen_lyrics_status_from, it.source),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = UNSELECTED_ALPHA),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

/**
 * The lyrics of [item] as the phone's page loads them: imported ones first, then the stored ones
 * of the source the settings name, else that source asked; what it finds is stored.
 */
private suspend fun lyricsOf(
    item: MediaItem,
    songs: SongRepository,
    finder: LyricsFinder,
    scope: CoroutineScope,
): LyricsState {
    val settings = LyricsSettings.current()
    val query = item.lyricsQuery()
    // Nothing to look up, the user may still have imported some
        ?: return songs.lyricsOf(item.mediaId, LyricsProvider.FILE).first()
            ?.let { shown(it.lyrics, it.source.sourceName().get(), it.credit, settings) }
            ?: LyricsState.Missing

    return loadLyrics(
        query = query,
        request = null,
        settings = settings,
        remote = false,
        finder = finder,
        stored = { songs.lyricsOf(item.mediaId, it).first() },
        save = { lyrics: Lyrics ->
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
        },
    )
}

/** [text] in the middle, or nothing for `null`; it holds the cursor so Back reaches the panel. */
@Composable
private fun LyricsMessage(text: String?, focus: FocusRequester) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focus)
            .focusable()
    ) {
        if (text != null)
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = UNSELECTED_ALPHA + 0.2f),
                textAlign = TextAlign.Center
            )
    }
}

/** Lyrics without timing, Up and Down scroll them. */
@Composable
private fun PlainText(text: String, focus: FocusRequester) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        color = Color.White,
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focus)
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val step = when (it.key) {
                    Key.DirectionDown -> LYRICS_SCROLL_STEP
                    Key.DirectionUp -> -LYRICS_SCROLL_STEP
                    else -> return@onPreviewKeyEvent false
                }
                scope.launch { scroll.animateScrollBy(step) }
                true
            }
            .focusable()
            .verticalScroll(scroll)
    )
}

/**
 * Timed lyrics, the line being sung undimmed and kept a third down the panel. Up and Down mark
 * another line (outlined) and keep it in view instead, Enter plays from it and drops the mark.
 */
@Composable
private fun SyncedLines(lyrics: SyncedLyrics, playback: PlaybackController, focus: FocusRequester) {
    val lines = lyrics.lines
    // Lyrics are timed against the whole song, the player counts from where it starts it
    var position by remember { mutableLongStateOf(playback.clipStart() + playback.position()) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis {}
            position = playback.clipStart() + playback.position()
        }
    }
    // The last main line that started, -1 before the first
    val sung = lines.indexOfLast { !it.background && it.start.inWholeMilliseconds <= position }
    var marked by remember(lyrics) { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    val kept = marked ?: sung.coerceAtLeast(0)

    LaunchedEffect(kept) {
        val third = listState.layoutInfo.viewportSize.height / 3
        listState.animateScrollToItem(kept, -third)
    }

    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focus)
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown || lines.isEmpty())
                    return@onPreviewKeyEvent false
                when (it.key) {
                    Key.DirectionDown -> marked = (kept + 1).coerceAtMost(lines.lastIndex)
                    Key.DirectionUp -> marked = (kept - 1).coerceAtLeast(0)
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        marked?.let {
                            val start = lines[it].start.inWholeMilliseconds
                            playback.seekTo((start - playback.clipStart()).coerceAtLeast(0))
                        }
                        marked = null
                    }

                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .focusable()
    ) {
        itemsIndexed(lines) { index, line ->
            val shape = RoundedCornerShape(8.dp)
            val outline by animateColorAsState(
                if (index == marked) Color.White else Color.Transparent
            )
            val color by animateColorAsState(
                if (index == sung) Color.White else Color.White.copy(alpha = LYRICS_IDLE_ALPHA)
            )
            Text(
                text = line.text,
                style = if (line.background)
                    MaterialTheme.typography.titleMedium
                else
                    MaterialTheme.typography.headlineSmall,
                fontWeight = if (line.background) FontWeight.Normal else FontWeight.SemiBold,
                color = color,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .border(2.dp, outline, shape)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        // Room for the last line to come up to the middle
        item { Spacer(Modifier.height(240.dp)) }
    }
}
