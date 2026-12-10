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
package me.knighthat.kreate3.ui.screen.settings.network.youtube

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.dialog_title_choose_a_channel
import me.knighthat.kreate3.provider.youtube.YouTubeChannel
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.Thumbnail
import org.jetbrains.compose.resources.stringResource

/**
 * Lets the user pick which channel of their Google account the app acts as on YouTube.
 *
 * @param pageId page id of the channel acted as now, empty for the account's own
 * @param onDismiss closes the picker without a choice
 * @param dismissLabel the text of the button at the bottom, which runs [onDismissClick]
 * @param onDismissClick what the button at the bottom does, [onDismiss] by default
 */
@Composable
fun YouTubeChannelPicker(
    channels: List<YouTubeChannel>,
    pageId: String,
    onPick: (YouTubeChannel) -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = stringResource(Res.string.action_cancel),
    onDismissClick: () -> Unit = onDismiss,
) {
    KreateDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_title_choose_a_channel)) },
        scrollable = false,
        text = {
            LazyColumn {
                items(channels, key = { it.pageId.orEmpty() }) { channel ->
                    ChannelRow(channel, selected = channel.pageId.orEmpty() == pageId) {
                        onPick(
                            channel
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismissClick) { Text(dismissLabel) } },
    )
}

@Composable
private fun ChannelRow(channel: YouTubeChannel, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
    ) {
        Thumbnail(
            uri = channel.photo,
            shape = CircleShape,
            modifier = Modifier.size(40.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = channel.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            channel.handle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        RadioButton(selected = selected, onClick = onClick)
    }
}
