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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

/**
 * Gives the cursor back to the item a screen opened another one from, once the screen shows again.
 * Create it each time the screen enters, over a [opened] that outlives that.
 */
@Stable
class FocusReturn(private val opened: MutableState<String?>) {

    /** The item still waiting for the cursor, `null` once it has it or if there is none. */
    var pending: String? by mutableStateOf(opened.value)
        private set

    /** [key]'s item is opening another screen. */
    fun onOpen(key: String) {
        opened.value = key
    }

    fun done() {
        pending = null
        opened.value = null
    }
}

// How long the item to return to has to show up
private val FOCUS_RETURN_TIMEOUT = 1.seconds

/**
 * A screen's [FocusReturn], saved while another screen is on top. [fallback] takes the cursor when
 * there is no item to return to: right away on a first visit, after a moment if that item is gone.
 */
@Composable
fun rememberFocusReturn(fallback: FocusRequester): FocusReturn {
    val opened = rememberSaveable { mutableStateOf<String?>(null) }
    val focusReturn = remember { FocusReturn(opened) }
    LaunchedEffect(Unit) {
        if (focusReturn.pending != null) {
            delay(FOCUS_RETURN_TIMEOUT)
            if (focusReturn.pending == null) return@LaunchedEffect
            focusReturn.done()
        }
        fallback.requestFocus()
    }
    return focusReturn
}

/** For the item known as [key]: takes the cursor if it is the one to return to. */
@Composable
fun FocusReturn?.target(key: String): Modifier {
    if (this == null || pending != key) return Modifier

    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        // A lazy layout places the item after composing it
        withFrameNanos {}
        requester.requestFocus()
        done()
    }
    return Modifier.focusRequester(requester)
}
