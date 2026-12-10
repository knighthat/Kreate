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

package me.knighthat.kreate3.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipScope
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.PopupPositionProvider
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_reset
import me.knighthat.kreate3.composeapp.resources.semantic_ascending_order
import me.knighthat.kreate3.composeapp.resources.semantic_back
import me.knighthat.kreate3.composeapp.resources.semantic_bookmark
import me.knighthat.kreate3.composeapp.resources.semantic_clear_the_search
import me.knighthat.kreate3.composeapp.resources.semantic_config
import me.knighthat.kreate3.composeapp.resources.semantic_create_playlist
import me.knighthat.kreate3.composeapp.resources.semantic_delete_all_downloads
import me.knighthat.kreate3.composeapp.resources.semantic_descending_order
import me.knighthat.kreate3.composeapp.resources.semantic_excluded
import me.knighthat.kreate3.composeapp.resources.semantic_follow
import me.knighthat.kreate3.composeapp.resources.semantic_profile
import me.knighthat.kreate3.composeapp.resources.semantic_remove_bookmark
import me.knighthat.kreate3.composeapp.resources.semantic_restart_the_app
import me.knighthat.kreate3.composeapp.resources.semantic_restart_the_player
import me.knighthat.kreate3.composeapp.resources.semantic_search
import me.knighthat.kreate3.composeapp.resources.semantic_see_more
import me.knighthat.kreate3.composeapp.resources.semantic_settings
import me.knighthat.kreate3.composeapp.resources.semantic_share
import me.knighthat.kreate3.composeapp.resources.semantic_sort_by
import me.knighthat.kreate3.composeapp.resources.semantic_unfollow
import me.knighthat.kreate3.constant.QueueAction
import org.jetbrains.compose.resources.stringResource

/** Room between a [Tooltip]'s bubble and its button, Material's. */
private val TOOLTIP_GAP = 4.dp

/** Alpha of a [FilterIconButton] that isn't selected, the disabled one of Material. */
private const val UNSELECTED_FILTER_ALPHA = .38f

/** Which side of its button a [Tooltip] shows on. */
enum class TooltipSide { ABOVE, BELOW }

/**
 * The side [Tooltip]s show on, [TooltipSide.ABOVE] unless provided. Top bars provide
 * [TooltipSide.BELOW], above them is the status bar.
 */
val LocalTooltipSide = compositionLocalOf { TooltipSide.ABOVE }

/**
 * Shows [text] in a bubble pointing at [content] from [side] while it is long pressed (hovered
 * with a mouse). An icon button says what it does there with its `semantic_*` description, a
 * labeled one repeats its label.
 * Only for buttons without a long press of their own: the tooltip takes it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Tooltip(
    text: String,
    side: TooltipSide = LocalTooltipSide.current,
    content: @Composable () -> Unit,
) = TooltipBox(
    positionProvider = rememberTooltipPlacement(side),
    tooltip = { ThemedTooltip { Text(text) } },
    state = rememberTooltipState(),
    content = content,
)

/** The [TooltipPlacement] of a bubble on [side] of its button, [gap] away from it. */
@Composable
internal fun rememberTooltipPlacement(
    side: TooltipSide,
    gap: Dp = TOOLTIP_GAP,
): PopupPositionProvider {
    val window = LocalWindowInfo.current.containerSize
    val pixels = with(LocalDensity.current) { gap.roundToPx() }
    return remember(side, pixels, window) { TooltipPlacement(side, pixels, window) }
}

/**
 * Where the bubble of a tooltip goes in a [window]: [gap] pixels from its button on [side], on the
 * other side where there is no room, and centered on it. Where centering would cross a side of the
 * window, the bubble starts at the button's left edge, or ends at its right edge. Material draws
 * the pointer for exactly that: with material3 1.5.0's own provider, which only pushes the bubble
 * back inside, the pointer of a button near a side shows beside it.
 */
internal class TooltipPlacement(
    private val side: TooltipSide,
    private val gap: Int,
    private val window: IntSize,
) : PopupPositionProvider {

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val width = popupContentSize.width
        val centered = anchorBounds.left + (anchorBounds.width - width) / 2
        val x = when {
            centered < 0 -> anchorBounds.left
            centered + width > window.width -> anchorBounds.right - width
            else -> centered
        }.coerceIn(0, maxOf(0, window.width - width))

        val above = anchorBounds.top - popupContentSize.height - gap
        val below = anchorBounds.bottom + gap
        val y = when (side) {
            TooltipSide.ABOVE -> if (above < 0) below else above
            TooltipSide.BELOW ->
                if (below + popupContentSize.height > window.height) above else below
        }

        return IntOffset(x, y)
    }
}

