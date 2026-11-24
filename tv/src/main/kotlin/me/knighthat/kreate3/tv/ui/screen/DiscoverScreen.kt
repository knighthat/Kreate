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

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import me.knighthat.kreate3.provider.youtube.YouTubeBrowse
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.composeapp.R as AppR

private val SHELF_TILE_SIZE = 160.dp

/** The gap `KreateApp` leaves between the top bar and the content, see `LocalContentPadding`. */
private val TOP_GAP = 16.dp

/** The gap before the rows and their titles, and the navigation's end padding, see `HomeScreen`. */
private val ROW_GAP = 16.dp

/** How far below the content's start the fade at the top reaches. */
private val FADE_LENGTH = 72.dp

/** Share of the page's height left empty above the first row, for the picture to show. */
private const val HEADER_HEIGHT = 0.45f

/**
 * The discover page: a big picture behind everything, then [content]'s shelves of covers. The
 * picture is the focused item's cover,
 * or [DiscoverContent.background] while no item has the cursor. Moving the cursor cross-fades it,
 * [onItemClick] opens the item and [onMoreClick] the page of a row's last tile, "See more".
 *
 * The picture fills the whole page, edge to edge; [contentPadding] only keeps the header and the
 * rows clear of what floats over it (the top bar, the navigation) and of the overscan. The rows
 * scroll sideways under the end padding. [focusRequester] gives the cursor to the first row.
 */
@Composable
fun DiscoverScreen(
    content: DiscoverContent,
    onItemClick: (DiscoverItem) -> Unit,
    onMoreClick: (DiscoverShelf) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
) {
    // Only the id is kept over a rotation, the item is looked up again
    var focusedId by rememberSaveable { mutableStateOf<String?>(null) }
    val focused = remember(content, focusedId) {
        focusedId?.let { id -> content.shelves.firstNotNullOfOrNull { s -> s.items.find { it.id == id } } }
    }
    val onFocusChange = { id: String, isFocused: Boolean ->
        if (isFocused) focusedId = id else if (focusedId == id) focusedId = null
    }

    val start = contentPadding.calculateStartPadding(LayoutDirection.Ltr)
    val end = contentPadding.calculateEndPadding(LayoutDirection.Ltr)

    Box(modifier.fillMaxSize()) {
        Backdrop(focused?.let { it.backdrop ?: it.cover } ?: content.background)

        LazyColumn(
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .fadeUnderBars(contentPadding.calculateTopPadding(), start)
                // A target for the requester: it gives the cursor to the first item inside
                .focusGroup()
        ) {
            // Room for the picture to show above the first row; scrolls away with the rows
            item { Spacer(Modifier.fillParentMaxHeight(HEADER_HEIGHT)) }

            items(content.shelves) { shelf ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = shelf.title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(start = start + 16.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(
                            start = start + 16.dp,
                            end = end,
                            top = 8.dp,
                            bottom = 8.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(shelf.items, key = { it.id }) {
                            ShelfTile(it, onFocusChange, onClick = { onItemClick(it) })
                        }
                        // The row has more than it lists
                        if (shelf.more != null)
                            item(key = "more") { MoreTile(onClick = { onMoreClick(shelf) }) }
                    }
                }
            }
        }
    }
}

/**
 * Fades what is drawn into nothing toward the top and start edges, so rows thin out before they
 * reach what floats over the page:
 *
 * - top: gone at the bottom of the top bar, which covers the first [top] of the page, and fully
 *   there [FADE_LENGTH] below [top];
 * - start: gone at the navigation's end edge (the page's content starts [start] in, the
 *   navigation's end padding before it) and fully there a gap past it, where the rows begin.
 *
 * The picture behind isn't touched.
 */
private fun Modifier.fadeUnderBars(top: Dp, start: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()

        val barBottom = (top - TOP_GAP).toPx()
        val topHeight = (top + FADE_LENGTH).toPx()
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                barBottom / topHeight to Color.Transparent,
                1f to Color.Black,
                startY = 0f,
                endY = topHeight,
            ),
            size = Size(size.width, topHeight),
            blendMode = BlendMode.DstIn,
        )

        val railEnd = (start - ROW_GAP).toPx()
        val startWidth = (start + ROW_GAP).toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                0f to Color.Transparent,
                railEnd / startWidth to Color.Transparent,
                1f to Color.Black,
                startX = 0f,
                endX = startWidth,
            ),
            size = Size(startWidth, size.height),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * [cover] over the whole page, fading into the window's color toward the start, the bottom and,
 * lightly, the top where the top bar floats. Changing [cover] cross-fades.
 */
@Composable
private fun Backdrop(cover: String?) {
    val surface = MaterialTheme.colorScheme.surface
    Crossfade(cover, label = "discover backdrop", modifier = Modifier.fillMaxSize()) { model ->
        if (model != null)
            AsyncImage(
                model = model,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopEnd,
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.horizontalGradient(
                                0.15f to surface,
                                0.75f to Color.Transparent,
                            )
                        )
                        drawRect(
                            Brush.verticalGradient(
                                0.35f to Color.Transparent,
                                0.65f to surface,
                            )
                        )
                        drawRect(
                            Brush.verticalGradient(
                                0f to surface.copy(alpha = 0.6f),
                                0.2f to Color.Transparent,
                            )
                        )
                    }
            )
    }
}

/** A square cover with its title under it; the cover is outlined while it has the cursor. */
@Composable
private fun ShelfTile(
    item: DiscoverItem,
    onFocusChange: (String, Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val outline by animateColorAsState(
        if (isFocused) MaterialTheme.colorScheme.onSurface else Color.Transparent
    )

    Column(Modifier.width(SHELF_TILE_SIZE)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(SHELF_TILE_SIZE)
                .clip(RoundedCornerShape(8.dp))
                .border(3.dp, outline, RoundedCornerShape(8.dp))
                .onFocusChanged { onFocusChange(item.id, it.isFocused) }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
        ) {
            // Under the picture, so it stays while a cover loads or there is none
            Icon(
                painter = painterResource(AppR.drawable.music_note),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                modifier = Modifier.size(32.dp)
            )
            if (item.cover != null)
                AsyncImage(
                    model = item.cover,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
        }
        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        )
    }
}

/**
 * The last tile of a row that has more, made like [ShelfTile]: a square with an arrow where the
 * cover would be and "See more" under it, the square outlined while it has the cursor.
 */
@Composable
private fun MoreTile(onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val outline by animateColorAsState(
        if (isFocused) MaterialTheme.colorScheme.onSurface else Color.Transparent
    )

    Column(Modifier.width(SHELF_TILE_SIZE)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(SHELF_TILE_SIZE)
                .clip(RoundedCornerShape(8.dp))
                .border(3.dp, outline, RoundedCornerShape(8.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
        ) {
            Icon(
                painter = painterResource(R.drawable.arrow_forward),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text = stringResource(R.string.action_see_more),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
        )
    }
}

private val previewContent = DiscoverContent(
    shelves = listOf(
        DiscoverShelf(
            "Made for you",
            List(8) { DiscoverItem("m$it", "Mix ${it + 1}") },
            YouTubeBrowse("id")
        ),
        DiscoverShelf("Quick picks", List(8) { DiscoverItem("p$it", "Playlist ${it + 1}") }),
    )
)

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun DiscoverScreenPreview() =
    DiscoverScreen(previewContent, {}, {}, PaddingValues(start = 112.dp, top = 80.dp, end = 48.dp))
