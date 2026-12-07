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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_try_again
import me.knighthat.kreate3.provider.youtube.YouTubeBrowse
import me.knighthat.kreate3.ui.component.AlbumItem
import me.knighthat.kreate3.ui.component.ArtistItem
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.RefreshBox
import me.knighthat.kreate3.ui.component.SectionTitle
import me.knighthat.kreate3.ui.navigation.Tab
import org.jetbrains.compose.resources.stringResource

/**
 * A detail screen of an item fetched live: [content] shows once it arrived. Meanwhile there is a
 * spinner, and when it fails the reason with a way to try again, [onRetry].
 *
 * @param state see [LiveDetailViewModel.state]
 * @param contentPadding see [DetailScaffold]
 * @param barPicture see [DetailScaffold]
 */
@Composable
fun <T : Any> LiveDetailScreen(
    title: String,
    onBack: () -> Unit,
    state: LiveState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    actions: @Composable RowScope.() -> Unit = {},
    barPicture: List<Any> = emptyList(),
    content: @Composable (T, PaddingValues) -> Unit,
) {
    DetailScaffold(
        title = title,
        onBack = onBack,
        modifier = modifier,
        contentPadding = contentPadding,
        actions = actions,
        barPicture = barPicture,
    ) { innerPadding ->
        when (val current = state) {
            is LiveState.Ready -> content(current.value, innerPadding)

            else -> LiveStatus(
                current,
                onRetry,
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
    }
}

/**
 * Lets the user pull [content], the screen of this view model's item, down to fetch it again, see
 * [LiveDetailViewModel.pull]. What can't be fetched is told in a message.
 *
 * @param enabled `false` while the screen can't take it, like while the playlist is edited
 */
@Composable
fun <T : Any> LiveDetailViewModel<T>.RefreshOnPull(
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val pulling by pulling.collectAsStateWithLifecycle()
    val notifier = LocalNotifier.current
    RefreshBox(
        refreshing = pulling,
        onRefresh = { pull(notifier::post) },
        enabled = enabled,
        content = content,
    )
}

/**
 * What a detail screen shows until its item arrived: a spinner, or why it failed with a way to
 * try again, [onRetry]. Nothing once the item is [LiveState.Ready].
 */
@Composable
fun LiveStatus(state: LiveState<*>, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    if (state is LiveState.Ready) return
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.padding(24.dp),
    ) {
        if (state is LiveState.Failed) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = state.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                FilledTonalButton(onClick = onRetry) { Text(stringResource(Res.string.action_try_again)) }
            }
        } else {
            CircularProgressIndicator()
        }
    }
}

/**
 * A titled row of cards scrolling sideways. Artists show round, anything else like an album. The
 * title has an arrow to every item when the row shows only some.
 */
@Composable
fun LiveSectionRow(
    section: LiveSection,
    onOpen: (Tab, MediaItem) -> Unit,
    onSeeMore: (title: String, more: YouTubeBrowse) -> Unit,
) {
    val more = section.more
    section.title?.let { title ->
        SectionTitle(title, onSeeMore = more?.let { { onSeeMore(title, it) } })
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(
            section.items,
            key = { (tab, item) -> "${tab.name}:${item.mediaId}" }) { (tab, item) ->
            val modifier = Modifier.width(LIVE_CARD_WIDTH.dp)
            if (tab == Tab.ARTISTS) {
                ArtistItem(
                    item,
                    onClick = { onOpen(tab, item) },
                    modifier = modifier
                )
            } else {
                AlbumItem(item, onClick = { onOpen(tab, item) }, modifier = modifier)
            }
        }
    }
}

/** Width of a card in a [LiveSectionRow]. */
internal const val LIVE_CARD_WIDTH = 120