/**
 * A [PlainTooltip] in the theme's surface colors, like the app's messages, instead of Material's
 * inverse ones. Goes in a [TooltipBox]'s `tooltip`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TooltipScope.ThemedTooltip(content: @Composable () -> Unit) = PlainTooltip(
    caretShape = TooltipDefaults.caretShape(),
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    content = content,
)

/**
 * The icon of a navigation bar's or rail's button, with [label] in its [Tooltip]. While
 * [LocalIconOnly] the button has no text: the icon says [label] to screen readers instead.
 *
 * @param hasTooltip `false` for a button with a long press of its own, the tooltip would take it
 */
@Composable
internal fun NavigationIcon(@DrawableRes icon: Int, label: String, hasTooltip: Boolean = true) {
    // With the button's text shown, that says it
    val description = if (LocalIconOnly.current) label else null
    val drawn = @Composable { Icon(painterResource(icon), contentDescription = description) }
    if (hasTooltip)
        Tooltip(label, content = drawn)
    else
        drawn()
}

/**
 * An icon button whose only content is [icon], described to screen readers and in its [Tooltip]
 * as [description].
 *
 * @param iconSize how big the icon is drawn, the usual 24dp while unspecified
 * @param dimmed draws the icon in the disabled color, the button still takes taps
 */
@Composable
private fun IconAction(
    @DrawableRes icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean = true,
    iconSize: Dp = Dp.Unspecified,
    dimmed: Boolean = false,
    loading: Boolean = false,
) = Tooltip(description) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                painterResource(icon),
                contentDescription = description,
                tint = if (dimmed)
                    LocalContentColor.current.copy(alpha = UNSELECTED_FILTER_ALPHA)
                else
                    LocalContentColor.current,
                modifier = if (iconSize.isSpecified) Modifier.size(iconSize) else Modifier,
            )
        }
    }
}

/**
 * A filter shown as its [icon] alone, like an origin chip while [LocalIconOnly]: in the primary
 * color while [selected], in red (the error color) while [excluded], in the disabled color
 * otherwise. It can be tapped in each of them, unless not [enabled].
 */
@Composable
fun FilterIconButton(
    @DrawableRes icon: Int,
    description: String,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    excluded: Boolean = false,
    enabled: Boolean = true,
) = Tooltip(description) {
    val excludedState = stringResource(Res.string.semantic_excluded)
    IconToggleButton(
        checked = selected || excluded,
        onCheckedChange = { onToggle() },
        enabled = enabled,
        modifier = if (excluded)
            modifier.semantics { stateDescription = excludedState }
        else
            modifier,
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_FILTER_ALPHA),
            checkedContentColor = if (excluded)
                MaterialTheme.colorScheme.error
            else
                MaterialTheme.colorScheme.primary,
        ),
    ) {
        Icon(painterResource(icon), contentDescription = description)
    }
}

/**
 * A large button with [icon] above [title] and [subtitle]. While [busy] the icon is a spinning
 * progress indicator and the button is off.
 */
@Composable
fun TileButton(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 40.dp),
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = !busy,
        shape = RoundedCornerShape(16.dp),
        contentPadding = contentPadding,
        colors = colors,
        modifier = modifier,
    ) {
        // From the top, so the icons of tiles side by side line up
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxHeight(),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(56.dp))
            } else {
            // The button already says what it does
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(56.dp)
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(R.drawable.arrow_back, stringResource(Res.string.semantic_back), onClick, modifier)

/** Opens every item of a row that shows only some, see [SectionTitle]. */
@Composable
fun SeeMoreButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(
        R.drawable.arrow_forward,
        stringResource(Res.string.semantic_see_more),
        onClick,
        modifier
    )

@Composable
fun SearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(R.drawable.search, stringResource(Res.string.semantic_search), onClick, modifier)

/**
 * Empties a search bar, see [FilterField]: its icon is drawn [iconSize], to match the bar's search
 * icon.
 */
@Composable
fun ClearSearchButton(onClick: () -> Unit, iconSize: Dp, modifier: Modifier = Modifier) =
    IconAction(
        R.drawable.backspace,
        stringResource(Res.string.semantic_clear_the_search),
        onClick,
        modifier,
        iconSize = iconSize,
    )

@Composable
fun ProfileButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(R.drawable.person, stringResource(Res.string.semantic_profile), onClick, modifier)

@Composable
fun ShareButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) = Tooltip(stringResource(Res.string.semantic_share)) {
    IconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        if (loading)
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else
            Icon(painterResource(R.drawable.share), stringResource(Res.string.semantic_share))
    }
}

