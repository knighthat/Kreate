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

import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.repeat
import me.knighthat.kreate3.composeapp.resources.repeat_one
import me.knighthat.kreate3.composeapp.resources.semantic_dislike
import me.knighthat.kreate3.composeapp.resources.semantic_like
import me.knighthat.kreate3.composeapp.resources.semantic_remove_dislike
import me.knighthat.kreate3.composeapp.resources.semantic_remove_like
import me.knighthat.kreate3.composeapp.resources.semantic_repeat_all
import me.knighthat.kreate3.composeapp.resources.semantic_repeat_off
import me.knighthat.kreate3.composeapp.resources.semantic_repeat_one
import me.knighthat.kreate3.composeapp.resources.semantic_shuffle_off
import me.knighthat.kreate3.composeapp.resources.semantic_shuffle_on
import me.knighthat.kreate3.lyrics.SyncedLyrics
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.playback.RepeatMode
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.source.youtube.HEADER_ARTWORK
import me.knighthat.kreate3.ui.component.Blur
import me.knighthat.kreate3.ui.component.BlurredCover
import me.knighthat.kreate3.ui.component.CoverEditMode
import me.knighthat.kreate3.ui.component.ItemBadges
import me.knighthat.kreate3.ui.component.MessageHost
import me.knighthat.kreate3.ui.component.PlayerText
import me.knighthat.kreate3.ui.component.ProvideDownloadProgress
import me.knighthat.kreate3.ui.component.Thumbnail
import me.knighthat.kreate3.ui.component.Tooltip
import me.knighthat.kreate3.ui.component.hasMiniPlayer
import me.knighthat.kreate3.ui.component.rememberArtistTap
import me.knighthat.kreate3.ui.component.rememberSongThumbnails
import me.knighthat.kreate3.ui.component.seekbar.SeekBar
import me.knighthat.kreate3.ui.screen.detail.headerPaneWidth
import me.knighthat.kreate3.ui.screen.detail.isSideBySide
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.math.abs
import kotlin.math.roundToInt

/** How much the player shrinks at the end of a back gesture, before it collapses. */
private const val BACK_SCALE = 0.1f

/** Speed per second above which a drag let go goes where it heads, like `anchoredDraggable`. */
internal val SETTLE_VELOCITY = 125.dp

/** Share of the player's height the cover covers, from the top. */
private const val COVER_HEIGHT = 0.55f

/**
 * Share of the cover's height, from its bottom, that blurs more and more and fades out into the
 * blurred background on the way down.
 */
private const val COVER_FADE = 0.4f

/** Stops of the eased gradients, more of them is smoother. */
private const val EASED_STOPS = 12

/** The copy behind the whole player, at [Preferences.PLAYER_BLUR_STRENGTH] 100. */
private val HEAVY_BLUR = Blur(sampleSize = 16, radius = 64.dp)

/** The copy over the bottom of the cover, at [Preferences.PLAYER_BLUR_STRENGTH] 100. */
private val COVER_BLUR = Blur(sampleSize = 24, radius = 40.dp)

/** The shades at the top and the bottom of the player, behind the status bar and the tabs. */
private val SHADE_HEIGHT = 120.dp

/** How much the top shade covers, the bottom one turns solid behind the tabs. */
private const val SHADE_ALPHA = 0.6f

/** The row with the tabs, above the bar of buttons. */
private val TAB_BAR_HEIGHT = 48.dp

/** The bar under the tabs with the buttons of the page shown, above the navigation bar. */
private val BUTTON_BAR_HEIGHT = 48.dp

/**
 * Everything below the pages, above the navigation bar: the tabs and the buttons under them.
 * Additional 24.dp is added to increase visibility of the last item
 */
private val BOTTOM_BAR_HEIGHT = TAB_BAR_HEIGHT + BUTTON_BAR_HEIGHT + 24.dp

/**
 * How far the slider of the seek bar reaches up under the badges: most of the empty top of its
 * touch area, so they sit just above its track.
 */
private val BADGES_OVERLAP = 12.dp

/** Edge of the song's badges, larger than in lists to go with the large title. */
private val BADGE_SIZE = 20.dp

/**
 * How much the color covers the blurred cover behind the lyrics and the queue, so their text
 * reads on any cover.
 */
private const val PAGE_SCRIM_ALPHA = 0.6f

/** Opacity of a button of the player that can't be used, like Material's disabled content. */
private const val DISABLED_ALPHA = 0.38f

/** Pages of the full player, in the order of its tabs: the player between the other two. */
private enum class PlayerTab(@param:StringRes val label: Int) {
    LYRICS(R.string.tab_lyrics),
    PLAYER(R.string.tab_player),
    QUEUE(R.string.tab_queue),
}

/** Pages beside the song playing on a wide window, which shows it in a pane of its own. */
private val WIDE_TABS = listOf(PlayerTab.LYRICS, PlayerTab.QUEUE)

/** Room around what the pane of a wide player holds. */
private val PANE_PADDING = 24.dp

