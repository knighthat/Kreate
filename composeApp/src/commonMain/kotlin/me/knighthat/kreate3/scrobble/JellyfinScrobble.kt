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
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import okio.ByteString.Companion.encodeUtf8
import kotlin.time.Instant

private const val UNAUTHORIZED = 401
private const val BAD_REQUEST = 400
private const val NOT_FOUND = 404

/**
 * The Jellyfin server as a place plays are reported to: the song playing now, and a play that
 * lasted long enough, which the server counts for the user.
 *
 * @param scrobble `JellyfinProvider.scrobble`
 */
class JellyfinScrobbleService(
    private val scrobble: suspend (songId: String, playedAt: Instant?) -> Boolean,
) : ScrobbleService {

    // A server refusing one play, like of a song it no longer has, refuses only that one
    override val batchSize: Int = 1

    override suspend fun nowPlaying(token: String, track: ScrobbleTrack): SendResult =
        send(track.songId, playedAt = null)

    override suspend fun submit(token: String, listens: List<QueuedListen>): SendResult {
        val listen = listens.single()
        val songId = listen.songId ?: return SendResult.Rejected
        return send(songId, Instant.fromEpochSeconds(listen.listenedAt))
    }

    private suspend fun send(songId: String, playedAt: Instant?): SendResult =
        try {
            if (scrobble(songId, playedAt))
                SendResult.Accepted
            else
            // Turned off meanwhile, it waits
                SendResult.Unreachable
        } catch (e: ServerException) {
            e.check.toSendResult()
        }

    private fun ServerCheck.toSendResult(): SendResult = when (this) {
        is ServerCheck.Rejected -> when (code) {
            UNAUTHORIZED -> SendResult.SignInRejected
            BAD_REQUEST, NOT_FOUND -> SendResult.Rejected
            else -> SendResult.Refused
        }

        ServerCheck.NotSubsonic -> SendResult.Refused
        else -> SendResult.Unreachable
    }
}

/**
 * [ScrobblerSettings] of the Jellyfin server the active profile uses. It has no sign in of its
 * own: the account is the server's, so a play only goes to the address and user it waited for.
 */
class JellyfinScrobblerSettings(private val profiles: ProfileManager) : ScrobblerSettings {

    override val signedIn: Flow<Pair<String, String>?>
        get() = combine(
            profiles.activeId,
            Preferences.JELLYFIN_URL.state,
            Secrets.JELLYFIN_USER_ID.state,
            Secrets.JELLYFIN_TOKEN.state,
        ) { profile, url, userId, token ->
            val user = userOf(url, userId, token)
            if (profile == null || user == null) null else profile to user
        }.distinctUntilChanged()

    override suspend fun isEnabled(): Boolean {
        Preferences.awaitLoaded()
        return Preferences.JELLYFIN_ENABLED.value && Preferences.JELLYFIN_REPORT_PLAYS.value
    }

    override suspend fun allows(origin: Origin): Boolean =
        origin == Origin.JELLYFIN && isEnabled()

    override suspend fun profileId(): String = profiles.activeId.filterNotNull().first()

    override suspend fun account(): ScrobblerAccount? {
        val profile = profileId()
        val url = Preferences.JELLYFIN_URL.value
        val userId = Secrets.JELLYFIN_USER_ID.current()
        val token = Secrets.JELLYFIN_TOKEN.current()
        // Switched meanwhile, the values may belong to different profiles
        if (profile != profiles.activeId.value) return null
        val user = userOf(url, userId, token) ?: return null
        // Changes with the token, so a refused sign in is tried again after signing in again
        return ScrobblerAccount(profile, user, token = "$user\n$token".encodeUtf8().sha256().hex())
    }

    /** Nothing to do, the Jellyfin settings hold the sign in. */
    override suspend fun signIn(user: String, token: String) = Unit

    override suspend fun signOut() = Unit

    /** Names the account without a secret, `null` while the server or the sign in is missing. */
    private fun userOf(url: String, userId: String, token: String): String? {
        val server = url.trim().trimEnd('/').ifEmpty { return null }
        if (userId.isEmpty() || token.isEmpty()) return null
        return "$server $userId"
    }
}
