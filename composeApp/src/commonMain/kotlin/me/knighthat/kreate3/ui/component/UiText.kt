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

import androidx.compose.runtime.Composable
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A text that isn't read yet. Reading a compose resource is `suspend` outside a composition, so
 * code that builds a text without either (helpers, mappers) returns one of these and the caller
 * reads it with [asString] (in a composition) or [get] (in a coroutine). A [UiText] among the
 * arguments is read first, like a quoted name inside a sentence.
 */
sealed interface UiText {

    /** A text that is already read, like a name from the database. */
    data class Plain(val text: String) : UiText

    class Res(val resource: StringResource, vararg val args: Any) : UiText

    class Plural(val resource: PluralStringResource, val quantity: Int, vararg val args: Any) :
        UiText

    /** [parts] one after another, with [separator] between. */
    class Join(val parts: List<UiText>, val separator: String = " ") : UiText
}

/** The text, read in a composition. */
@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Plain -> text
    is UiText.Join -> parts.map { it.asString() }.joinToString(separator)
    is UiText.Res -> stringResource(
        resource,
        *args.map { if (it is UiText) it.asString() else it }.toTypedArray()
    )

    is UiText.Plural -> pluralStringResource(
        resource,
        quantity,
        *args.map { if (it is UiText) it.asString() else it }.toTypedArray(),
    )
}

/** The text, read in a coroutine. */
suspend fun UiText.get(): String = when (this) {
    is UiText.Plain -> text
    is UiText.Join -> parts.map { it.get() }.joinToString(separator)
    is UiText.Res -> getString(
        resource,
        *args.map { if (it is UiText) it.get() else it }.toTypedArray()
    )

    is UiText.Plural -> getPluralString(
        resource,
        quantity,
        *args.map { if (it is UiText) it.get() else it }.toTypedArray(),
    )
}