/**
 * About how tall everything under the cover in the pane of a wide player is: the name, the seek
 * bar and the playback buttons.
 */
private val PANE_CONTROLS_HEIGHT = 240.dp

/** A cover smaller than this is left out of the pane, it would only be a stamp. */
private val PANE_MIN_COVER = 120.dp

/** Where the full player stands. */
enum class PlayerSheetValue {
    /** Below the window, only the mini player shows. */
    COLLAPSED,

    /** Covering the window. */
    EXPANDED,
}

/**
 * Where the full player stands, see [PlayerSheet]. It moves between [PlayerSheetValue]s with the
 * finger, dragged up from the mini player ([dragBy], [settle]) or down from the player.
 */
@Stable
class PlayerSheetState(initialValue: PlayerSheetValue) {

    internal val draggable = AnchoredDraggableState(initialValue)

    /**
     * How far the player is open, `0` below the window to `1` covering it. Read it while
     * drawing where possible, it changes every frame of a drag.
     */
    val fraction: Float
        get() {
            val hidden = draggable.anchors.positionOf(PlayerSheetValue.COLLAPSED)
            val offset = draggable.offset
            if (hidden.isNaN() || hidden <= 0f || offset.isNaN())
                return if (draggable.currentValue == PlayerSheetValue.EXPANDED) 1f else 0f
            return (1f - offset / hidden).coerceIn(0f, 1f)
        }

    /** Whether the player is open or opening, going back collapses it then. */
    val isExpanded: Boolean
        get() = draggable.targetValue == PlayerSheetValue.EXPANDED

    suspend fun expand() = draggable.animateTo(PlayerSheetValue.EXPANDED)

    suspend fun collapse() = draggable.animateTo(PlayerSheetValue.COLLAPSED)

    /** Moves the player by [delta] pixels, down when positive, like a finger does. */
    internal fun dragBy(delta: Float): Float = draggable.dispatchRawDelta(delta)

    /** Whether the player is off its open place, like halfway dragged down. */
    internal val isMoved: Boolean
        get() = draggable.offset.let { !it.isNaN() && it > 0f }

    /**
     * Goes where a drag let go at [velocity], in pixels per second, sends it: closed or open when
     * faster than [threshold] down or up, otherwise the nearest of the two.
     */
    internal suspend fun settle(velocity: Float, threshold: Float) = draggable.animateTo(
        when {
            velocity > threshold -> PlayerSheetValue.COLLAPSED
            velocity < -threshold -> PlayerSheetValue.EXPANDED
            fraction < 0.5f -> PlayerSheetValue.COLLAPSED
            else -> PlayerSheetValue.EXPANDED
        }
    )

    companion object {

        /** Keeps whether the player was open, like across a rotation. */
        val Saver: Saver<PlayerSheetState, PlayerSheetValue> = Saver(
            save = { it.draggable.settledValue },
            restore = { PlayerSheetState(it) },
        )
    }
}

@Composable
fun rememberPlayerSheetState(): PlayerSheetState =
    rememberSaveable(saver = PlayerSheetState.Saver) {
        PlayerSheetState(PlayerSheetValue.COLLAPSED)
    }

/** The player of the app, for the mini players to open it. `null` where there is none. */
val LocalPlayerSheet = staticCompositionLocalOf<PlayerSheetState?> { null }

/**
 * Lets a list in the player drag it down when the list is at its top as the finger goes down, and
 * back up before the list scrolls again. A list that scrolled during the drag never closes the
 * player in the same drag: reaching the top of the list is not a swipe to close, the finger lifts
 * and swipes again. Only the finger moves the player, a fling of the list never does.
 *
 * @param threshold speed in pixels per second above which a drag let go goes where it heads
 */
private class PlayerSheetScroll(
    private val state: PlayerSheetState,
    private val threshold: Float,
) : NestedScrollConnection {

    /** Whether the list moved since the finger went down. */
    private var listScrolled = false

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput || available.y >= 0f || !state.isMoved)
            return Offset.Zero
        return Offset(0f, state.draggable.dispatchRawDelta(available.y))
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (consumed.y != 0f) listScrolled = true
        if (available.y <= 0f || listScrolled) return Offset.Zero
        return Offset(0f, state.draggable.dispatchRawDelta(available.y))
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        // The drag is over
        listScrolled = false
        if (!state.isMoved) return Velocity.Zero
        state.settle(available.y, threshold)
        return available
    }
}

/**
 * The full player, drawn over everything else in the window. Collapsed it waits below the
 * window, the mini player drags it up or opens it with a tap ([LocalPlayerSheet]). Dragging it
 * down and going back close it, the back gesture shrinks it as it goes.
 * It closes by itself when there is nothing to play anymore.
 */
