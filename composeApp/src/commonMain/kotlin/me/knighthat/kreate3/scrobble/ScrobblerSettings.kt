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
import me.knighthat.kreate3.preferences.Preference
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.ProfileManager
import me.knighthat.kreate3.preferences.Secret

/**
 * The account a profile is signed in to at a service.
 *
 * @property user the account's name
 * @property token signs what is sent for it
 */
class ScrobblerAccount(val profileId: String, val user: String, val token: String)

/** What the user chose for a service in the active profile, and who is signed in. */
interface ScrobblerSettings {

    /** Who the active profile is signed in as: profile id and name, `null` while signed out. */
    val signedIn: Flow<Pair<String, String>?>

    /** Whether listens are sent at all. */
    suspend fun isEnabled(): Boolean

    /** Whether songs of [origin] are sent, `false` while nothing is. */
    suspend fun allows(origin: Origin): Boolean

    suspend fun profileId(): String

    /** The account of the active profile, `null` while it is signed out. */
    suspend fun account(): ScrobblerAccount?

    suspend fun signIn(user: String, token: String)

    suspend fun signOut()
}

/**
 * [ScrobblerSettings] kept in [Preferences] and in the secrets [user] and [token].
 *
 * @param enabled whether anything is sent
 * @param youTube like [openSubsonic], [jellyfin] and [local], whether that source's songs are sent
 */
class PreferencesScrobblerSettings(
    private val profiles: ProfileManager,
    private val enabled: Preference<Boolean>,
    private val youTube: Preference<Boolean>,
    private val openSubsonic: Preference<Boolean>,
    private val jellyfin: Preference<Boolean>,
    private val local: Preference<Boolean>,
    private val user: Secret,
    private val token: Secret,
) : ScrobblerSettings {

    override val signedIn: Flow<Pair<String, String>?>
        get() = combine(profiles.activeId, user.state) { profile, name ->
            if (profile == null || name.isEmpty()) null else profile to name
        }.distinctUntilChanged()

    override suspend fun isEnabled(): Boolean {
        Preferences.awaitLoaded()
        return enabled.value
    }

    override suspend fun allows(origin: Origin): Boolean =
        isEnabled() && when (origin) {
            Origin.YOUTUBE -> youTube
            Origin.OPEN_SUBSONIC -> openSubsonic
            Origin.LOCAL -> local
            Origin.JELLYFIN -> jellyfin
        }.value

    override suspend fun profileId(): String = profiles.activeId.filterNotNull().first()

    override suspend fun account(): ScrobblerAccount? {
        val profile = profileId()
        val name = user.current()
        val key = token.current()
        // Switched meanwhile, the two may belong to different profiles
        if (profile != profiles.activeId.value || name.isEmpty() || key.isEmpty()) return null
        return ScrobblerAccount(profile, name, key)
    }

    override suspend fun signIn(user: String, token: String) {
        this.token.update(token)
        this.user.update(user)
        // Returns once both are saved
        this.user.current()
    }

    override suspend fun signOut() = signIn(user = "", token = "")
}
