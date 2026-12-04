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

import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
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

/**
 * On a TV, says as the app opens that it is made for phones and tablets, until "Don't show again"
 * turns [Preferences.DEVICE_WARNING] off. "Get app" opens KreateTV's F-Droid page; every button,
 * Back and a tap outside close the panel until the app opens again.
 */
@Composable
fun DeviceWarning() {
    val context = LocalContext.current
    val isTelevision = remember(context) { context.isTelevision }
    val enabled by Preferences.DEVICE_WARNING.collectAsStateWithLifecycle()
    var closed by rememberSaveable { mutableStateOf(false) }
    if (!isTelevision || !enabled || closed) return

    val openLink = rememberOpenLink()
    var neverAgain by rememberSaveable { mutableStateOf(false) }
    // Both apply once the panel has slid out, either one removes it at once
    SideSheet(
        onDismiss = {
            closed = true
            if (neverAgain) Preferences.DEVICE_WARNING.update(false)
        }
    ) { close ->
        // A remote has no pointer: the cursor starts on Close
        val closeFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            withFrameNanos {}
            closeFocus.requestFocus()
        }

        DeviceWarningContent(
            onGetApp = {
                openLink(FDROID_TV_APP_URL)
                close()
            },
            onDontShowAgain = {
                neverAgain = true
                close()
            },
            onClose = close,
            closeModifier = Modifier.focusRequester(closeFocus),
        )
    }
}

/**
 * A modal sheet sliding in from the end over a dimmed screen, in a window of its own so a remote's
 * cursor stays in it. Material has none; only this warning, which shows on a TV, uses it.
 *
 * @param onDismiss called once the sheet has slid out
 * @param content its `close` slides the sheet out
 */
@Composable
private fun SideSheet(onDismiss: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val visibility = remember { MutableTransitionState(false).apply { targetState = true } }
    val close = { visibility.targetState = false }

    // Shown for the first time (current false, target true) is not the end of the exit
    LaunchedEffect(visibility.currentState, visibility.targetState) {
        if (!visibility.currentState && !visibility.targetState) onDismiss()
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        // Without the window's own animation and dim, only the slide and the scrim's fade show
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setWindowAnimations(-1)
            window?.setDimAmount(0f)
            window?.setLayout(MATCH_PARENT, MATCH_PARENT)
        }

        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(visibility, enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .pointerInput(Unit) { detectTapGestures { close() } }
                )
            }
            AnimatedVisibility(
                visibleState = visibility,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it }
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(420.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    content(close)
                }
            }
        }
    }
}

@Composable
private fun DeviceWarningContent(
    onGetApp: () -> Unit,
    onDontShowAgain: () -> Unit,
    onClose: () -> Unit,
    closeModifier: Modifier = Modifier,
) = Column(
    verticalArrangement = Arrangement.spacedBy(12.dp),
    // Inside a TV's overscan at the screen's edges
    modifier = Modifier
        .fillMaxHeight()
        .padding(start = 32.dp, top = 27.dp, end = 48.dp, bottom = 27.dp)
) {
    Text(
        text = stringResource(Res.string.dialog_body_device_warning),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .weight(1f)
            .verticalScroll(rememberScrollState())
    )
    Spacer(Modifier)
    RemoteButton(stringResource(Res.string.action_get_app), onGetApp)
    RemoteButton(stringResource(Res.string.action_dont_show_again), onDontShowAgain)
    RemoteButton(stringResource(Res.string.action_close), onClose, closeModifier)
}

/** A button easy to follow from across a room: as wide as the sheet, filled with the cursor. */
@Composable
private fun RemoteButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        color = if (isFocused) colors.primary else colors.surfaceContainerHighest,
        contentColor = if (isFocused) colors.onPrimary else colors.onSurface,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
        }
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun DeviceWarningPreview() = PreviewTheme {
    Surface(Modifier.width(420.dp)) { DeviceWarningContent({}, {}, {}) }
}
//</editor-fold>
