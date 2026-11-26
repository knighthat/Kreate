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
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.R as AppR

/** What the account page lists, in the order it does, the same as the phone's. */
private enum class AccountEntry(
    @param:DrawableRes val icon: Int,
    @param:StringRes val title: Int,
) {
    HISTORY(AppR.drawable.history, AppR.string.screen_title_history),
    STATISTICS(AppR.drawable.insert_chart, AppR.string.screen_title_statistics),
    LIKED(AppR.drawable.thumb_up, AppR.string.screen_title_liked),
    DISLIKED(AppR.drawable.thumb_down, AppR.string.screen_title_disliked),
    DOWNLOADED(AppR.drawable.downloaded, AppR.string.screen_title_downloaded),
    SWITCH_PROFILE(AppR.drawable.switch_account, AppR.string.screen_title_switch_profile)
}

/**
 * What the active profile has done and kept, and the way to another profile, as 16:9 cards. They
 * do nothing yet.
 */
@Composable
fun AccountScreen(modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(240.dp),
        modifier = modifier.fillMaxSize(),
        // Room for the focused card to grow and be outlined
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        items(AccountEntry.entries) { AccountCard(it, onClick = {}) }
    }
}

@Composable
private fun AccountCard(entry: AccountEntry, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val scale by animateFloatAsState(if (isFocused) 1.05f else 1f)
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .scale(scale)
            .aspectRatio(16f / 9f)
            .clip(shape)
            .background(colors.surfaceVariant)
            .border(3.dp, outline, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // The title already says what it opens
        Icon(
            painterResource(entry.icon),
            contentDescription = null,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(stringResource(entry.title), color = colors.onSurfaceVariant)
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun AccountScreenPreview() = AccountScreen()
