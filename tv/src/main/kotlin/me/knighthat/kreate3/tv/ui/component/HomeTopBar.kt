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

package me.knighthat.kreate3.tv.ui.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.navigation.Account
import me.knighthat.kreate3.tv.ui.navigation.Home
import me.knighthat.kreate3.tv.ui.navigation.Route
import me.knighthat.kreate3.tv.ui.navigation.Search
import me.knighthat.kreate3.tv.ui.navigation.SearchResults
import me.knighthat.kreate3.composeapp.R as AppR

/** How visible an unselected icon is. */
const val UNSELECTED_ALPHA = 0.5f

/**
 * The top bar's buttons that open a screen, in the order they appear at its start.
 */
enum class TopTab(
    val route: Route,
    @param:StringRes val title: Int,
    @param:DrawableRes val icon: Int,
) {
    HOME(Home, R.string.tab_home, R.drawable.home),
    SEARCH(Search, R.string.tab_search, AppR.drawable.search),
    ACCOUNT(Account, AppR.string.screen_title_account, R.drawable.account_circle);

    companion object {

        /**
         * The tab [route] belongs to: the one that opens it, or Search for its results; `null`
         * for a screen of none.
         */
        fun of(route: Route): TopTab? =
            if (route is SearchResults)
                SEARCH
            else
                entries.firstOrNull { it.route == route }
    }
}

/**
 * The top bar: the [TopTab]s at the start, then the [miniPlayer] set apart from them, and the
 * settings button at the end. A tab with the cursor expands into an outlined button with its text,
 * and the [selected] one's icon is undimmed while the others are dimmed. Settings opens no screen,
 * so it is never selected.
 *
 * @param selected the tab being shown, `null` while none is
 * @param miniPlayer what plays, `null` for none
 */
@Composable
fun HomeTopBar(
    selected: TopTab?,
    onTabClick: (TopTab) -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    miniPlayer: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TopTab.entries.forEach { TabButton(it, it == selected, { onTabClick(it) }) }
            if (miniPlayer != null)
            // Apart from the tabs, it opens no tab
                Box(Modifier.padding(start = 24.dp)) { miniPlayer() }
        }

        IconButton(onClick = onSettingsClick) {
            Icon(
                painter = painterResource(AppR.drawable.settings),
                contentDescription = stringResource(AppR.string.semantic_settings)
            )
        }
    }
}

/**
 * An icon that grows its text out and gets an outline while it has the cursor. Its color animates
 * from dimmed to undimmed when [isSelected]. There is no background.
 */
@Composable
private fun TabButton(tab: TopTab, isSelected: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val content by animateColorAsState(
        if (isSelected) colors.onSurface else colors.onSurface.copy(alpha = UNSELECTED_ALPHA)
    )
    val outline by animateColorAsState(
        if (isFocused) colors.outline else Color.Transparent
    )
    val title = stringResource(tab.title)

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .border(2.dp, outline, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(tab.icon),
            contentDescription = if (isFocused) null else title,
            modifier = Modifier.size(24.dp),
            tint = content
        )
        AnimatedVisibility(
            visible = isFocused,
            enter = expandHorizontally(),
            exit = shrinkHorizontally()
        ) {
            // Measured at its full width while the box is still narrow, else the text wraps and
            // the height animates too
            Row(Modifier.wrapContentWidth(Alignment.Start, unbounded = true)) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    color = content,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
}

@Preview(widthDp = 960, heightDp = 120)
@Composable
private fun HomeTopBarPreview() = HomeTopBar(TopTab.HOME, {}, {})