@Composable
fun PlayerSheet(
    state: PlayerSheetState,
    modifier: Modifier = Modifier,
    controller: PlaybackController = koinInject(),
) {
    val playback by controller.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val isOpen by remember(state) { derivedStateOf { state.fraction > 0f } }
    var backProgress by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val listScroll = remember(state, density) {
        PlayerSheetScroll(state, with(density) { SETTLE_VELOCITY.toPx() })
    }

    LaunchedEffect(playback.hasMiniPlayer) {
        if (!playback.hasMiniPlayer && state.draggable.currentValue != PlayerSheetValue.COLLAPSED)
            state.collapse()
    }

    // Only composed while open: a handler added last goes first, the screens below were added
    // before it then. It leaves as the player collapses, so the collapse runs outside of it.
    if (state.isExpanded)
        PredictiveBackHandler { progress ->
            try {
                progress.collect { backProgress = it.progress }
            } catch (e: CancellationException) {
                backProgress = 0f
                throw e
            }
            scope.launch {
                state.collapse()
                backProgress = 0f
            }
        }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                // Stays where it is: the nearest anchor to the old offset can be the other one
                // once the height changes, like collapsed in landscape turning upright
                state.draggable.updateAnchors(
                    DraggableAnchors {
                        PlayerSheetValue.COLLAPSED at size.height.toFloat()
                        PlayerSheetValue.EXPANDED at 0f
                    },
                    state.draggable.targetValue,
                )
            },
    ) {
        val item = playback.current
        if (isOpen && item != null)
            FullPlayer(
                item = item,
                index = playback.index,
                isPlaying = playback.isPlaying,
                repeatMode = playback.repeatMode,
                isShuffled = playback.isShuffled,
                controller = controller,
                modifier = Modifier
                    .offset { IntOffset(0, state.draggable.offset.roundToInt()) }
                    .graphicsLayer {
                        val scale = 1f - backProgress * BACK_SCALE
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .nestedScroll(listScroll)
                    .anchoredDraggable(state.draggable, Orientation.Vertical),
            )
    }
}

/**
 * The full player: [PlayerTab.PLAYER] with the song playing in the middle, its lyrics on the
 * left and the queue on the right, as pages to swipe between or pick with the tabs at the
 * bottom, the buttons of the page shown under them. It always opens on the player. The song's
 * cover blurred stays behind every page, more covered by the color away from the player so the
 * text reads.
 *
 * On a wide window (see [isSideBySide]) the song playing stays in a pane at the start, its cover
 * whole, and the lyrics and the queue are the pages beside it, opening on the queue. The blurred
 * cover fills the whole player there, with no fade into the color.
 *
 * @param index where [item] is in the queue, `-1` when unknown
 */