/** Puts what a dialog or sheet sets back to how it was. */
@Composable
fun ResetButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(R.drawable.restart_alt, stringResource(Res.string.action_reset), onClick, modifier)

/** Restarts the app, off while [enabled] is `false`. */
@Composable
fun RestartAppButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) =
    Tooltip(stringResource(Res.string.semantic_restart_the_app)) {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.tertiary
            )
        ) {
            Icon(
                painterResource(R.drawable.power_settings_new),
                contentDescription = stringResource(Res.string.semantic_restart_the_app)
            )
        }
    }

/** Restarts the player, off while [enabled] is `false`. */
@Composable
fun RestartPlayerButton(onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) =
    Tooltip(stringResource(Res.string.semantic_restart_the_player)) {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = MaterialTheme.colorScheme.tertiary
            )
        ) {
            Icon(
                painterResource(R.drawable.restart_alt),
                contentDescription = stringResource(Res.string.semantic_restart_the_player),
            )
        }
    }

/**
 * Bookmarks an album, or takes the bookmark away while [isBookmarked]. The icon shows whether it
 * is bookmarked.
 */
@Composable
fun BookmarkButton(isBookmarked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    ToggleAction(
        isSet = isBookmarked,
        setIcon = R.drawable.bookmark_filled,
        unsetIcon = R.drawable.bookmark_outline,
        description = if (isBookmarked) stringResource(Res.string.semantic_remove_bookmark) else stringResource(
            Res.string.semantic_bookmark
        ),
        onClick = onClick,
        modifier = modifier,
    )

/**
 * Follows an artist, or unfollows them while [isFollowed]. The icon shows whether they are
 * followed.
 */
@Composable
fun FollowButton(isFollowed: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    ToggleAction(
        isSet = isFollowed,
        setIcon = R.drawable.how_to_reg,
        unsetIcon = R.drawable.person_add,
        description = if (isFollowed) stringResource(Res.string.semantic_unfollow) else stringResource(
            Res.string.semantic_follow
        ),
        onClick = onClick,
        modifier = modifier,
    )

/** An icon button that is [setIcon] in the primary color while [isSet], [unsetIcon] otherwise. */
@Composable
private fun ToggleAction(
    isSet: Boolean,
    @DrawableRes setIcon: Int,
    @DrawableRes unsetIcon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier,
) = Tooltip(description) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painterResource(if (isSet) setIcon else unsetIcon),
            contentDescription = description,
            tint = if (isSet) MaterialTheme.colorScheme.primary else LocalContentColor.current,
        )
    }
}

@Composable
fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(R.drawable.settings, stringResource(Res.string.semantic_settings), onClick, modifier)

/**
 * Pauses while [isPlaying], plays otherwise. The icon shows what a tap does.
 */
