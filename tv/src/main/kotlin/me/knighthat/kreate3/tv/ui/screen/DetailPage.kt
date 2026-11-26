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

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import kotlinx.coroutines.launch
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.semantic_add_to_queue
import me.knighthat.kreate3.composeapp.resources.semantic_more
import me.knighthat.kreate3.composeapp.resources.semantic_play_all
import me.knighthat.kreate3.composeapp.resources.semantic_play_next
import me.knighthat.kreate3.composeapp.resources.semantic_shuffle
import me.knighthat.kreate3.tv.ui.component.EdgeClearBringIntoViewSpec
import me.knighthat.kreate3.tv.ui.component.FADING_EDGE_LENGTH
import me.knighthat.kreate3.tv.ui.component.LibraryCard
import me.knighthat.kreate3.tv.ui.component.QueueAction
import me.knighthat.kreate3.tv.ui.component.QuickActionButton
import me.knighthat.kreate3.tv.ui.component.UNSELECTED_ALPHA
import me.knighthat.kreate3.tv.ui.component.cardCover
import me.knighthat.kreate3.tv.ui.component.rememberQueueActions
import me.knighthat.kreate3.tv.ui.component.rememberSongClick
import me.knighthat.kreate3.tv.ui.component.verticalFadingEdges
import me.knighthat.kreate3.ui.component.formatDuration
import me.knighthat.kreate3.ui.component.memoryCacheKey
import me.knighthat.kreate3.ui.navigation.Tab
import me.knighthat.kreate3.ui.theme.rememberCoverSeed
import me.knighthat.kreate3.ui.theme.rememberCoverShade
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import me.knighthat.kreate3.composeapp.R as AppR

/** Share of the page's width the header pane takes, like the phone's side-by-side page. */
private const val HEADER_PANE_FRACTION = 0.4f

private val HEADER_PANE_MIN_WIDTH = 280.dp

/** Room on each side of what the header pane holds. */
private val HEADER_PANE_PADDING = 24.dp

/** Share of the pane's height the cover takes at most, the rest is for the texts under it. */
private const val HEADER_PANE_COVER_HEIGHT = 0.45f

/** Width of a card of a [shelf]. */
private val SHELF_CARD_WIDTH = 160.dp

/** Lines of the description shown on the page, the dialog shows it whole. */
private const val DESCRIPTION_LINES = 3

/** How far one press of Up or Down scrolls the description dialog. */
private const val DESCRIPTION_SCROLL_STEP = 240f

/** What a detail page is doing: reading its item, showing it or failing with a reason. */
sealed interface DetailStatus {

    data object Loading : DetailStatus

    data object Ready : DetailStatus

    data class Failed(val reason: String) : DetailStatus
}

/**
 * The quick actions over a detail page's list, the phone's buttons of a wide page's list bar,
 * each doing its [action] with the page's songs. [MORE] sits apart at the end and does nothing
 * yet.
 */
private enum class QuickAction(
    @param:DrawableRes val icon: Int,
    val label: StringResource,
    val action: QueueAction?,
) {
    PLAY(AppR.drawable.play_arrow, Res.string.semantic_play_all, QueueAction.PLAY),
    SHUFFLE(AppR.drawable.shuffle, Res.string.semantic_shuffle, QueueAction.SHUFFLE),
    PLAY_NEXT(AppR.drawable.queue_play_next, Res.string.semantic_play_next, QueueAction.PLAY_NEXT),
    ENQUEUE(AppR.drawable.playlist_add, Res.string.semantic_add_to_queue, QueueAction.ENQUEUE),
    MORE(AppR.drawable.more_vert, Res.string.semantic_more, null)
}

/** What picking a song row of the page does, see [DetailPage]'s `shownSongs`. */
private val LocalSongClick = staticCompositionLocalOf<(MediaItem) -> Unit> { {} }

/**
 * How a detail page's header pane looks, after the phone's page on a wide screen.
 */
enum class HeaderStyle {
    /** Filled with a dark shade of the cover, the cover in the middle, white texts. */
    ALBUM,

    /** The picture fills the pane, shaded, with the name at its bottom. */
    ARTIST,

    /** The cover blurred over the whole pane, toned toward the page, the cover in the middle. */
    PLAYLIST
}

/** Shade over an artist's picture at the top of the pane. */
private const val PICTURE_TOP_SHADE_ALPHA = 0.7f

/** Shade over an artist's picture at the bottom of the pane, under the name. */
private const val PICTURE_BOTTOM_SHADE_ALPHA = 0.8f

