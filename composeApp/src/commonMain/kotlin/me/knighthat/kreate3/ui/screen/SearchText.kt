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

package me.knighthat.kreate3.ui.screen

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * What a screen's search bar holds, kept by its view model like its other filters: as long as the
 * screen is in the back stack, empty when it is opened again. Never stored in the preferences.
 */
class SearchText {

    private val _text = MutableStateFlow("")

    /** The text as typed, for the bar. */
    val text: StateFlow<String> = _text.asStateFlow()

    /**
     * The text the list goes by: without the spaces around it, only when that changes, so a space
     * typed at the end doesn't load the list again. Empty keeps every item.
     */
    val query: Flow<String> = _text.map { it.trim() }.distinctUntilChanged()

    /** [query] right now, for the actions on what the list shows. */
    val current: String
        get() = _text.value.trim()

    /** Takes what the user typed. */
    fun type(text: String) {
        _text.value = text
    }

    /** Empties the bar, for a bar that hides. */
    fun clear() {
        _text.value = ""
    }
}
