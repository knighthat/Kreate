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

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_close
import me.knighthat.kreate3.composeapp.resources.action_dont_show_again
import me.knighthat.kreate3.composeapp.resources.action_get_app
import me.knighthat.kreate3.composeapp.resources.dialog_body_device_warning
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.utils.FDROID_TV_APP_URL
import me.knighthat.kreate3.utils.isTelevision
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.stringResource as resString

/**
 * On a TV, says as the app opens that it is made for phones and tablets, until "Don't show again"
 * turns [Preferences.DEVICE_WARNING] off. "Get app" opens KreateTV's F-Droid page; it and Close
 * hide the dialog until the app opens again.
 */
@Composable
fun DeviceWarning() {
    val context = LocalContext.current
    val isTelevision = remember(context) { context.isTelevision }
    val enabled by Preferences.DEVICE_WARNING.collectAsStateWithLifecycle()
    var closed by rememberSaveable { mutableStateOf(false) }
    if (!isTelevision || !enabled || closed) return

    val openLink = rememberOpenLink()
    DeviceWarningDialog(
        onGetApp = {
            closed = true
            openLink(FDROID_TV_APP_URL)
        },
        onDontShowAgain = { Preferences.DEVICE_WARNING.update(false) },
        onClose = { closed = true },
    )
}

@Composable
private fun DeviceWarningDialog(
    onGetApp: () -> Unit,
    onDontShowAgain: () -> Unit,
    onClose: () -> Unit,
) {
    // A remote has no pointer: the cursor starts on Close, or the dialog can't be left
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        closeFocus.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onClose,
        text = { Text(stringResource(Res.string.dialog_body_device_warning)) },
        confirmButton = {
            // Stacked at the end, the way out of here on top
            Column(horizontalAlignment = Alignment.End) {
                TextButton(onClick = onGetApp) { Text(resString(Res.string.action_get_app)) }
                TextButton(onClick = onDontShowAgain) {
                    Text(resString(Res.string.action_dont_show_again))
                }
                TextButton(onClick = onClose, modifier = Modifier.focusRequester(closeFocus)) {
                    Text(resString(Res.string.action_close))
                }
            }
        },
    )
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun DeviceWarningPreview() = PreviewTheme {
    Surface { DeviceWarningDialog({}, {}, {}) }
}
//</editor-fold>