/** How much of the page's color lies over a playlist's blurred cover. */
private const val FIELD_ALPHA = 0.55f

/** Edge of the picture a playlist's blurred cover is made from. */
private const val FIELD_SAMPLE_SIZE = 16

private val FIELD_BLUR = 48.dp

/** Text under the name on the shade, a little dimmer than the name. */
private const val TINTED_SECONDARY_ALPHA = 0.75f

/** Room the name and details take at the top of an album's pane. */
private val PANE_TITLE_HEIGHT = 88.dp

/**
 * An album, artist or playlist laid out like the phone's page on a wide screen: a header pane at
 * the start, edge to edge, that never takes the cursor, and the content beside it on the page's
 * dim surface: the quick action buttons at its top (the cursor starts on the first), then the
 * [description] in a box that opens it whole, then what [content] lists. The spinner or the
 * reason of [status] takes the list's place while it isn't [DetailStatus.Ready].
 *
 * @param style how the header pane looks
 * @param details the line under the name, like `album · 12 songs · 47 minutes`; an artist's
 * subtitle
 * @param lines what an album's or playlist's pane shows under the cover, like the artists and year
 * or the owner
 * @param cover what Coil loads for the picture, `null` for none; [placeholder] shows under it
 * @param description what the source says about the item, `null` when it says nothing
 * @param songs every song of the item, what the quick actions play or queue
 * @param shownSongs the songs the page lists: picking one plays them from it, then the player opens
 * @param safePadding the screen's overscan: the panes' backgrounds run under it, their contents
 * keep clear of it
 */
@Composable
fun DetailPage(
    style: HeaderStyle,
    name: String,
    details: String?,
    lines: List<String>,
    cover: Any?,
    @DrawableRes placeholder: Int,
    description: String?,
    status: DetailStatus,
    safePadding: PaddingValues,
    songs: suspend () -> List<MediaItem>,
    modifier: Modifier = Modifier,
    shownSongs: suspend () -> List<MediaItem> = songs,
    content: LazyListScope.() -> Unit,
) {
    var isDescriptionOpen by rememberSaveable { mutableStateOf(false) }
    val direction = LocalLayoutDirection.current
    val onAction = rememberQueueActions(songs)
    val onSongClick = rememberSongClick(null, shownSongs)

    BoxWithConstraints(modifier.fillMaxSize()) {
        val paneWidth = (maxWidth * HEADER_PANE_FRACTION).coerceAtLeast(HEADER_PANE_MIN_WIDTH)
        val start = safePadding.calculateStartPadding(direction)
        // The same room on both sides, so what is centered sits in the pane's middle
        val coverSize = min(paneWidth - start * 2, maxHeight * HEADER_PANE_COVER_HEIGHT)

        Row(Modifier.fillMaxSize()) {
            HeaderPane(
                style = style,
                name = name,
                details = details,
                lines = lines,
                cover = cover,
                coverSize = coverSize,
                placeholder = placeholder,
                padding = PaddingValues(
                    start = start,
                    top = safePadding.calculateTopPadding(),
                    end = start,
                    bottom = safePadding.calculateBottomPadding()
                ),
                modifier = Modifier
                    .width(paneWidth)
                    .fillMaxHeight()
                    .clipToBounds()
            )
            ContentPane(
                description = description,
                onOpenDescription = { isDescriptionOpen = true },
                onAction = onAction,
                onSongClick = onSongClick,
                status = status,
                padding = PaddingValues(
                    start = HEADER_PANE_PADDING,
                    top = safePadding.calculateTopPadding(),
                    end = safePadding.calculateEndPadding(direction),
                    bottom = safePadding.calculateBottomPadding()
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceDim),
                content = content
            )
        }
    }

    if (isDescriptionOpen && description != null)
        DescriptionDialog(name, description, onDismiss = { isDescriptionOpen = false })
}

