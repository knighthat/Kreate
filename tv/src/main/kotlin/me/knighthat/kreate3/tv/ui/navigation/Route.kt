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

package me.knighthat.kreate3.tv.ui.navigation

/**
 * Every screen KreateTV can show. Entries on the back stack are instances of this.
 */
sealed interface Route

/** The library, with its own navigation on the start side. The first screen. */
data object Home : Route

/** A search box, with suggestions for what is typed. */
data object Search : Route

/**
 * What [origin] found for [query], by kind. Opened from [Search], it belongs to the search tab.
 */
data class SearchResults(
    val query: String,
    val origin: me.knighthat.kreate3.model.Origin,
) : Route

/** What the active profile has done and kept. */
data object Account : Route

/** The settings: their pages on the start side, the one selected beside them. */
data object Settings : Route

/** Google's sign in page, which signs the active profile in to YouTube Music. Opened from settings. */
data object YouTubeSignIn : Route

/** The address of the OpenSubsonic server and the credentials to sign in. Opened from settings. */
data object OpenSubsonicSignIn : Route

/** The address of the Jellyfin server and the account to sign in. Opened from settings. */
data object JellyfinSignIn : Route

/**
 * The page of an album, artist or playlist, [page] being the phone's route for it: the view
 * models read their values from it. Opened from a library tab or the discover page.
 */
data class Detail(val page: me.knighthat.kreate3.ui.navigation.Route) : Route

/**
 * What plays: the song, the controls, the queue and the lyrics. Opened when a list starts playing
 * and from the top bar.
 */
data object Player : Route