@Composable
private fun FullPlayer(
    item: MediaItem,
    index: Int,
    isPlaying: Boolean,
    repeatMode: RepeatMode,
    isShuffled: Boolean,
    controller: PlaybackController,
    modifier: Modifier = Modifier,
) = Surface(modifier = modifier.fillMaxSize()) {
    // Not straight in the surface, which would stretch every layer to its whole size
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val wide = isSideBySide(maxWidth, maxHeight)
        val paneWidth = headerPaneWidth(maxWidth)
        val coverHeight = maxHeight * COVER_HEIGHT
        val tabs = if (wide) WIDE_TABS else PlayerTab.entries
        val covers = rememberSongThumbnails(item, HEADER_ARTWORK)
        // Made again each time the player opens, the player is composed only while open, and
        // when the window turns wide or narrow, which have their own pages
        val pagerState = key(wide) {
            rememberPagerState(
                initialPage = tabs.indexOf(if (wide) PlayerTab.QUEUE else PlayerTab.PLAYER)
            ) { tabs.size }
        }
        val scope = rememberCoroutineScope()
        val shuffledOrder by controller.shuffledOrder.collectAsStateWithLifecycle()
        // Where the song playing shows in the queue's list, which follows the shuffled order
        val currentRow = shuffledOrder?.indexOf(index)?.takeIf { it >= 0 } ?: index
        val latestCurrentRow by rememberUpdatedState(currentRow)
        // Out here for the buttons under the tabs, the page itself goes when swiped away
        val queueList =
            rememberLazyListState(initialFirstVisibleItemIndex = (currentRow - 1).coerceAtLeast(0))
        // Another order puts the song playing elsewhere in the list, it goes back to it
        LaunchedEffect(shuffledOrder != null) {
            queueList.requestScrollToItem((latestCurrentRow - 1).coerceAtLeast(0))
        }
        var queueMode by remember { mutableStateOf(CoverEditMode.NONE) }
        // Download buttons over the queue's covers, never with a mode on
        var queueDownloads by remember { mutableStateOf(false) }
        val lyricsControls = remember(item.mediaId) { LyricsControls() }
        val latestLyricsControls by rememberUpdatedState(lyricsControls)
        // The buttons of a page turn back off once another page is shown
        LaunchedEffect(pagerState, tabs) {
            snapshotFlow { tabs[pagerState.currentPage] }.collect { tab ->
                if (tab != PlayerTab.QUEUE) {
                    queueMode = CoverEditMode.NONE
                    queueDownloads = false
                }
                if (tab != PlayerTab.LYRICS) latestLyricsControls.reset()
            }
        }
        // What the picture-in-picture window shows follows the page, see PictureInPicture
        val pip = koinInject<PictureInPicture>()
        val onLyricsPage by remember(pagerState, tabs) {
            derivedStateOf { tabs[pagerState.currentPage] == PlayerTab.LYRICS }
        }
        // Any part of the lyrics page on screen, unlike merely made ahead of a swipe
        val lyricsShown by remember(pagerState, tabs) {
            derivedStateOf {
                pagerState.layoutInfo.visiblePagesInfo.any { tabs[it.index] == PlayerTab.LYRICS }
            }
        }
        val syncedLyrics = lyricsControls.shown?.content as? SyncedLyrics
        LaunchedEffect(pip, onLyricsPage, syncedLyrics) {
            pip.onLyricsPage = onLyricsPage
            pip.lyrics = syncedLyrics.takeIf { onLyricsPage }
        }
        DisposableEffect(pip) {
            onDispose {
                pip.onLyricsPage = false
                pip.lyrics = null
            }
        }
        // Songs can't be moved while shuffled, like when shuffle is turned on from the notification
        LaunchedEffect(isShuffled) {
            if (isShuffled && queueMode == CoverEditMode.REORDER) queueMode = CoverEditMode.NONE
        }
        val page: @Composable (PlayerTab, PaddingValues) -> Unit = { tab, padding ->
            when (tab) {
                PlayerTab.PLAYER -> NowPlayingPage(
                    item = item,
                    covers = covers,
                    isPlaying = isPlaying,
                    repeatMode = repeatMode,
                    isShuffled = isShuffled,
                    controller = controller,
                    coverHeight = coverHeight,
                )

                PlayerTab.LYRICS -> LyricsPage(
                    item = item,
                    isPlaying = isPlaying,
                    isShown = lyricsShown,
                    controller = controller,
                    controls = lyricsControls,
                    contentPadding = padding,
                )

                PlayerTab.QUEUE -> ProvideDownloadProgress(queueDownloads) {
                    QueuePage(
                        controller = controller,
                        currentIndex = index,
                        mode = queueMode,
                        downloadButtons = queueDownloads,
                        listState = queueList,
                        contentPadding = padding,
                    )
                }
            }
        }
        val pageButtons: @Composable (Modifier) -> Unit = { buttonsModifier ->
            PageButtons(
                pagerState = pagerState,
                tabs = tabs,
                item = item,
                controller = controller,
                lyricsControls = lyricsControls,
                queueMode = queueMode,
                isShuffled = isShuffled,
                onQueueModeChange = {
                    if (it != CoverEditMode.NONE) queueDownloads = false
                    queueMode = it
                },
                queueDownloads = queueDownloads,
                onQueueDownloadsChange = {
                    if (it) queueMode = CoverEditMode.NONE
                    queueDownloads = it
                },
                onLocate = {
                    scope.launch {
                        queueList.animateScrollToItem((currentRow - 1).coerceAtLeast(0))
                    }
                },
                modifier = buttonsModifier,
            )
        }

        if (wide) {
            HorizontalPlayer(
                pagerState = pagerState,
                tabs = tabs,
                covers = covers,
                paneWidth = paneWidth,
                nowPlaying = { paneModifier ->
                    NowPlayingPane(
                        item = item,
                        covers = covers,
                        isPlaying = isPlaying,
                        repeatMode = repeatMode,
                        isShuffled = isShuffled,
                        controller = controller,
                        modifier = paneModifier,
                    )
                },
                page = page,
                pageButtons = pageButtons,
            )
        } else {
            VerticalPlayer(
                pagerState = pagerState,
                tabs = tabs,
                covers = covers,
                page = page,
                pageButtons = pageButtons,
            )
        }
        // The app's messages show under the sheet, these show over the player, above the tabs
        MessageHost(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = BUTTON_BAR_HEIGHT + TAB_BAR_HEIGHT)
        )
    }
}

/**
 * The full player on an upright window: every page in the pager, the song's cover blurred behind
 * them fading into the color at the bottom, the tabs and the page's buttons over the bottom of the
 * lists, see [FullPlayer].
 *
 * @param page draws a page, given the room it leaves around its list
 * @param pageButtons draws the bar of the page shown, given where it goes
 */
@Composable
private fun VerticalPlayer(
    pagerState: PagerState,
    tabs: List<PlayerTab>,
    covers: List<Any>,
    page: @Composable (PlayerTab, PaddingValues) -> Unit,
    pageButtons: @Composable (Modifier) -> Unit,
) = Box(Modifier.fillMaxSize()) {
    val background = MaterialTheme.colorScheme.background
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navigationBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // From top to bottom, the sides are cut
    PlayerBackdrop(covers)
    // The same behind every page, as blurred and dark as the player's dialog says: swiping moves
    // the pages only

    // Under the status bar and above the tabs, the lists scroll behind both
    val pagePadding = PaddingValues(
        top = statusBarHeight,
        bottom = navigationBarHeight + BOTTOM_BAR_HEIGHT,
    )
    HorizontalPager(state = pagerState, modifier = Modifier.matchParentSize()) { index ->
        page(tabs[index], pagePadding)
    }

    // Keeps the status bar readable on a light cover
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(SHADE_HEIGHT)
            .background(
                Brush.verticalGradient(
                    listOf(background.copy(alpha = SHADE_ALPHA), Color.Transparent)
                )
            ),
    )
    // Solid color behind the tabs and their buttons, the lists scroll behind it
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(TAB_BAR_HEIGHT + BUTTON_BAR_HEIGHT + navigationBarHeight)
            .background(background),
    )
    PlayerTabRow(
        pagerState = pagerState,
        tabs = tabs,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = BUTTON_BAR_HEIGHT)
            .height(TAB_BAR_HEIGHT),
    )
    pageButtons(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .height(BUTTON_BAR_HEIGHT)
    )
}