/** The header pane of [style]; nothing here takes the cursor. */
@Composable
private fun HeaderPane(
    style: HeaderStyle,
    name: String,
    details: String?,
    lines: List<String>,
    cover: Any?,
    coverSize: Dp,
    @DrawableRes placeholder: Int,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
) = Box(modifier) {
    val models = remember(cover) { listOfNotNull(cover) }

    when (style) {
        HeaderStyle.ALBUM -> {
            val shade = rememberCoverShade(rememberCoverSeed(models))
            val dim = Color.White.copy(alpha = TINTED_SECONDARY_ALPHA)

            Box(
                Modifier
                    .matchParentSize()
                    .background(shade)
            )
            PaneCover(
                cover = cover,
                coverSize = coverSize,
                placeholder = placeholder,
                lines = lines,
                linesColor = dim,
                padding = padding,
                top = PANE_TITLE_HEIGHT
            )
            PaneTitle(name, details, Color.White, dim, padding)
        }

        HeaderStyle.PLAYLIST -> {
            val background = MaterialTheme.colorScheme.surfaceDim

            Box(
                Modifier
                    .matchParentSize()
                    .background(background)
            )
            // The blurred picture fills the pane, toned toward the page for the texts
            BlurredField(
                cover,
                Modifier
                    .matchParentSize()
                    .drawWithContent {
                        drawContent()
                        drawRect(background.copy(alpha = FIELD_ALPHA))
                    }
            )
            // The cover on top, its name and details under it
            PaneCover(
                cover = cover,
                coverSize = coverSize,
                placeholder = placeholder,
                lines = lines,
                linesColor = MaterialTheme.colorScheme.primary,
                padding = padding
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (details != null)
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
            }
        }

        HeaderStyle.ARTIST -> ArtistPane(name, details, cover, placeholder, padding)
    }
}

/**
 * The [name] at the top of the pane with [details] under it, where the phone's pane has its bar.
 */
@Composable
private fun PaneTitle(
    name: String,
    details: String?,
    color: Color,
    detailsColor: Color,
    padding: PaddingValues,
) {
    val direction = LocalLayoutDirection.current

    Column(
        Modifier.padding(
            start = padding.calculateStartPadding(direction),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(direction)
        )
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (details != null)
            Text(
                text = details,
                style = MaterialTheme.typography.bodyMedium,
                color = detailsColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
    }
}

/**
 * The cover in the middle of the pane, [top] under the pane's padding, with [title] and then
 * [lines] under it, all centered.
 */
@Composable
private fun BoxScope.PaneCover(
    cover: Any?,
    coverSize: Dp,
    @DrawableRes placeholder: Int,
    lines: List<String>,
    linesColor: Color,
    padding: PaddingValues,
    top: Dp = 0.dp,
    title: @Composable ColumnScope.() -> Unit = {},
) {
    val direction = LocalLayoutDirection.current
    val shape = RoundedCornerShape(12.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        modifier = Modifier
            .matchParentSize()
            .padding(
                start = padding.calculateStartPadding(direction),
                top = padding.calculateTopPadding() + top,
                end = padding.calculateEndPadding(direction),
                bottom = padding.calculateBottomPadding() + 16.dp
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(coverSize)
                .shadow(12.dp, shape)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            // Under the picture, so it stays while a cover loads or there is none
            Icon(
                painter = painterResource(placeholder),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                modifier = Modifier.size(64.dp)
            )
            if (cover != null)
                AsyncImage(
                    model = cover,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
        }
        Spacer(Modifier.height(8.dp))
        title()
        lines.forEach {
            Text(
                text = it,
                style = MaterialTheme.typography.titleSmall,
                color = linesColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * An artist's pane: their picture fills it, shaded at the top and more at the bottom, where their
 * [name] and [details] sit.
 */
@Composable
private fun BoxScope.ArtistPane(
    name: String,
    details: String?,
    cover: Any?,
    @DrawableRes placeholder: Int,
    padding: PaddingValues,
) {
    val direction = LocalLayoutDirection.current

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .matchParentSize()
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Icon(
            painter = painterResource(placeholder),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
            modifier = Modifier.size(96.dp)
        )
        if (cover != null)
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
    }
    Box(
        Modifier
            .matchParentSize()
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = PICTURE_TOP_SHADE_ALPHA),
                    0.25f to Color.Transparent,
                    0.5f to Color.Transparent,
                    1f to Color.Black.copy(alpha = PICTURE_BOTTOM_SHADE_ALPHA),
                )
            )
    )
    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            // Closer to the edge than the overscan, like the phone's name over the picture
            .padding(
                start = HEADER_PANE_PADDING,
                end = HEADER_PANE_PADDING,
                bottom = padding.calculateBottomPadding()
            )
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            textAlign = TextAlign.Start,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (details != null)
            Text(
                text = details,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                textAlign = TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
    }
}

/**
 * [cover] blurred into a field of its colors, filling [modifier]. Asked for at a tiny size under
 * a key of its own, so it never stands in for the sharp one. Android before 12 draws it unblurred
 * but just as tiny, scaled up.
 */
@Composable
fun BlurredField(cover: Any?, modifier: Modifier = Modifier) {
    if (cover == null) return
    val context = LocalContext.current
    val request = remember(cover) {
        ImageRequest.Builder(context)
            .data(cover)
            .size(FIELD_SAMPLE_SIZE)
            .memoryCacheKey(memoryCacheKey(cover)?.let { "blurred:$FIELD_SAMPLE_SIZE:$it" })
            .build()
    }

    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.blur(FIELD_BLUR)
    )
}

/** The quick actions, then the description and the list under them, inside [padding]. */
// LocalBringIntoViewSpec
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ContentPane(
    description: String?,
    onOpenDescription: () -> Unit,
    onAction: (QueueAction) -> Unit,
    onSongClick: (MediaItem) -> Unit,
    status: DetailStatus,
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val direction = LocalLayoutDirection.current
    val firstAction = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // Laid out a frame after the page is composed
        withFrameNanos {}
        firstAction.requestFocus()
    }

    Column(
        modifier.padding(
            start = padding.calculateStartPadding(direction),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(direction)
        )
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                // Coming up from the list, the cursor lands on the first button, not on the one
                // above it (the full-width rows are under all of them)
                .focusProperties { onEnter = { firstAction.requestFocus() } }
                .focusGroup()
        ) {
            QuickAction.entries.forEach {
                // The menu stays an icon at the row's end
                if (it == QuickAction.MORE) Spacer(Modifier.weight(1f))
                QuickActionButton(
                    icon = it.icon,
                    label = stringResource(it.label),
                    onClick = { it.action?.let(onAction) },
                    modifier =
                        if (it == QuickAction.entries.first())
                            Modifier.focusRequester(firstAction)
                        else
                            Modifier,
                    expand = it != QuickAction.MORE
                )
            }
        }

        when (status) {
            DetailStatus.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator()
            }

            is DetailStatus.Failed -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(status.reason, style = MaterialTheme.typography.bodyLarge)
            }

            DetailStatus.Ready -> {
                val listState = rememberLazyListState()
                val fade = with(LocalDensity.current) { FADING_EDGE_LENGTH.toPx() }
                // What gets the cursor stays clear of the fades at the edges
                val bringIntoView = remember(fade) { EdgeClearBringIntoViewSpec(fade) }

                CompositionLocalProvider(
                    LocalBringIntoViewSpec provides bringIntoView,
                    LocalSongClick provides onSongClick
                ) {
                    DetailList(
                        listState,
                        description,
                        onOpenDescription,
                        padding.calculateBottomPadding(),
                        content
                    )
                }
            }
        }
    }
}

