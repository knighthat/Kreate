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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.ui.component.ConfigButton
import me.knighthat.kreate3.ui.component.LocalTooltipSide
import me.knighthat.kreate3.ui.component.ProfileButton
import me.knighthat.kreate3.ui.component.PullGate
import me.knighthat.kreate3.ui.component.RefreshIndicator
import me.knighthat.kreate3.ui.component.SearchButton
import me.knighthat.kreate3.ui.component.SettingsButton
import me.knighthat.kreate3.ui.component.TooltipSide
import kotlin.math.roundToInt

/**
 * The title large under the logo and the actions, shrinking into one row as [content] scrolls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeTopBar(
    title: String,
    scrollBehavior: TopAppBarScrollBehavior,
    onSearch: () -> Unit,
    onProfile: () -> Unit,
    onSettings: () -> Unit,
) {
    // Below its buttons, above them is the status bar
    CompositionLocalProvider(LocalTooltipSide provides TooltipSide.BELOW) {
        LargeTopAppBar(
            title = { Text(title) },
            navigationIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_monochrome),
                    contentDescription = null,
                    tint = IconButtonDefaults.iconButtonColors().contentColor,
                    modifier = Modifier
                        .padding(start = 12.dp)
                        .size(36.dp)
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            role = Role.Button,
                            onClick = {

                            }
                        ),
                )
            },
            actions = {
                SearchButton(onSearch)
                ProfileButton(onProfile)
                SettingsButton(onSettings)
            },
            colors = TopAppBarDefaults.topAppBarColors(
                scrolledContainerColor = MaterialTheme.colorScheme.background,
            ),
            scrollBehavior = scrollBehavior,
        )
    }
}

/**
 * Hides the toolbar as the list scrolls down, and shows it again as soon as it scrolls up. The
 * scroll it takes for that doesn't move the list.
 */
@Stable
private class ToolbarScroll : NestedScrollConnection {

    /** Height of the toolbar, known once it is measured. */
    var height = 0f

    /** How far the toolbar is pushed up, from `0` (shown) to -[height] (hidden). */
    var offset by mutableFloatStateOf(0f)

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val before = offset
        offset = (offset + available.y).coerceIn(-height, 0f)
        return Offset(0f, offset - before)
    }
}

/**
 * One row under the title: [search] taking the room left, then [actions] and a button opening the
 * tab's options, at the end.
 *
 * @param search the tab's search bar, `null` for none
 * @param onConfigure opens the options, `null` for a tab without them
 */
@Composable
private fun HomeToolbar(
    scroll: ToolbarScroll,
    search: (@Composable () -> Unit)?,
    actions: @Composable RowScope.() -> Unit,
    onConfigure: (() -> Unit)?,
) {
    Row(
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                scroll.height = placeable.height.toFloat()
                val offset = scroll.offset.roundToInt()
                layout(placeable.width, (placeable.height + offset).coerceAtLeast(0)) {
                    placeable.place(0, offset)
                }
            }
            // The list scrolls under the bar
            .background(MaterialTheme.colorScheme.background)
            .padding(end = 4.dp),
    ) {
        search?.let {
            Box(
                Modifier
                    .weight(1f)
                    .padding(start = 16.dp, end = 8.dp)
            ) { it() }
        }
        actions()
        onConfigure?.let { ConfigButton(it) }
    }
}

/**
 * The frame of a home tab: a large top bar named [title] that collapses when the scrollable
 * [content] is scrolled, over a row with a [search] bar and a button opening [sheet] that hides
 * while the list scrolls down. The tab's source chips are in its [sheet].
 *
 * @param sheet the tab's options, a [me.knighthat.kreate3.ui.component.ConfigSheet] that calls
 * `onDismiss` once closed; `null` for no button
 * @param search a search bar narrowing [content] ([me.knighthat.kreate3.ui.component.FilterField]),
 * filling the toolbar before [actions]; `null` for none
 * @param actions buttons the toolbar shows before the sheet's button, for actions used too often
 * to sit in the sheet
 * @param refreshing whether a pull to refresh is waiting for fresh data, see [onRefresh]
 * @param onRefresh called when the user pulls [content] down from its top
 * @param contentPadding room [content] adds around its items on top of the bars', e.g. so the
 * last one can scroll clear of what floats over the screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScaffold(
    title: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    onSearch: () -> Unit = {},
    onProfile: () -> Unit = {},
    onSettings: () -> Unit = {},
    refreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    sheet: (@Composable (onDismiss: () -> Unit) -> Unit)? = null,
    search: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val toolbarScroll = remember { ToolbarScroll() }
    val pullState = rememberPullToRefreshState()
    val pullGate = remember { PullGate() }
    var configuring by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            Column {
                HomeTopBar(title, scrollBehavior, onSearch, onProfile, onSettings)
                HomeToolbar(
                    toolbarScroll,
                    search,
                    actions,
                    sheet?.let { { configuring = true } },
                )
            }
        },
        // The title collapses first, then the toolbar hides
        // The pull is outside the bars' scroll, so a swipe up takes it back before they react
        modifier = modifier
            .pullToRefresh(
                state = pullState,
                isRefreshing = refreshing,
                enabled = pullGate.open,
                onRefresh = onRefresh,
            )
            .nestedScroll(pullGate)
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .nestedScroll(toolbarScroll),
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            content(padding + contentPadding)
            // Comes down under the bars, the list scrolls behind them
            RefreshIndicator(pullState, refreshing, padding.calculateTopPadding())
        }
    }

    if (configuring) sheet?.invoke { configuring = false }
}

/**
 * Jumps [state] to the top, without animating, when the list arrives for another [order] (a new
 * sort or direction); not when the screen shows again with the one it had (coming back from a
 * page, rotation). A list keeps showing the item it showed when its items move, so without it the
 * new order opens somewhere in the middle.
 */
@Composable
internal fun ScrollToTopOnOrder(state: LazyGridState, order: String) {
    var seen by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(order) {
        if (seen != null && seen != order)
            state.scrollToItem(0)
        seen = order
    }
}

/**
 * Keeps [state] at the top when [items] comes in with new ones above the first, if it was at the
 * top. A grid keeps showing the item it showed when others arrive above it, so a page that opens
 * on its stored items and gets the live ones after would end up scrolled down by them.
 */
@Composable
internal fun KeepAtTopOnInsert(state: LazyGridState, items: List<*>) {
    var shown by remember { mutableStateOf(items) }
    // Read as the list changes, before the grid lays it out: it still says where the old one was
    val atTop = Snapshot.withoutReadObservation {
        state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0
    }
    // After the composition, before the layout that would keep the first item in view
    SideEffect {
        if (shown !== items) {
            if (atTop) state.requestScrollToItem(0)
            shown = items
        }
    }
}
