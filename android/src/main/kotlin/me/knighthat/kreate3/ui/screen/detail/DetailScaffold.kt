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

package me.knighthat.kreate3.ui.screen.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.ui.component.BackButton
import me.knighthat.kreate3.ui.component.BlurredCover
import me.knighthat.kreate3.ui.component.LocalTooltipSide
import me.knighthat.kreate3.ui.component.TooltipSide
import me.knighthat.kreate3.ui.component.scrollUnderBars
import me.knighthat.kreate3.ui.screen.player.LocalPlayerSheet
import me.knighthat.kreate3.ui.theme.LightStatusBarIcons

/**
 * The frame of a detail screen: a small top bar with a back button, the [title] of the item (with
 * a [subtitle] under it when given) and its [actions] at the end, and the [bottomBar],
 * [snackbarHost] and [floatingActionButton] if there are any.
 *
 * @param contentPadding room [content] adds around its items on top of the bar's, e.g. so the last
 * one can scroll clear of what floats over the screen
 * @param barPicture a picture shown blurred behind the bar, the first of these that loads, with
 * the bar's texts and buttons and the status bar's icons light over it; empty for the plain bar
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    subtitle: String? = null,
    floatingActionButton: @Composable () -> Unit = {},
    barPicture: List<Any> = emptyList(),
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            // Below its buttons, above them is the status bar
            CompositionLocalProvider(LocalTooltipSide provides TooltipSide.BELOW) {
                val pictured = barPicture.isNotEmpty()
                // The picture is dark under the status bar too. The open player covers it
                if (pictured && LocalPlayerSheet.current?.isExpanded != true)
                    LightStatusBarIcons()

                Box {
                    if (pictured) {
                        // Black under the picture, so the light texts read until it is there
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(Color.Black)
                        ) {
                            BlurredCover(barPicture, FIELD_BLUR, Modifier.matchParentSize())
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .background(Color.Black.copy(alpha = BAR_SCRIM_ALPHA))
                            )
                        }
                    }
                    TopAppBar(
                        title = {
                            Column {
                                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (subtitle != null)
                                    Text(
                                        subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (pictured)
                                            Color.White
                                        else
                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                            }
                        },
                        navigationIcon = {
                            BackButton(onBack)
                        },
                        actions = actions,
                        colors = if (pictured) {
                            TopAppBarDefaults.topAppBarColors(
                                containerColor = Color.Transparent,
                                scrolledContainerColor = Color.Transparent,
                                navigationIconContentColor = Color.White,
                                titleContentColor = Color.White,
                                actionIconContentColor = Color.White,
                            )
                        } else {
                            TopAppBarDefaults.topAppBarColors()
                        },
                    )
                }
            }
        },
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        floatingActionButton = floatingActionButton,
        modifier = modifier,
    ) { content(it + contentPadding) }
}

/**
 * A [DetailScaffold] whose page is a column that scrolls under the mini player and the bars, see
 * [scrollUnderBars].
 *
 * @param verticalPadding room above the first and below the last item of the column
 * @param verticalArrangement how the column places its items
 */
@Composable
fun ScrollingDetailScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    actions: @Composable RowScope.() -> Unit = {},
    verticalPadding: Dp = 0.dp,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) = DetailScaffold(
    title = title,
    onBack = onBack,
    modifier = modifier,
    contentPadding = contentPadding,
    actions = actions,
) { padding ->
    Column(
        verticalArrangement = verticalArrangement,
        modifier = Modifier
            .fillMaxSize()
            .scrollUnderBars(padding)
            .padding(vertical = verticalPadding),
        content = content,
    )
}
