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
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.ProfileManager
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import okio.ByteString.Companion.encodeUtf8
import kotlin.time.Instant

// Error codes of the Subsonic API
private const val MISSING_PARAMETER = 10
private const val DATA_NOT_FOUND = 70

/** Wrong credentials, a way of signing in the server doesn't take, or an invalid API key. */
private val SIGN_IN_ERRORS = 40..44

/**
 * The OpenSubsonic server as a place plays are reported to, which knows its songs by their id.
 *
 * @param scrobble `OpenSubsonicProvider.scrobble`
 */
class OpenSubsonicScrobbleService(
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
            in SIGN_IN_ERRORS -> SendResult.SignInRejected
            MISSING_PARAMETER, DATA_NOT_FOUND -> SendResult.Rejected
            else -> SendResult.Refused
        }

        ServerCheck.NotSubsonic -> SendResult.Refused
        else -> SendResult.Unreachable
    }
}

/**
 * [ScrobblerSettings] of the OpenSubsonic server the active profile uses. It has no sign in of its
 * own: the account is the server's, so a play only goes to the address and user it waited for.
 */
class OpenSubsonicScrobblerSettings(private val profiles: ProfileManager) : ScrobblerSettings {

    override val signedIn: Flow<Pair<String, String>?>
        get() = combine(
            profiles.activeId,
            Preferences.OPEN_SUBSONIC_URL.state,
            Preferences.OPEN_SUBSONIC_AUTH.state,
            Secrets.OPEN_SUBSONIC_USERNAME.state,
            Secrets.OPEN_SUBSONIC_API_KEY.state,
        ) { profile, url, auth, username, apiKey ->
            val user = userOf(url, auth, username, apiKey)
            if (profile == null || user == null) null else profile to user
        }.distinctUntilChanged()

    override suspend fun isEnabled(): Boolean {
        Preferences.awaitLoaded()
        return Preferences.OPEN_SUBSONIC_ENABLED.value
                && Preferences.OPEN_SUBSONIC_REPORT_PLAYS.value
    }

    override suspend fun allows(origin: Origin): Boolean =
        origin == Origin.OPEN_SUBSONIC && isEnabled()

    override suspend fun profileId(): String = profiles.activeId.filterNotNull().first()

    override suspend fun account(): ScrobblerAccount? {
        val profile = profileId()
        val url = Preferences.OPEN_SUBSONIC_URL.value
        val auth = Preferences.OPEN_SUBSONIC_AUTH.value
        val username = Secrets.OPEN_SUBSONIC_USERNAME.current()
        val apiKey = Secrets.OPEN_SUBSONIC_API_KEY.current()
        val secret = when (auth) {
            OpenSubsonicAuth.PASSWORD -> Secrets.OPEN_SUBSONIC_PASSWORD.current()
            OpenSubsonicAuth.API_KEY -> apiKey
        }
        // Switched meanwhile, the values may belong to different profiles
        if (profile != profiles.activeId.value || secret.isEmpty()) return null
        val user = userOf(url, auth, username, apiKey) ?: return null
        // Changes with any of the credentials, so a refused sign in is tried again after a change
        return ScrobblerAccount(profile, user, token = "$user\n$secret".hashed())
    }

    /** Nothing to do, the OpenSubsonic settings hold the sign in. */
    override suspend fun signIn(user: String, token: String) = Unit

    override suspend fun signOut() = Unit

    /**
     * Names the account of the server at [url] without a secret, `null` while one of them is
     * missing. With an API key the server alone knows the user's name, the key stands for it.
     */
    private fun userOf(
        url: String,
        auth: OpenSubsonicAuth,
        username: String,
        apiKey: String,
    ): String? {
        val server = url.trim().trimEnd('/').ifEmpty { return null }
        val name = when (auth) {
            OpenSubsonicAuth.PASSWORD -> username
            OpenSubsonicAuth.API_KEY -> apiKey.takeIf { it.isNotEmpty() }?.hashed().orEmpty()
        }
        return if (name.isEmpty()) null else "$server $name"
    }

    private fun String.hashed(): String = encodeUtf8().sha256().hex()
}