@Composable
fun PlayPauseButton(isPlaying: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Tooltip(stringResource(if (isPlaying) R.string.semantic_pause else R.string.semantic_play)) {
        IconButton(onClick = onClick, modifier = modifier) {
            Crossfade(targetState = isPlaying, label = "PlayPauseIcon") { playing ->
                if (playing) {
                    Icon(
                        painterResource(R.drawable.pause),
                        contentDescription = stringResource(R.string.semantic_pause)
                    )
                } else {
                    Icon(
                        painterResource(R.drawable.play_arrow),
                        contentDescription = stringResource(R.string.semantic_play)
                    )
                }
            }
        }
    }

@Composable
fun SkipNextButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(R.drawable.skip_next, stringResource(R.string.semantic_skip_next), onClick, modifier)

@Composable
fun ConfigButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(R.drawable.tune, stringResource(Res.string.semantic_config), onClick, modifier)

/** Newest first or oldest first, a tap turns it around. */
@Composable
fun SortOrderButton(newestFirst: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(
        if (newestFirst) R.drawable.arrow_downward else R.drawable.arrow_upward,
        stringResource(
            if (newestFirst) R.string.semantic_newest_first else R.string.semantic_oldest_first
        ),
        onClick,
        modifier,
    )

/**
 * A playlist's songs in its order or from its end, a tap turns them around. The arrows of
 * [SortOrderButton], in words of its own: a playlist's order can be anything once it's rearranged.
 *
 * @param locked looks off but takes taps, for songs that have to be loaded before they can turn
 * @param loading a spinner in the button's place while they are, which a sort that reads the play
 * history shows while it works
 * @param onLongClick what a long press does, the sheet to sort by; `null` for none. A button with
 * a long press of its own shows no [Tooltip], see `ui.md`
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlaylistOrderButton(
    reversed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    locked: Boolean = false,
    loading: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) = OrderArrows(
    reversed = reversed,
    description = stringResource(
        if (reversed)
            R.string.semantic_reversed_order
        else
            R.string.semantic_playlist_order
    ),
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    locked = locked,
    loading = loading,
    onLongClick = onLongClick,
)

/**
 * A home tab's list from the start of its order or from its end, a tap turns it around and a long
 * press opens the sheet to sort by ([onLongClick]). The arrows of [PlaylistOrderButton].
 *
 * @param loading a spinner in the button's place, which a sort that reads the play history shows
 * while it works
 */
@Composable
fun ListOrderButton(
    reversed: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) = OrderArrows(
    reversed = reversed,
    description = stringResource(
        if (reversed)
            Res.string.semantic_descending_order
        else
            Res.string.semantic_ascending_order
    ),
    onClick = onClick,
    modifier = modifier,
    loading = loading,
    onLongClick = onLongClick,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OrderArrows(
    reversed: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    locked: Boolean = false,
    loading: Boolean = false,
    onLongClick: (() -> Unit)? = null,
) {
    if (loading) {
        Box(contentAlignment = Alignment.Center, modifier = modifier.size(48.dp)) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        }
    } else if (onLongClick != null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(48.dp)
                .clip(CircleShape)
                .combinedClickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = description,
                    onLongClickLabel = stringResource(Res.string.semantic_sort_by),
                    onLongClick = onLongClick,
                    onClick = onClick,
                ),
        ) {
            Icon(
                painterResource(if (reversed) R.drawable.arrow_downward else R.drawable.arrow_upward),
                contentDescription = description,
                tint = LocalContentColor.current.copy(
                    alpha = when {
                        !enabled -> 0.38f
                        locked -> UNSELECTED_FILTER_ALPHA
                        else -> 1f
                    }
                ),
            )
        }
    } else {
        IconAction(
            if (reversed) R.drawable.arrow_downward else R.drawable.arrow_upward,
            description,
            onClick,
            modifier,
            enabled,
            dimmed = locked,
        )
    }
}

/** Deletes the download of every song shown. */
@Composable
fun DeleteAllDownloadsButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(
        R.drawable.delete,
        stringResource(Res.string.semantic_delete_all_downloads),
        onClick,
        modifier,
    )

/** Plays every song of a list, see [QueueAction.PLAY]. */
@Composable
fun PlayAllButton(onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false) =
    IconAction(
        R.drawable.play_arrow,
        stringResource(R.string.semantic_play_all),
        onClick,
        modifier,
        loading = loading
    )

/** Plays every song of a list in a random order, see [QueueAction.SHUFFLE]. */
@Composable
fun ShuffleButton(onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false) =
    IconAction(
        R.drawable.shuffle,
        stringResource(R.string.semantic_shuffle),
        onClick,
        modifier,
        loading = loading
    )

/** Plays every song of a list after the song playing, see [QueueAction.PLAY_NEXT]. */
@Composable
fun PlayNextButton(onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false) =
    IconAction(
        R.drawable.queue_play_next,
        stringResource(R.string.semantic_play_next),
        onClick,
        modifier,
        loading = loading
    )

/** Adds every song of a list to the end of the queue, see [QueueAction.ENQUEUE]. */
@Composable
fun AddToQueueButton(onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false) =
    IconAction(
        R.drawable.playlist_add,
        stringResource(R.string.semantic_add_to_queue),
        onClick,
        modifier,
        loading = loading
    )

/**
 * Does [action] with every song of a list: the matching one of [PlayAllButton], [ShuffleButton],
 * [PlayNextButton] and [AddToQueueButton], off while [enabled] is `false`.
 */
