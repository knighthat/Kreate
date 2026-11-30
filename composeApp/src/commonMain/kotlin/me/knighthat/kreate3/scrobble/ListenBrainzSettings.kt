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

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.ProfileManager
import me.knighthat.kreate3.preferences.Secrets

/**
 * The ListenBrainz account a profile is signed in to.
 *
 * @property user the account's name
 * @property token submits listens for it
 */
class ListenBrainzAccount(val profileId: String, val user: String, val token: String)

/** What the user chose for ListenBrainz in the active profile, and who is signed in. */
interface ListenBrainzSettings {

    /** Who the active profile is signed in as: profile id and name, `null` while signed out. */
    val signedIn: Flow<Pair<String, String>?>

    /** Whether listens are sent at all. */
    suspend fun isEnabled(): Boolean

    /** Whether songs of [origin] are sent, `false` while nothing is. */
    suspend fun allows(origin: Origin): Boolean

    suspend fun profileId(): String

    /** The account of the active profile, `null` while it is signed out. */
    suspend fun account(): ListenBrainzAccount?

    suspend fun signIn(user: String, token: String)

    suspend fun signOut()
}

/** [ListenBrainzSettings] kept in [Preferences] and [Secrets]. */
class PreferencesListenBrainzSettings(
    private val profiles: ProfileManager,
) : ListenBrainzSettings {

    override val signedIn: Flow<Pair<String, String>?>
        get() = combine(profiles.activeId, Secrets.LISTENBRAINZ_USER.state) { profile, user ->
            if (profile == null || user.isEmpty()) null else profile to user
        }.distinctUntilChanged()

    override suspend fun isEnabled(): Boolean {
        Preferences.awaitLoaded()
        return Preferences.LISTENBRAINZ_ENABLED.value
    }

    override suspend fun allows(origin: Origin): Boolean =
        isEnabled() && when (origin) {
            Origin.YOUTUBE -> Preferences.LISTENBRAINZ_YOUTUBE
            Origin.OPEN_SUBSONIC -> Preferences.LISTENBRAINZ_OPEN_SUBSONIC
            Origin.LOCAL -> Preferences.LISTENBRAINZ_LOCAL
        }.value

    override suspend fun profileId(): String = profiles.activeId.filterNotNull().first()

    override suspend fun account(): ListenBrainzAccount? {
        val profile = profileId()
        val user = Secrets.LISTENBRAINZ_USER.current()
        val token = Secrets.LISTENBRAINZ_TOKEN.current()
        // Switched meanwhile, the two may belong to different profiles
        if (profile != profiles.activeId.value || user.isEmpty() || token.isEmpty()) return null
        return ListenBrainzAccount(profile, user, token)
    }

    override suspend fun signIn(user: String, token: String) {
        Secrets.LISTENBRAINZ_TOKEN.update(token)
        Secrets.LISTENBRAINZ_USER.update(user)
        // Returns once both are saved
        Secrets.LISTENBRAINZ_USER.current()
    }

    override suspend fun signOut() = signIn(user = "", token = "")
}