/**
 * The [description] box, then what [content] lists, fading out at an edge it scrolls past. It
 * runs to the screen's bottom edge, its last row ends [bottom] above it.
 */
@Composable
private fun DetailList(
    listState: LazyListState,
    description: String?,
    onOpenDescription: () -> Unit,
    bottom: Dp,
    content: LazyListScope.() -> Unit,
) {
    LazyColumn(
        state = listState,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        // Room for the outline of the focused row
        contentPadding = PaddingValues(top = 4.dp, bottom = bottom + 4.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalFadingEdges(listState)
    ) {
        if (description != null)
            item(key = "description") {
                DescriptionBox(
                    description,
                    onOpenDescription,
                    Modifier
                        .animateItem()
                        .padding(bottom = 12.dp)
                )
            }
        content()
    }
}

/**
 * The first lines of [text] in a box of the surface's container color, outlined while it has the
 * cursor; [onClick] opens it whole.
 */
@Composable
private fun DescriptionBox(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val outline by animateColorAsState(
        if (isFocused) MaterialTheme.colorScheme.onSurface else Color.Transparent
    )
    val shape = RoundedCornerShape(12.dp)

    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = DESCRIPTION_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer, shape)
            .border(3.dp, outline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(16.dp)
    )
}

/**
 * The whole [description] under the item's [name], in a panel over the page; Up and Down scroll
 * it, Back closes it.
 */
