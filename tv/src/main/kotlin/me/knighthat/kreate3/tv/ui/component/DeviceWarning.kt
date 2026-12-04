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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_close
import me.knighthat.kreate3.composeapp.resources.action_dont_show_again
import me.knighthat.kreate3.composeapp.resources.action_get_app
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.utils.FDROID_PHONE_APP_URL
import me.knighthat.kreate3.utils.isTelevision
import org.jetbrains.compose.resources.stringResource as resString

/**
 * On anything but a TV, says as the app opens that it is made for TV, until "Don't show again"
 * turns [Preferences.DEVICE_WARNING] off. "Get app" opens the phone app's F-Droid page; it and
 * Close hide the dialog until the app opens again.
 */
@Composable
fun DeviceWarning() {
    val context = LocalContext.current
    val isTelevision = remember(context) { context.isTelevision }
    val enabled by Preferences.DEVICE_WARNING.collectAsStateWithLifecycle()
    var closed by rememberSaveable { mutableStateOf(false) }
    if (isTelevision || !enabled || closed) return

    val uriHandler = LocalUriHandler.current
    DeviceWarningDialog(
        onGetApp = {
            closed = true
            try {
                uriHandler.openUri(FDROID_PHONE_APP_URL)
            } catch (_: IllegalArgumentException) {
                // How the handler says no app can open it; the TV app has no messages to say so
            }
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
) = Dialog(onDismissRequest = onClose) { DeviceWarningPanel(onGetApp, onDontShowAgain, onClose) }

@Composable
private fun DeviceWarningPanel(
    onGetApp: () -> Unit,
    onDontShowAgain: () -> Unit,
    onClose: () -> Unit,
) = Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.widthIn(max = 560.dp)
) {
    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier.padding(24.dp)
    ) {
        Text(
            text = stringResource(R.string.dialog_body_device_warning),
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(16.dp))
        // Stacked at the end, each as wide as its label
        DialogButton(resString(Res.string.action_get_app), onGetApp)
        DialogButton(resString(Res.string.action_dont_show_again), onDontShowAgain)
        DialogButton(resString(Res.string.action_close), onClose)
    }
}

/** One [ActionButton] on a row of its own. */
@Composable
private fun DialogButton(label: String, onClick: () -> Unit) = Row(
    Modifier
        .width(IntrinsicSize.Max)
        .padding(top = 8.dp)
        .height(48.dp)
) {
    ActionButton(label, contentPadding = PaddingValues(horizontal = 16.dp), onClick = onClick)
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@Preview
@Composable
private fun DeviceWarningPreview() = DeviceWarningPanel({}, {}, {})
//</editor-fold>
