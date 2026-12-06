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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_load
import me.knighthat.kreate3.composeapp.resources.action_no
import me.knighthat.kreate3.composeapp.resources.action_yes
import me.knighthat.kreate3.composeapp.resources.dialog_body_load_playlist
import me.knighthat.kreate3.composeapp.resources.dialog_body_load_playlist_1
import me.knighthat.kreate3.composeapp.resources.dialog_body_load_playlist_2
import me.knighthat.kreate3.composeapp.resources.dialog_title_load_playlist
import me.knighthat.kreate3.playback.isMetered
import org.jetbrains.compose.resources.stringResource

/**
 * Asks before the rest of a playlist that came only in part is loaded, for an action that takes
 * every song of it. Warns while the network is metered.
 *
 * @param name the playlist's quoted name, or what stands for it
 * @param onConfirm loads the rest, then goes on with the action
 * @param onSkip goes on with the action on the songs loaded so far, and loads no more; `null`
 * for an action that can't, the dialog then has no such button
 * @param onDismiss does nothing
 */
@Composable
fun LoadPlaylistDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onSkip: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val metered = remember(context) { context.isMetered() }
    LoadPlaylistDialog(name, metered, onConfirm, onSkip, onDismiss)
}

@Composable
private fun LoadPlaylistDialog(
    name: String,
    metered: Boolean,
    onConfirm: () -> Unit,
    onSkip: (() -> Unit)?,
    onDismiss: () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.dialog_title_load_playlist)) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.dialog_body_load_playlist, name))
            if (onSkip != null)
                Text(stringResource(Res.string.dialog_body_load_playlist_2))
            if (metered)
                Text(
                    text = stringResource(Res.string.dialog_body_load_playlist_1),
                    color = MaterialTheme.colorScheme.error,
                )
        }
    },
    confirmButton = {
        if (onSkip != null)
        // Three choices go one under the other, at the right
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onConfirm) { Text(stringResource(Res.string.action_yes)) }
                TextButton(onClick = onSkip) { Text(stringResource(Res.string.action_no)) }
                TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
            }
        else
            TextButton(onClick = onConfirm) { Text(stringResource(Res.string.action_load)) }
    },
    dismissButton = if (onSkip != null) {
        null
    } else {
        { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } }
    },
)

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun LoadPlaylistDialogPreview() = PreviewTheme {
    LoadPlaylistDialog(
        name = "\"Road trip\"",
        metered = false,
        onConfirm = {},
        onSkip = {},
        onDismiss = {})
}

@ComponentPreviews
@Composable
private fun LoadPlaylistMeteredDialogPreview() = PreviewTheme {
    LoadPlaylistDialog(
        name = "\"Road trip\"",
        metered = true,
        onConfirm = {},
        onSkip = null,
        onDismiss = {})
}
//</editor-fold>
