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


package me.knighthat.kreate3.scrobble

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.ProfileManager

/**
 * Keeps Last.fm off in every profile, in a build without it: a restored backup may bring it on.
 */
class LastFmOff(profileManager: ProfileManager, scope: CoroutineScope) {

    init {
        scope.launch {
            profileManager.activeId.filterNotNull().collectLatest { id ->
                // Written before the profile's own values are in, it would be replaced by them
                Preferences.awaitProfile(id)
                Preferences.LASTFM_ENABLED.state.collect {
                    if (it) Preferences.LASTFM_ENABLED.update(false)
                }
            }
        }
    }
}