/**
 * The full player on a wide window ([isSideBySide]): the song playing in a pane at the start
 * ([nowPlaying]), the lyrics and the queue beside it with their tabs and buttons under them, all
 * over the song's cover blurred, with no fade into the color, see [FullPlayer].
 *
 * @param paneWidth how wide the song's pane is
 * @param nowPlaying draws the song's pane, given its size and room
 * @param page draws a page, given the room it leaves around its list
 * @param pageButtons draws the bar of the page shown, given where it goes
 */
@Composable
private fun HorizontalPlayer(
    pagerState: PagerState,
    tabs: List<PlayerTab>,
    covers: List<Any>,
    paneWidth: Dp,
    nowPlaying: @Composable (Modifier) -> Unit,
    page: @Composable (PlayerTab, PaddingValues) -> Unit,
    pageButtons: @Composable (Modifier) -> Unit,
) = Box(Modifier.fillMaxSize()) {
    val background = MaterialTheme.colorScheme.background
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    PlayerBackdrop(covers)
    Row(Modifier.fillMaxSize()) {
        nowPlaying(
            Modifier
                .width(paneWidth)
                .fillMaxHeight()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical)
                )
        )
        // The color over the cover behind the lyrics and the queue, so their text reads
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(background.copy(alpha = PAGE_SCRIM_ALPHA))
                .windowInsetsPadding(
                    WindowInsets.safeDrawing
                        .only(WindowInsetsSides.End + WindowInsetsSides.Bottom)
                )
        ) {
            // The lists end above the tabs, nothing scrolls behind them
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
            ) { index ->
                page(tabs[index], PaddingValues(top = statusBarHeight, bottom = 24.dp))
            }
            PlayerTabRow(
                pagerState = pagerState,
                tabs = tabs,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TAB_BAR_HEIGHT),
            )
            pageButtons(
                Modifier
                    .fillMaxWidth()
                    .height(BUTTON_BAR_HEIGHT)
            )
        }
    }
}

/**
 * The tabs of the player's [tabs], with a track across all of them on top and the selected one's
 * part of it.
 */
