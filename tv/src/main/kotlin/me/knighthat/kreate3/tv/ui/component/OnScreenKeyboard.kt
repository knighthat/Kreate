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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** The keyboards, one at a time. */
private enum class KeyboardMode { TEXT, NUMBERS, SPECIAL }

/**
 * What the letters keyboard is made for. Only its letter rows differ, the digits and symbols are
 * the same in every one.
 */
enum class KeyboardLayout(internal val letterRows: List<String>) {

    /** Words: the letters only. */
    TEXT(listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")),

    /** Web addresses: `.` and `/` after `m`, the symbols they need most, without a switch. */
    ADDRESS(listOf("qwertyuiop", "asdfghjkl", "zxcvbnm./"));
}
private val NUMBER_ROWS = listOf("12345", "67890")

// Every printable ASCII character that is neither a letter nor a digit
private val SPECIAL_ROWS = listOf("!\"#\$%&'()*", "+,-./:;<=>", "?@[\\]^_`{|", "}~")

// How the keyboard's width is shared between the characters and the column on the right
private const val CHARACTERS_WEIGHT = 8f
private const val SIDE_WEIGHT = 2f

// Keys that aren't characters
private const val CAPS = "⇧"
private const val NUMBERS = "123"
private const val SPECIAL = "#+="
private const val TEXT = "ABC"
private const val SPACE = "␣"

/**
 * A keyboard drawn in the screen, since a TV's system keyboard is out of place beside the D-pad.
 * The characters are on the left and a column on the right holds the keys that switch the
 * keyboard and the space. It starts with letters, where the caps key capitalizes the next letter only. Its numbers key
 * leads to the digits, whose special key leads to the ASCII symbols, and each of those has the key
 * back. A key that changes the keyboard gives the cursor to the key that leads back, so pressing
 * it twice returns; the letters have only the numbers key, which takes it from any keyboard.
 *
 * Requesting focus on [modifier] (with `focusRequester`) lands on its first key.
 *
 * @param onType called with the character a key types
 * @param layout the letters keyboard's rows, see [KeyboardLayout]
 */
@Composable
fun OnScreenKeyboard(
    onType: (Char) -> Unit,
    modifier: Modifier = Modifier,
    layout: KeyboardLayout = KeyboardLayout.TEXT,
) {
    var mode by rememberSaveable { mutableStateOf(KeyboardMode.TEXT) }
    var previous by remember { mutableStateOf(KeyboardMode.TEXT) }
    var hasSwitched by remember { mutableStateOf(false) }
    var isCaps by remember { mutableStateOf(false) }
    val returnKey = remember { FocusRequester() }

    // The key that was pressed is gone with its keyboard, so the cursor goes to its way back
    LaunchedEffect(mode) {
        if (hasSwitched) {
            withFrameNanos { }
            runCatching { returnKey.requestFocus() }
        }
    }

    fun switchTo(next: KeyboardMode) {
        previous = mode
        mode = next
        hasSwitched = true
    }

    fun type(char: Char) {
        onType(if (isCaps) char.uppercaseChar() else char)
        isCaps = false
    }

    fun returnModifier(target: KeyboardMode) =
        if (target == previous) Modifier.focusRequester(returnKey) else Modifier

    Row(
        modifier = modifier.focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // The characters
        Column(
            modifier = Modifier
                .weight(CHARACTERS_WEIGHT)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (mode) {
                KeyboardMode.TEXT -> layout.letterRows.forEach { letters ->
                    KeyRow {
                        letters.forEach { Key(if (isCaps) it.uppercase() else "$it", { type(it) }) }
                    }
                }

                KeyboardMode.NUMBERS -> NUMBER_ROWS.forEach { digits ->
                    KeyRow { digits.forEach { Key("$it", { onType(it) }) } }
                }

                KeyboardMode.SPECIAL -> SPECIAL_ROWS.forEach { symbols ->
                    KeyRow { symbols.forEach { Key("$it", { onType(it) }) } }
                }
            }
        }

        // What switches the keyboard and the space, on the right of the characters
        Column(
            modifier = Modifier
                .weight(SIDE_WEIGHT)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when (mode) {
                KeyboardMode.TEXT -> {
                    SideKey(CAPS, { isCaps = !isCaps }, isActive = isCaps)
                    // The only key that switches here, so it takes the cursor from any keyboard
                    SideKey(
                        NUMBERS,
                        { switchTo(KeyboardMode.NUMBERS) },
                        modifier = Modifier.focusRequester(returnKey)
                    )
                }

                KeyboardMode.NUMBERS -> {
                    SideKey(
                        SPECIAL,
                        { switchTo(KeyboardMode.SPECIAL) },
                        modifier = returnModifier(KeyboardMode.SPECIAL)
                    )
                    SideKey(
                        TEXT,
                        { switchTo(KeyboardMode.TEXT) },
                        modifier = returnModifier(KeyboardMode.TEXT)
                    )
                }

                KeyboardMode.SPECIAL -> {
                    SideKey(
                        NUMBERS,
                        { switchTo(KeyboardMode.NUMBERS) },
                        modifier = returnModifier(KeyboardMode.NUMBERS)
                    )
                    SideKey(
                        TEXT,
                        { switchTo(KeyboardMode.TEXT) },
                        modifier = returnModifier(KeyboardMode.TEXT)
                    )
                }
            }
            SideKey(SPACE, { onType(' ') })
        }
    }
}

/**
 * Types with a hardware keyboard into what [OnScreenKeyboard] types into, wherever the cursor is
 * inside. It runs before the key with the cursor sees the key press, so Space types a space instead
 * of pressing that key. Keys that aren't characters (arrows, Back, and Enter without [onEnter]) are
 * left to move the cursor and press, and shortcuts (Ctrl, Alt, Meta held) type nothing. The
 * D-pad's center is never Enter, it keeps pressing what has the cursor.
 *
 * @param onType called with the character typed, shift and caps lock already applied
 * @param onBackspace called for Backspace, like the screen's backspace button
 * @param onEnter called for the keyboard's Enter instead of pressing what has the cursor, `null` to
 * leave Enter pressing it
 */
fun Modifier.hardwareTyping(
    onType: (Char) -> Unit,
    onBackspace: () -> Unit,
    onEnter: (() -> Unit)? = null,
): Modifier =
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed)
            return@onPreviewKeyEvent false

        if (event.key == Key.Backspace) {
            onBackspace()
            return@onPreviewKeyEvent true
        }
        if (onEnter != null && (event.key == Key.Enter || event.key == Key.NumPadEnter)) {
            onEnter()
            return@onPreviewKeyEvent true
        }

        val codePoint = event.utf16CodePoint
        val char = codePoint.toChar()
        if (codePoint == 0 || char.isISOControl())
            false
        else {
            onType(char)
            true
        }
    }

@Composable
private fun ColumnScope.KeyRow(content: @Composable RowScope.() -> Unit) =
    Row(
        modifier = Modifier
            .weight(1f)
            .fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content
    )

/** A key of a row of characters, as wide as the others in it. */
@Composable
private fun RowScope.Key(label: String, onClick: () -> Unit) =
    KeyBox(label, onClick, Modifier
        .weight(1f)
        .fillMaxHeight())

/** A key of the column on the right, as tall as the others in it. */
@Composable
private fun ColumnScope.SideKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
) = KeyBox(label, onClick, modifier
    .weight(1f)
    .fillMaxWidth(), isActive)

/**
 * One key. An [isActive] one, like caps while it's on, is lit.
 */
@Composable
private fun KeyBox(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    isActive: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceVariant.copy(alpha = if (isActive) 1f else 0.5f))
            .border(2.dp, outline, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = colors.onSurface)
    }
}

@Preview(widthDp = 600, heightDp = 160)
@Composable
private fun OnScreenKeyboardPreview() = OnScreenKeyboard({})

@Preview(widthDp = 600, heightDp = 160)
@Composable
private fun AddressKeyboardPreview() = OnScreenKeyboard({}, layout = KeyboardLayout.ADDRESS)
