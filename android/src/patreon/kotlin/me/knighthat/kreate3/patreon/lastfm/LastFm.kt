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


package me.knighthat.kreate3.patreon.lastfm

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.knighthat.kreate3.AppLanguage
import me.knighthat.kreate3.R
import me.knighthat.kreate3.lastfm.LastFmClient
import me.knighthat.kreate3.lastfm.SessionResult
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.scrobble.QueuedScrobbler

private const val TAG = "LastFm"

/**
 * Where Last.fm sends the browser once the user let the app in, in the manifest's
 * `LastFmCallbackActivity` too.
 */
const val LASTFM_REDIRECT = "kreate3://lastfm/callback"

/**
 * Scrobbling to Last.fm through [scrobbler], and signing the active profile in to it.
 *
 * A sign in opens Last.fm's page ([start]); Last.fm answers at [LASTFM_REDIRECT] with a token,
 * which `LastFmCallbackActivity` hands to [finish]. An answer is only taken while a sign in of
 * this run waits for one, so a link from elsewhere can't sign the user in to another account.
 */
class LastFm(
    private val context: Context,
    private val client: LastFmClient,
    val scrobbler: QueuedScrobbler,
    private val notifier: Notifier,
    private val scope: CoroutineScope,
) {

    private val _signingIn = MutableStateFlow(false)

    // Whether Last.fm answered the sign in started last, see abandon
    @Volatile
    private var answered = false

    /** Whether a sign in waits for Last.fm. */
    val signingIn: StateFlow<Boolean> = _signingIn.asStateFlow()

    /** Starts a sign in, the returned address is Last.fm's page to open. */
    fun start(): String {
        answered = false
        _signingIn.value = true
        Logger.i(tag = TAG) { "Signing in to Last.fm" }
        return client.authorizeUrl(LASTFM_REDIRECT)
    }

    /**
     * Forgets the sign in [start] began when Last.fm never answered it, for when the app is back
     * on screen: the user left its page another way.
     */
    fun abandon() {
        if (!answered) _signingIn.value = false
    }

    /** Takes Last.fm's answer at the redirect, [uri], and finishes the sign in it answers. */
    fun finish(uri: Uri) {
        val waiting = _signingIn.value && !answered
        answered = true
        val token = uri.getQueryParameter("token")
        when {
            !waiting -> {
                Logger.w(tag = TAG) { "An answer from Last.fm to no sign in" }
                tell(R.string.error_sign_in_again)
            }

            token.isNullOrEmpty() -> {
                Logger.i(tag = TAG) { "Last.fm gave no token" }
                _signingIn.value = false
            }

            else -> scope.launch {
                try {
                    when (val result = client.session(token)) {
                        is SessionResult.Signed -> scrobbler.signIn(result.userName, result.key)
                        SessionResult.Unreachable -> tell(R.string.error_sign_in_failed)
                        is SessionResult.Refused -> {
                            Logger.w(tag = TAG) { "Last.fm refused the sign in: ${result.code}" }
                            tell(R.string.error_sign_in_failed)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Logger.w(e, TAG) { "Couldn't finish signing in to Last.fm" }
                    tell(R.string.error_sign_in_failed)
                } finally {
                    _signingIn.value = false
                }
            }
        }
    }

    /** Signs the active profile out, the listens waiting for it are dropped. */
    fun signOut() {
        scope.launch { scrobbler.signOut() }
    }

    /** Sends the waiting listens now, the scrobbler says why when it can't. */
    fun send() {
        scope.launch { scrobbler.sendNow() }
    }

    /** Posts [text], which takes the service's name. */
    private fun tell(@StringRes text: Int) {
        scope.launch {
            // The app may still be coming back from the browser, the message would be lost
            notifier.awaitScreen()
            val resources = AppLanguage.wrap(context).resources
            notifier.post(resources.getString(text, resources.getString(R.string.lastfm)))
        }
    }
}