@Composable
private fun PlayerTabRow(
    pagerState: PagerState,
    tabs: List<PlayerTab>,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()

    SecondaryTabRow(
        selectedTabIndex = pagerState.currentPage,
        containerColor = Color.Transparent,
        indicator = {
            // The row places them at its bottom, they fill the height to draw at the top
            val atTop = Modifier
                .fillMaxHeight()
                .wrapContentHeight(Alignment.Top)
            // A track across every tab, given one tab's width it overflows to the end
            TabRowDefaults.SecondaryIndicator(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier
                    .tabIndicatorLayout { measurable, constraints, tabPositions ->
                        val width = tabPositions.lastOrNull()?.right?.roundToPx() ?: 0
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = width, maxWidth = width)
                        )
                        layout(constraints.maxWidth, placeable.height) {
                            placeable.place(0, 0)
                        }
                    }
                    .then(atTop),
            )
            // The selected tab's part of it
            TabRowDefaults.SecondaryIndicator(
                Modifier
                    .tabIndicatorOffset(pagerState.currentPage, matchContentSize = false)
                    .then(atTop)
            )
        },
        divider = {},
        modifier = modifier,
    ) {
        CompositionLocalProvider(LocalRippleConfiguration provides null) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    text = { Text(stringResource(tab.label)) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * The bar under the tabs, with the buttons of the page shown. They fade in and out with the
 * finger between the pages.
 *
 * @param tabs the pages of the pager, in its order
 */
@Composable
private fun PageButtons(
    pagerState: PagerState,
    tabs: List<PlayerTab>,
    item: MediaItem,
    controller: PlaybackController,
    lyricsControls: LyricsControls,
    queueMode: CoverEditMode,
    isShuffled: Boolean,
    onQueueModeChange: (CoverEditMode) -> Unit,
    queueDownloads: Boolean,
    onQueueDownloadsChange: (Boolean) -> Unit,
    onLocate: () -> Unit,
    modifier: Modifier = Modifier,
) = Box(contentAlignment = Alignment.Center, modifier = modifier) {
    // Composed only while some of their page shows, no one taps buttons that can't be seen
    val playerShown by remember(pagerState, tabs) {
        derivedStateOf { pagerState.distanceTo(PlayerTab.PLAYER, tabs) < 1f }
    }
    val lyricsShown by remember(pagerState, tabs) {
        derivedStateOf { pagerState.distanceTo(PlayerTab.LYRICS, tabs) < 1f }
    }
    val queueShown by remember(pagerState, tabs) {
        derivedStateOf { pagerState.distanceTo(PlayerTab.QUEUE, tabs) < 1f }
    }
    if (playerShown)
        PlayerButtons(
            item = item,
            controller = controller,
            modifier = Modifier.graphicsLayer {
                alpha = 1f - pagerState.distanceTo(PlayerTab.PLAYER, tabs)
            },
        )
    if (lyricsShown)
        LyricsButtons(
            item = item,
            controls = lyricsControls,
            modifier = Modifier.graphicsLayer {
                alpha = 1f - pagerState.distanceTo(PlayerTab.LYRICS, tabs)
            },
        )
    if (queueShown)
        QueueButtons(
            controller = controller,
            mode = queueMode,
            isShuffled = isShuffled,
            onModeChange = onQueueModeChange,
            downloadButtons = queueDownloads,
            onDownloadButtonsChange = onQueueDownloadsChange,
            onLocate = onLocate,
            modifier = Modifier.graphicsLayer {
                alpha = 1f - pagerState.distanceTo(PlayerTab.QUEUE, tabs)
            },
        )
}

/**
 * How many pages [tab] is from the page shown, up to `1`, `1` when [tabs] doesn't have it. It
 * changes with the finger.
 */
private fun PagerState.distanceTo(tab: PlayerTab, tabs: List<PlayerTab>): Float {
    val page = tabs.indexOf(tab)
    if (page < 0) return 1f
    return abs(currentPage + currentPageOffsetFraction - page).coerceAtMost(1f)
}

/**
 * The cover blurred behind the whole player, as blurred and as dark as the settings of
 * [PlayerBackgroundDialog] say.
 */
@Composable
private fun BoxScope.PlayerBackdrop(covers: List<Any>) {
    val strength by Preferences.PLAYER_BLUR_STRENGTH.collectAsStateWithLifecycle()
    val backdrop by Preferences.PLAYER_BLUR_BACKDROP.collectAsStateWithLifecycle()

    BlurredCover(covers, HEAVY_BLUR.scaled(strength), Modifier.matchParentSize())
    if (backdrop > 0)
        Box(
            Modifier
                .matchParentSize()
                .background(Color.Black.copy(alpha = backdrop / 100f))
        )
}

/**
 * The song playing, large: its cover across the top [COVER_HEIGHT] of the player, fading out
 * into the same cover blurred behind the whole player; under it its name between the dislike
 * and like buttons, its badges on a bar to move in it, and the buttons to shuffle, go back, play
 * or pause, skip and repeat above the tabs.
 */
@Composable
private fun NowPlayingPage(
    item: MediaItem,
    covers: List<Any>,
    isPlaying: Boolean,
    repeatMode: RepeatMode,
    isShuffled: Boolean,
    controller: PlaybackController,
    coverHeight: Dp,
) = Box(modifier = Modifier.fillMaxSize()) {
    var editsBackground by remember { mutableStateOf(false) }
    if (editsBackground) PlayerBackgroundDialog(onDismiss = { editsBackground = false })
    val showStats = koinInject<StatsForNerdsSwitch>().isOn

    if (showStats) {
        StatsForNerds(
            item = item,
            controller = controller,
            modifier = Modifier
                .fillMaxWidth()
                .height(coverHeight)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 24.dp, vertical = 16.dp),
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(coverHeight)
                .onHold { editsBackground = true }
                // Its bottom turns see-through, so it dissolves into the blurred cover
                .mask { Brush.verticalGradient(*easedStops(1f - COVER_FADE, rising = false)) },
        ) {
            // Fills the height, the sides are cut
            Thumbnail(
                models = covers,
                shape = RectangleShape,
                modifier = Modifier.matchParentSize(),
                // A list's small cover in memory only stands in while the sharp one loads
                minCachedSize = coverHeight,
            )
            // The same cover blurred over it, more and more of it as the cover fades out
            val strength by Preferences.PLAYER_BLUR_STRENGTH.collectAsStateWithLifecycle()
            BlurredCover(
                models = covers,
                blur = COVER_BLUR.scaled(strength),
                modifier = Modifier
                    .matchParentSize()
                    .mask {
                        Brush.verticalGradient(*easedStops(1f - COVER_FADE, rising = true))
                    },
            )
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .padding(top = coverHeight)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = BOTTOM_BAR_HEIGHT)
            .padding(horizontal = 24.dp),
    ) {
        NowPlayingInfo(item, isPlaying, controller)
        Spacer(Modifier.weight(1f))
        PlaybackControls(isPlaying, repeatMode, isShuffled, controller)
        Spacer(Modifier.weight(1f))
    }
}

/**
 * The song playing in the pane of a wide player: its cover whole, its name between the dislike
 * and like buttons, the seek bar and the playback buttons, centered in the pane's height, and the
 * player's own buttons at the bottom, level with the buttons of the pages beside it. A pane too
 * short for the cover leaves it out, the blurred cover shows it behind.
 */
@Composable
private fun NowPlayingPane(
    item: MediaItem,
    covers: List<Any>,
    isPlaying: Boolean,
    repeatMode: RepeatMode,
    isShuffled: Boolean,
    controller: PlaybackController,
    modifier: Modifier = Modifier,
) = Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
    var editsBackground by remember { mutableStateOf(false) }
    if (editsBackground) PlayerBackgroundDialog(onDismiss = { editsBackground = false })

    val showStats = koinInject<StatsForNerdsSwitch>().isOn
    if (showStats) {
        // Takes what the song's name and buttons leave, however little, and scrolls in it
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = PANE_PADDING),
        ) {
            StatsForNerds(
                item = item,
                controller = controller,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
            )
            NowPlayingInfo(item, isPlaying, controller)
            Spacer(Modifier.height(8.dp))
            PlaybackControls(isPlaying, repeatMode, isShuffled, controller)
        }
    } else {
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val cover = min(
                maxWidth - PANE_PADDING * 2,
                maxHeight - PANE_PADDING * 2 - PANE_CONTROLS_HEIGHT,
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(PANE_PADDING),
            ) {
                if (cover >= PANE_MIN_COVER) {
                    val shape = MaterialTheme.shapes.large
                    Thumbnail(
                        models = covers,
                        shape = shape,
                        modifier = Modifier
                            .size(cover)
                            .shadow(24.dp, shape)
                            .onHold { editsBackground = true },
                        // A list's small cover in memory only stands in while the sharp one loads
                        minCachedSize = cover,
                    )
                    Spacer(Modifier.height(24.dp))
                }
                NowPlayingInfo(item, isPlaying, controller)
                Spacer(Modifier.height(8.dp))
                PlaybackControls(isPlaying, repeatMode, isShuffled, controller)
            }
        }
    }
    // Where the pages beside it have theirs, under their tabs
    PlayerButtons(
        item = item,
        controller = controller,
        modifier = Modifier.height(BUTTON_BAR_HEIGHT),
    )
}