@Composable
private fun DescriptionDialog(name: String, description: String, onDismiss: () -> Unit) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        focus.requestFocus()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth(0.6f)
                .fillMaxHeight(0.8f)
        ) {
            Column(Modifier.padding(32.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .weight(1f)
                        .verticalFadingEdges(scroll)
                        .focusRequester(focus)
                        // The text holds nothing to move the cursor to: Up and Down scroll it
                        .onPreviewKeyEvent {
                            if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            val step = when (it.key) {
                                Key.DirectionDown -> DESCRIPTION_SCROLL_STEP
                                Key.DirectionUp -> -DESCRIPTION_SCROLL_STEP
                                else -> return@onPreviewKeyEvent false
                            }
                            scope.launch { scroll.animateScrollBy(step) }
                            true
                        }
                        .focusable()
                        .verticalScroll(scroll)
                )
            }
        }
    }
}

/** A heading over the rows that follow it. */
fun LazyListScope.heading(key: String, title: String) {
    item(key = key) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .animateItem()
                .padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
        )
    }
}

/** [songs] as rows. */
fun LazyListScope.songs(key: String, songs: List<MediaItem>) {
    items(songs, key = { "$key:${it.mediaId}" }) {
        SongRow(it, Modifier.animateItem())
    }
}

/** [songs] of the library, read a page at a time, as rows. */
fun LazyListScope.songs(key: String, songs: LazyPagingItems<MediaItem>) {
    items(songs.itemCount, key = songs.itemKey { "$key:${it.mediaId}" }) { index ->
        songs[index]?.let { SongRow(it, Modifier.animateItem()) }
    }
}

/**
 * A row of [items] as cards under [title] (none for `null`), nothing when there are none.
 * [onOpen] gets the card the user picked, with the tab of what it is.
 */
fun LazyListScope.shelf(
    key: String,
    title: String?,
    items: List<Pair<Tab, MediaItem>>,
    onOpen: (Tab, MediaItem) -> Unit,
) {
    if (items.isEmpty()) return
    if (title != null) heading("$key:heading", title)
    item(key = key) {
        val firstCard = remember { FocusRequester() }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            // Room for the outline of the focused card
            contentPadding = PaddingValues(4.dp),
            modifier = Modifier
                .animateItem()
                // Coming in from above or below, the cursor lands on the first card, not on the
                // one nearest to where it was; back in the row, it returns to the card it left
                .focusRestorer(firstCard)
        ) {
            itemsIndexed(
                items,
                key = { _, (tab, item) -> "${tab.name}:${item.mediaId}" }
            ) { index, (tab, item) ->
                LibraryCard(
                    item,
                    tab.icon,
                    onClick = { onOpen(tab, item) },
                    modifier = Modifier
                        .width(SHELF_CARD_WIDTH)
                        .then(if (index == 0) Modifier.focusRequester(firstCard) else Modifier)
                        .animateItem()
                )
            }
        }
    }
}

/**
 * A song of a detail page: cover, title, artist and length, outlined while it has the cursor.
 * Picking it does what [LocalSongClick] says.
 */
@Composable
private fun SongRow(item: MediaItem, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val outline by animateColorAsState(
        if (isFocused) MaterialTheme.colorScheme.onSurface else Color.Transparent
    )
    val shape = RoundedCornerShape(8.dp)
    val metadata = item.mediaMetadata
    val cover = remember(item) { item.cardCover }
    val dimmed = MaterialTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_ALPHA)
    val onClick = LocalSongClick.current

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(3.dp, outline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = { onClick(item) }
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
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            metadata.artist?.let {
                Text(
                    text = it.toString(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = dimmed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        formatDuration(metadata.durationMs)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = dimmed)
        }
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun DetailPagePreview() = Surface {
    fun item(title: String, artist: String) = MediaItem.Builder()
        .setMediaId(title)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setDurationMs(214_000)
                .build()
        )
        .build()

    val songs = listOf("Harbor Lights", "Night Drive", "Glass Rooms", "Low Tide")
        .map { item(it, "Neon Harbor") }
    val albums = listOf("Midnight Avenue", "Paper Lanterns", "Static Bloom")
        .map { Tab.ALBUMS to item(it, "2024") }

    DetailPage(
        style = HeaderStyle.ALBUM,
        name = "Midnight Avenue",
        details = "album · 4 songs · 14 minutes",
        lines = listOf("Neon Harbor · 2024"),
        cover = null,
        placeholder = AppR.drawable.album,
        description = "Recorded over one summer on the coast, Midnight Avenue follows a single " +
                "evening from the last light on the water to the first train home.",
        status = DetailStatus.Ready,
        safePadding = PaddingValues(horizontal = 48.dp, vertical = 27.dp),
        songs = { emptyList() }
    ) {
        songs("songs", songs)
        shelf("albums", "Albums", albums) { _, _ -> }
    }
}
//</editor-fold>
