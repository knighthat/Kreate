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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import me.knighthat.kreate3.R

/**
 * A dialog laid out by the window's shape.
 *
 * Portrait: one column, the title on top, the body in the middle and the buttons at the bottom,
 * one per row, aligned to the end.
 * Landscape: the title on top, below it the texts on the left and the buttons at the bottom right in a
 * column, one per row, aligned to the end.
 *
 * The title row is laid out like a `ListItem`: [icon], the [title], then [trailingIcon] (a reset
 * `IconButton`, say). A dialog needing no Close button leaves out [confirmButton].
 *
 * Takes the same slots as Material's `AlertDialog`. [confirmButton] comes first, [dismissButton]
 * under it; a slot may hold several buttons in a `Column(horizontalAlignment = Alignment.End)`.
 * The body slot does not scroll by itself: a body that can outgrow the window scrolls on its own.
 */
@Composable
fun KreateDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    // Drawn full width of the window by hand: the platform's default width is narrow in landscape
    val dialogProperties = DialogProperties(
        dismissOnBackPress = properties.dismissOnBackPress,
        dismissOnClickOutside = properties.dismissOnClickOutside,
        securePolicy = properties.securePolicy,
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = properties.decorFitsSystemWindows,
    )
    val windowSize = LocalWindowInfo.current.containerSize
    val isLandscape = windowSize.width > windowSize.height

    Dialog(onDismissRequest, dialogProperties) {
        Box(Modifier
            .safeDrawingPadding()
            .padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = modifier
                    .widthIn(min = 280.dp, max = if (isLandscape) 640.dp else 560.dp)
                    .wrapContentHeight(),
                shape = AlertDialogDefaults.shape,
                color = AlertDialogDefaults.containerColor,
                tonalElevation = AlertDialogDefaults.TonalElevation,
            ) {
                Column(Modifier.padding(24.dp)) {
                    if (icon != null || title != null || trailingIcon != null)
                        Row(
                            modifier = Modifier.padding(bottom = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            if (icon != null)
                                CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.iconContentColor) {
                                    icon()
                                }
                            Box(Modifier.weight(1f)) {
                                if (title != null)
                                    CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.titleContentColor) {
                                        ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
                                    }
                            }
                            if (trailingIcon != null)
                                CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.iconContentColor) {
                                    trailingIcon()
                                }
                        }

                    val body: @Composable () -> Unit = {
                        if (text != null)
                            CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.textContentColor) {
                                ProvideTextStyle(MaterialTheme.typography.bodyMedium) { text() }
                            }
                    }
                    val buttons: @Composable () -> Unit = {
                        if (confirmButton != null || dismissButton != null)
                            Column(horizontalAlignment = Alignment.End) {
                                ProvideTextStyle(LocalTextStyle.current) {
                                    confirmButton?.invoke()
                                    dismissButton?.invoke()
                                }
                            }
                    }

                    if (isLandscape) {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Box(Modifier.weight(1f)) { body() }
                            Box(Modifier.align(Alignment.Bottom)) { buttons() }
                        }
                    } else {
                        Box(Modifier.weight(1f, fill = false)) { body() }
                        if (confirmButton != null || dismissButton != null)
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 24.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                buttons()
                            }
                    }
                }
            }
        }
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun KreateDialogPreview() = PreviewTheme {
    KreateDialog(
        onDismissRequest = {},
        title = { Text("Delete playlist?") },
        text = { Text("The playlist \"Road trip\" and its order are removed from this device. The songs stay in your library.") },
        confirmButton = { TextButton(onClick = {}) { Text("Delete") } },
        dismissButton = { TextButton(onClick = {}) { Text("Cancel") } },
    )
}

@ComponentPreviews
@Composable
private fun KreateDialogIconsPreview() = PreviewTheme {
    KreateDialog(
        onDismissRequest = {},
        icon = { Icon(painterResource(R.drawable.tune), contentDescription = null) },
        trailingIcon = { ResetButton(onClick = {}) },
        title = { Text("Sound") },
        text = { Text("A dialog with no buttons: the reset sits after the title.") },
    )
}
//</editor-fold>
