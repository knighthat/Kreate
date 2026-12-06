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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import me.knighthat.kreate3.preferences.Preferences

/**
 * What a screen's search bar holds, kept by its view model like its other filters: as long as the
 * screen is in the back stack, empty when it is opened again. Never stored in the preferences.
 */
class SearchText(
    private val minChars: () -> Int = { setting(3) { Preferences.FUZZY_SEARCH_MIN_CHARS.value } },
    private val defaultFuzzy: () -> Boolean = { setting(false) { Preferences.FUZZY_SEARCH_ALWAYS.value } },
    private val cutoff: () -> Int = { setting(DEFAULT_CUTOFF) { Preferences.FUZZY_SEARCH_CUTOFF.value } },
) {

    private val _text = MutableStateFlow("")

    private val _fuzzy = MutableStateFlow(defaultFuzzy())

    /**
     * Whether the bar searches fuzzily (the bar's own toggle) or exactly. It starts as the General
     * setting says, when the screen's view model is made, and stays what the toggle made it as long
     * as the screen is in the back stack; the toggle never changes the setting.
     */
    val fuzzy: StateFlow<Boolean> = _fuzzy.asStateFlow()

    /** The text as typed, for the bar. */
    val text: StateFlow<String> = _text.asStateFlow()

    /**
     * The text the list goes by: without the spaces around it, only when that changes, so a space
     * typed at the end doesn't load the list again. Empty keeps every item.
     */
    val query: Flow<String> = _text.map { it.trim() }.distinctUntilChanged()

    /**
     * What the list goes by: [query] and whether it is fuzzy. A fuzzy search with fewer
     * characters than the setting asks for doesn't search yet: its query is empty, every item.
     */
    val request: Flow<SearchRequest> = combine(query, _fuzzy, ::requestOf).distinctUntilChanged()

    /** [query] right now, for the actions on what the list shows. */
    val current: String
        get() = _text.value.trim()

    /** [request] right now, for the actions on what the list shows. */
    val currentRequest: SearchRequest
        get() = requestOf(current, _fuzzy.value)

    /** Whether the text is too short for a fuzzy search, which then leaves the list whole. */
    val tooShort: Boolean
        get() = _fuzzy.value && current.length < minChars()

    /** The characters a fuzzy search needs, see [tooShort]. */
    val minimumChars: Int
        get() = minChars()

    /** Takes the bar's toggle between exact and fuzzy. */
    fun setFuzzy(on: Boolean) {
        _fuzzy.value = on
    }

    private fun requestOf(query: String, fuzzy: Boolean): SearchRequest =
        if (query.isEmpty() || (fuzzy && query.length < minChars()))
            SearchRequest("", false)
        else
            SearchRequest(query, fuzzy, if (fuzzy) cutoff() else DEFAULT_CUTOFF)

    /** Takes what the user typed. */
    fun type(text: String) {
        _text.value = text
    }

    /** Empties the bar, for a bar that hides. */
    fun clear() {
        _text.value = ""
    }
}

/** The score, in percent, a fuzzy match needs unless the setting says otherwise. */
const val DEFAULT_CUTOFF = 80

/**
 * What a list is narrowed by: [query] (empty keeps every item) and whether it matches [fuzzy] or
 * exactly, in which case [cutoff] is the lowest score in percent a result needs.
 */
data class SearchRequest(val query: String, val fuzzy: Boolean, val cutoff: Int = DEFAULT_CUTOFF) {

    val isEmpty: Boolean
        get() = query.isEmpty()
}

/** What [read] gets from the preferences, [fallback] where they aren't started (unit tests). */
private inline fun <T> setting(fallback: T, read: () -> T): T =
    try {
        read()
    } catch (_: Throwable) {
        fallback
    }
