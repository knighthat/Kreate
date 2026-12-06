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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.characters
import me.knighthat.kreate3.composeapp.resources.menu_search_bar
import me.knighthat.kreate3.composeapp.resources.semantic_exact_search
import me.knighthat.kreate3.composeapp.resources.semantic_fuzzy_search
import me.knighthat.kreate3.composeapp.resources.snackbar_search_needs_characters
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A slim search bar that narrows the list of the screen it's on as the user types: a search icon,
 * the text ([hint] while empty), then a backspace button emptying it while it holds anything. The
 * keyboard's Search key puts the keyboard away, the list already follows the text, and says so
 * when a fuzzy search has too few characters to start.
 *
 * The field keeps its own text and reports each change through [onTextChange]; [text] is only
 * where it starts (the screen's kept search). Echoing the reported text back into the field lost
 * letters typed while an older value was still on its way.
 *
 * @param fuzzy whether the search is a fuzzy one, shown by the toggle before the backspace button;
 * `null` for a bar without it, always exact
 * @param onFuzzyChange the toggle was tapped, [fuzzy] changes only through the caller
 * @param minChars characters a fuzzy search needs before it narrows the list
 */
@Composable
fun FilterField(
    text: String,
    onTextChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    fuzzy: Boolean? = null,
    onFuzzyChange: (Boolean) -> Unit = {},
    minChars: Int = 1,
) {
    val focusManager = LocalFocusManager.current
    val notifier = LocalNotifier.current
    val needsChars = stringResource(
        Res.string.snackbar_search_needs_characters,
        pluralStringResource(Res.plurals.characters, minChars, minChars),
    )
    val textStyle = MaterialTheme.typography.bodyMedium
    // Not saved apart from the view model: a bar shown again starts from the text it holds
    val state = remember { TextFieldState(text) }
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect { currentOnTextChange(it) }
    }

    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = {
            if (fuzzy == true && state.text.trim().length < minChars) notifier.post(needsChars)
            focusManager.clearFocus()
        },
        modifier = modifier,
        decorator = { field ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(FIELD_HEIGHT)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                    .padding(start = 12.dp, end = 4.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.search),
                    // The hint says what the field is for
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(ICON_SIZE),
                )
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    if (state.text.isEmpty())
                        Text(
                            text = hint,
                            style = textStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    field()
                }
                // As tall as the field, which is slimmer than the usual touch target
                CompositionLocalProvider(
                    LocalMinimumInteractiveComponentSize provides Dp.Unspecified
                ) {
                    if (fuzzy != null)
                        FuzzyToggle(fuzzy, onClick = { onFuzzyChange(!fuzzy) })
                    if (state.text.isNotEmpty())
                        ClearSearchButton(
                            onClick = { state.clearText() },
                            iconSize = ICON_SIZE,
                            modifier = Modifier.size(FIELD_HEIGHT),
                        )
                }
            }
        },
    )
}

/** The [FilterField]'s switch between a fuzzy search ([fuzzy], lit) and an exact one. */
@Composable
private fun FuzzyToggle(fuzzy: Boolean, onClick: () -> Unit) {
    val description =
        stringResource(if (fuzzy) Res.string.semantic_fuzzy_search else Res.string.semantic_exact_search)
    Tooltip(description) {
        IconButton(onClick = onClick, modifier = Modifier.size(FIELD_HEIGHT)) {
            Icon(
                painter = painterResource(R.drawable.manage_search),
                contentDescription = description,
                tint = if (fuzzy)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(ICON_SIZE),
            )
        }
    }
}

/**
 * The sheet's switch showing a page's [FilterField], for a page whose bar is hidden at first. It
 * applies at once, see [ConfigToggle].
 */
@Composable
fun SearchBarToggle(checked: Boolean, enabled: Boolean = true, onToggle: () -> Unit) =
    ConfigToggle(
        icon = R.drawable.search,
        label = stringResource(Res.string.menu_search_bar),
        checked = checked,
        enabled = enabled,
        onToggle = onToggle,
    )

/** How tall a [FilterField] is, well under the 48dp of the buttons beside it. */
private val FIELD_HEIGHT = 32.dp

/** How big the search icon and the clear button's icon are drawn. */
private val ICON_SIZE = 18.dp

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun FilterFieldPreview() = PreviewTheme {
    Surface {
        Column(Modifier.width(360.dp)) {
            FilterField(
                text = "",
                onTextChange = {},
                hint = "Search songs",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            )
            FilterField(
                text = "Moon",
                onTextChange = {},
                hint = "Search songs",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            )
            FilterField(
                text = "Moonligt",
                onTextChange = {},
                hint = "Search songs",
                fuzzy = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            )
            FilterField(
                text = "Moonligt",
                onTextChange = {},
                hint = "Search songs",
                fuzzy = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
            )
        }
    }
}
//</editor-fold>
