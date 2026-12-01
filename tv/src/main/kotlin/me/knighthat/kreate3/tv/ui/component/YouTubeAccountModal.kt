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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_sign_out
import me.knighthat.kreate3.composeapp.resources.dialog_body_sign_out_of_youtube
import me.knighthat.kreate3.composeapp.resources.dialog_title_choose_a_channel
import me.knighthat.kreate3.composeapp.resources.dialog_title_sign_out
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.provider.youtube.YouTubeChannel
import me.knighthat.kreate3.tv.R
import org.jetbrains.compose.resources.stringResource

/**
 * The signed in YouTube Music account, in a [SideModal]: the channels of the account on top with
 * the one acted as filled, and Sign out at the bottom, which asks first. An account with a single
 * channel has nothing to choose, it only asks about signing out. The cursor starts on the channel
 * acted as, or on Cancel while asked.
 *
 * @param channels the channels of the account, empty while they aren't known
 * @param pageId page id of the channel acted as now, empty for the account's own
 * @param onPick acts as the channel; the panel closes
 * @param onSignOut signs out; the panel closes
 * @param onDismiss called once the panel has slid out
 */
@Composable
fun YouTubeAccountModal(
    channels: List<YouTubeChannel>,
    pageId: String,
    onPick: (YouTubeChannel) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
) {
    var isAsking by rememberSaveable { mutableStateOf(false) }

    SideModal(onDismiss) { close ->
        // The channels may arrive while the panel is open
        val mode = if (isAsking || channels.size <= 1) Mode.ASKING else Mode.CHANNELS
        val focus = remember(mode) { FocusRequester() }
        LaunchedEffect(mode) {
            withFrameNanos { }
            runCatching { focus.requestFocus() }
        }

        when (mode) {
            Mode.CHANNELS -> {
                Text(
                    text = stringResource(Res.string.dialog_title_choose_a_channel),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(start = 16.dp, bottom = 24.dp)
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    // The one acted as holds the cursor first, or the first when none is
                    val current = channels.firstOrNull { it.pageId.orEmpty() == pageId }
                        ?: channels.first()
                    channels.forEach {
                        ChannelRow(
                            channel = it,
                            isSelected = it == current,
                            onClick = {
                                onPick(it)
                                close()
                            },
                            modifier = if (it == current)
                                Modifier.focusRequester(focus)
                            else
                                Modifier
                        )
                    }
                    // After the last channel, like one more of them
                    Entry(stringResource(Res.string.action_sign_out)) { isAsking = true }
                }
            }

            Mode.ASKING -> {
                val source = stringResource(Res.string.source_ytm)
                Text(
                    text = stringResource(Res.string.dialog_title_sign_out, source),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(start = 16.dp, bottom = 24.dp)
                )
                Text(
                    text = stringResource(Res.string.dialog_body_sign_out_of_youtube, source),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.weight(1f))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Entry(
                        label = stringResource(Res.string.action_cancel),
                        modifier = Modifier.focusRequester(focus),
                        onClick = close
                    )
                    Entry(stringResource(Res.string.action_sign_out)) {
                        onSignOut()
                        close()
                    }
                }
            }
        }
    }
}

private enum class Mode { CHANNELS, ASKING }

/** An entry like the channels' rows, only its [label] in the middle and never filled. */
@Composable
private fun Entry(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) =
    SelectableRow(isSelected = false, onClick = onClick, modifier = modifier, role = Role.Button) {
        Text(
            text = label,
            color = it,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
    }

/** A channel: its picture, name and handle. */
@Composable
private fun ChannelRow(
    channel: YouTubeChannel,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = SelectableRow(isSelected, onClick, modifier) { color ->
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
    ) {
        // Under the picture, so it stays while the picture loads or there is none
        Icon(
            painter = painterResource(R.drawable.account_circle),
            contentDescription = null,
            tint = color.copy(alpha = 0.5f),
            modifier = Modifier.size(32.dp)
        )
        if (channel.photo != null)
            AsyncImage(
                model = channel.photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp)
            )
    }
    Column(Modifier.weight(1f)) {
        Text(
            text = channel.name,
            color = color,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        channel.handle?.let {
            Text(
                text = it,
                color = color,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