/**
 * The song playing's name and artists between the dislike and like buttons, its badges and the
 * seek bar under them.
 */
@Composable
private fun NowPlayingInfo(
    item: MediaItem,
    isPlaying: Boolean,
    controller: PlaybackController,
) {
    val metadata = item.mediaMetadata
    val reaction = rememberSongReaction(item)
    val artistTap = rememberArtistTap(item)
    val outlineWidth by Preferences.PLAYER_TEXT_OUTLINE_WIDTH.collectAsStateWithLifecycle()

    // The list of the artists, when a song has several
    artistTap.sheet()
    Row(verticalAlignment = Alignment.CenterVertically) {
        ReactionButton(
            isSet = reaction.reaction == Reaction.DISLIKED,
            enabled = reaction.reaction != null,
            setIcon = R.drawable.thumb_down,
            unsetIcon = R.drawable.thumb_down_outline,
            description = stringResource(Res.string.semantic_dislike),
            setDescription = stringResource(Res.string.semantic_remove_dislike),
            // Also takes it out of the queue
            onClick = reaction.toggleDislike,
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f),
        ) {
            PlayerText(
                outlineWidth = outlineWidth,
                text = metadata.title?.toString().orEmpty(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // The artist's page, or a list of them for a song with several; no ripple, like the
            // artist name of an album page
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clickable(
                    interactionSource = null,
                    indication = null,
                    enabled = artistTap.enabled && !artistTap.loading,
                    role = Role.Button,
                    onClick = artistTap.onClick,
                ),
            ) {
                Box(Modifier.weight(1f, fill = false)) {
                    PlayerText(
                        outlineWidth = outlineWidth,
                        text = (metadata.artist ?: metadata.subtitle)?.toString().orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (artistTap.loading)
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            }
        }
        ReactionButton(
            isSet = reaction.reaction == Reaction.LIKED,
            enabled = reaction.reaction != null,
            setIcon = R.drawable.thumb_up,
            unsetIcon = R.drawable.thumb_up_outline,
            description = stringResource(Res.string.semantic_like),
            setDescription = stringResource(Res.string.semantic_remove_like),
            onClick = reaction.toggleLike,
        )
    }
    Spacer(Modifier.height(16.dp))
    // Close above the bar, the like buttons show the user's reaction already
    ItemBadges(
        item = item,
        showReactions = false,
        size = BADGE_SIZE,
        modifier = Modifier.overlapBelow(BADGES_OVERLAP),
    )
    SeekBar(item, isPlaying, controller, outlineWidth)
}

/** The buttons to shuffle, go back, play or pause, skip and repeat, spread across the width. */
@Composable
private fun PlaybackControls(
    isPlaying: Boolean,
    repeatMode: RepeatMode,
    isShuffled: Boolean,
    controller: PlaybackController,
) = Row(
    horizontalArrangement = Arrangement.SpaceEvenly,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
) {
    ModeButton(
        icon = R.drawable.shuffle,
        description = if (isShuffled) stringResource(Res.string.semantic_shuffle_on) else stringResource(
            Res.string.semantic_shuffle_off
        ),
        isOn = isShuffled,
        onClick = controller::toggleShuffle,
    )
    ControlButton(
        R.drawable.skip_previous,
        stringResource(R.string.semantic_previous),
        controller::previous
    )
    ControlButton(
        icon = if (isPlaying) R.drawable.pause else R.drawable.play_arrow,
        description = if (isPlaying) stringResource(R.string.semantic_pause) else stringResource(
            R.string.semantic_play
        ),
        onClick = controller::togglePlay,
        iconSize = 56.dp,
    )
    ControlButton(
        R.drawable.skip_next,
        stringResource(R.string.semantic_skip_next),
        controller::next
    )
    ModeButton(
        icon = painterResource(
            if (repeatMode == RepeatMode.ONE) Res.drawable.repeat_one else Res.drawable.repeat
        ),
        description = when (repeatMode) {
            RepeatMode.OFF -> stringResource(Res.string.semantic_repeat_off)
            RepeatMode.ONE -> stringResource(Res.string.semantic_repeat_one)
            RepeatMode.ALL -> stringResource(Res.string.semantic_repeat_all)
        },
        isOn = repeatMode != RepeatMode.OFF,
        onClick = controller::cycleRepeat,
    )
}

/**
 * Stops of a gradient of [color] that stays as it is up to [from] and then eases to its end:
 * from see-through to [opacity] when [rising], from [opacity] to see-through otherwise. A
 * straight gradient shows where it starts and ends, an eased one doesn't.
 */
private fun easedStops(
    from: Float,
    rising: Boolean,
    color: Color = Color.Black,
    opacity: Float = 1f,
): Array<Pair<Float, Color>> {
    val eased = List(EASED_STOPS + 1) { i ->
        val t = i.toFloat() / EASED_STOPS
        // Smoothstep: slow at both ends
        val amount = t * t * (3f - 2f * t)
        val alpha = opacity * if (rising) amount else 1f - amount
        (from + (1f - from) * t) to color.copy(alpha = alpha)
    }
    return (listOf(0f to eased.first().second) + eased).toTypedArray()
}

/**
 * Keeps what this draws as much as [brush] is opaque, see-through where it is see-through. The
 * brush is made for the size drawn.
 */
private fun Modifier.mask(brush: DrawScope.() -> Brush): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(brush = brush(), blendMode = BlendMode.DstIn)
        }

/**
 * Lets the next item in a column start [amount] higher, over the bottom of this one. For room an
 * item keeps empty at its top, like the slider's touch area above its track.
 */
private fun Modifier.overlapBelow(amount: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = (placeable.height - amount.roundToPx()).coerceAtLeast(0)
    layout(placeable.width, height) { placeable.place(0, 0) }
}

/**
 * A dislike or like button: [setIcon] in the primary color while [isSet], [unsetIcon] otherwise.
 * Off while the song can't be rated yet.
 */
@Composable
private fun ReactionButton(
    isSet: Boolean,
    enabled: Boolean,
    @DrawableRes setIcon: Int,
    @DrawableRes unsetIcon: Int,
    description: String,
    setDescription: String,
    onClick: () -> Unit,
) = Tooltip(if (isSet) setDescription else description) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painter = painterResource(if (isSet) setIcon else unsetIcon),
            contentDescription = if (isSet) setDescription else description,
            tint = if (isSet) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        )
    }
}

