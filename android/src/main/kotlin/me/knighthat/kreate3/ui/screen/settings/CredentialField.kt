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

package me.knighthat.kreate3.ui.screen.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.visibility
import me.knighthat.kreate3.composeapp.resources.visibility_off
import me.knighthat.kreate3.ui.component.Tooltip
import org.jetbrains.compose.resources.painterResource

/**
 * A field of one line for a credential. With [hidden] it shows as dots, and an eye button at its
 * end shows or hides the text. While not [enabled] it is dimmed and can't be typed in.
 *
 * @param label none when `null`, for a field whose dialog already says what it takes
 * @param placeholder shown while the field is empty and focused, none when `null`
 * @param keyboardType the keyboard to show, a password one while [hidden] by default
 * @param error why the text is not acceptable, shown under the field; `null` when it is
 */
@Composable
internal fun CredentialField(
    label: String?,
    value: String,
    onValueChange: (String) -> Unit,
    hidden: Boolean,
    imeAction: ImeAction,
    modifier: Modifier = Modifier.fillMaxWidth(),
    placeholder: String? = null,
    enabled: Boolean = true,
    keyboardType: KeyboardType = if (hidden) KeyboardType.Password else KeyboardType.Text,
    error: String? = null,
) {
    var revealed by rememberSaveable { mutableStateOf(false) }

    val labelText = label?.let { @Composable { Text(it) } }
    val placeholderText = placeholder?.let { @Composable { Text(it) } }
    val errorText = error?.let { @Composable { Text(it) } }
    val keyboardOptions = KeyboardOptions(
        keyboardType = keyboardType,
        autoCorrectEnabled = false,
        imeAction = imeAction,
    )

    if (hidden) {
        OutlinedSecureTextField(
            state = rememberSyncedTextFieldState(value, onValueChange),
            label = labelText?.let { text -> { text() } },
            placeholder = placeholderText,
            enabled = enabled,
            isError = error != null,
            supportingText = errorText,
            trailingIcon = {
                val description = stringResource(
                    if (revealed) R.string.semantic_hide_text else R.string.semantic_show_text
                )
                Tooltip(description) {
                    IconButton(onClick = { revealed = !revealed }, enabled = enabled) {
                        Icon(
                            painterResource(
                                if (revealed)
                                    Res.drawable.visibility_off
                                else
                                    Res.drawable.visibility
                            ),
                            contentDescription = description,
                        )
                    }
                }
            },
            keyboardOptions = keyboardOptions,
            // Every character stays a dot until revealed, the last typed one too
            textObfuscationMode =
                if (revealed) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
            modifier = modifier,
        )
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = labelText,
            placeholder = placeholderText,
            enabled = enabled,
            singleLine = true,
            isError = error != null,
            supportingText = errorText,
            keyboardOptions = keyboardOptions,
            modifier = modifier,
        )
    }
}

/**
 * The state a secure field types into, kept equal to [value]: typing reports the text through
 * [onValueChange], and a [value] changed from outside (a reset, a loaded setting) replaces the
 * text.
 */
@Composable
internal fun rememberSyncedTextFieldState(
    value: String,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(value) {
        if (state.text.toString() != value)
            state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect {
            if (it != currentValue)
                currentOnValueChange(it)
        }
    }
    return state
}