@Composable
fun QueueActionButton(
    action: QueueAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) = when (action) {
    QueueAction.PLAY ->
        IconAction(
            R.drawable.play_arrow,
            stringResource(R.string.semantic_play_all),
            onClick,
            modifier,
            enabled,
            loading = loading
        )

    QueueAction.SHUFFLE ->
        IconAction(
            R.drawable.shuffle,
            stringResource(R.string.semantic_shuffle),
            onClick,
            modifier,
            enabled,
            loading = loading
        )

    QueueAction.PLAY_NEXT ->
        IconAction(
            R.drawable.queue_play_next,
            stringResource(R.string.semantic_play_next),
            onClick,
            modifier,
            enabled,
            loading = loading
        )

    QueueAction.ENQUEUE ->
        IconAction(
            R.drawable.playlist_add,
            stringResource(R.string.semantic_add_to_queue),
            onClick,
            modifier,
            enabled,
            loading = loading
        )
}

/** Makes a new playlist. */
@Composable
fun CreatePlaylistButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(
        R.drawable.add,
        stringResource(Res.string.semantic_create_playlist),
        onClick,
        modifier
    )

/**
 * Opens a sheet of the actions of a screen, like an artist's: [ConfigSheet] by a ⋮ button, for
 * screens whose top bar shows no other action.
 */
@Composable
fun MoreSheetButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    IconAction(R.drawable.more_vert, stringResource(R.string.semantic_more), onClick, modifier)

/**
 * Opens a menu of the actions used less often. Each item of [items] should call `close` once
 * tapped.
 */
@Composable
fun MoreButton(
    modifier: Modifier = Modifier,
    items: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier) {
        IconAction(
            R.drawable.more_vert,
            stringResource(R.string.semantic_more),
            { expanded = true },
            Modifier
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items { expanded = false }
        }
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun TileButtonPreview() = PreviewTheme {
    Surface {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .width(400.dp)
                .padding(16.dp),
        ) {
            TileButton(
                icon = R.drawable.settings,
                title = "Restore",
                subtitle = "From a backup file",
                onClick = {},
                modifier = Modifier.weight(1f),
            )
            TileButton(
                icon = R.drawable.settings,
                title = "Restoring",
                subtitle = "While it is busy",
                onClick = {},
                modifier = Modifier.weight(1f),
                busy = true,
            )
        }
    }
}

@ComponentPreviews
@Composable
private fun IconButtonsPreview() = PreviewTheme {
    Surface {
        Column {
            Row {
                BackButton({})
                SeeMoreButton({})
                SearchButton({})
                ProfileButton({})
                SettingsButton({})
                ConfigButton({})
                ShareButton({})
                ShareButton({}, enabled = false)
                ShareButton({}, enabled = false, loading = true)
                PlayAllButton({}, loading = true)
                ShuffleButton({}, loading = true)
                PlayNextButton({}, loading = true)
                AddToQueueButton({}, loading = true)
                FilterIconButton(R.drawable.date_range, "Filter", selected = true, onToggle = {})
                FilterIconButton(R.drawable.date_range, "Filter", selected = false, onToggle = {})
            }
            Row {
                PlaylistOrderButton(reversed = false, onClick = {})
                PlaylistOrderButton(reversed = true, onClick = {})
                PlaylistOrderButton(reversed = false, onClick = {}, enabled = false)
                PlaylistOrderButton(reversed = false, onClick = {}, locked = true)
                PlaylistOrderButton(reversed = false, onClick = {}, loading = true)
            }
            Row {
                PlayAllButton({})
                ShuffleButton({})
                PlayNextButton({})
                AddToQueueButton({})
                CreatePlaylistButton({})
                SkipNextButton({})
                MoreButton { close ->
                    DropdownMenuItem(text = { Text("Item") }, onClick = close)
                }
            }
            Row {
                QueueAction.entries.forEach { QueueActionButton(it, {}) }
                QueueActionButton(QueueAction.PLAY, {}, enabled = false)
            }
        }
    }
}

@ComponentPreviews
@Composable
private fun ToggleButtonsPreview() = PreviewTheme {
    Surface {
        Row {
            BookmarkButton(isBookmarked = false, onClick = {})
            BookmarkButton(isBookmarked = true, onClick = {})
            FollowButton(isFollowed = false, onClick = {})
            FollowButton(isFollowed = true, onClick = {})
            PlayPauseButton(isPlaying = false, onClick = {})
            PlayPauseButton(isPlaying = true, onClick = {})
        }
    }
}
//</editor-fold>