/**
 * A small button of the player for a mode, like shuffle or repeat: in the primary color while
 * [isOn], dimmed otherwise, so play stays the main button.
 *
 * @param dimmed whether it looks disabled while it still takes taps, to say why it can't be used
 */
@Composable
internal fun ModeButton(
    @DrawableRes icon: Int,
    description: String,
    isOn: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    dimmed: Boolean = false,
) = ModeButton(painterResource(icon), description, isOn, onClick, enabled, dimmed)

/** The [ModeButton] of an icon that is already a [icon] painter, like a shared compose resource. */
@Composable
internal fun ModeButton(
    icon: Painter,
    description: String,
    isOn: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    dimmed: Boolean = false,
) = Tooltip(description) {
    IconButton(onClick = onClick, enabled = enabled) {
        val tint = if (isOn)
            MaterialTheme.colorScheme.primary
        else
            MaterialTheme.colorScheme.onSurfaceVariant
        Icon(
            painter = icon,
            contentDescription = description,
            // A tint of its own, the button can't dim it while it is off
            tint = if (enabled && !dimmed) tint else tint.copy(alpha = DISABLED_ALPHA),
        )
    }
}

/** A large button of the player, the icon alone without anything around it. */
@Composable
private fun ControlButton(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    iconSize: Dp = 40.dp,
) = Tooltip(description) {
    IconButton(onClick = onClick, modifier = Modifier.size(iconSize + 24.dp)) {
        Icon(painterResource(icon), contentDescription = description, Modifier.size(iconSize))
    }
}
