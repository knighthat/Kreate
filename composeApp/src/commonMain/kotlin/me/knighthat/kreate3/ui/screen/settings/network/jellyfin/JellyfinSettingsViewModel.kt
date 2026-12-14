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

package me.knighthat.kreate3.ui.screen.settings.network.jellyfin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.provider.jellyfin.JellyfinException
import me.knighthat.kreate3.provider.jellyfin.JellyfinLibrary
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.CheckState
import me.knighthat.kreate3.provider.opensubsonic.SelfSignedCertificate
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import kotlin.time.Duration.Companion.seconds

/**
 * The Jellyfin server's settings pages: the check of the server, the sign in and what is trusted.
 * The check starts over when the settings, the proxy too, or the sign in change.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class JellyfinSettingsViewModel(
    private val provider: JellyfinProvider,
    private val library: JellyfinLibrary,
) : ViewModel() {

    private val attempt = MutableStateFlow(0)
    private val _signingIn = MutableStateFlow(false)
    private val _signInFailure = MutableStateFlow<ServerCheck?>(null)

    /** Whether a server answers at the address and takes the sign in. */
    val server: StateFlow<CheckState> = combine(
        combine(
            Preferences.JELLYFIN_ENABLED.state,
            Preferences.JELLYFIN_URL.state,
            Secrets.JELLYFIN_TOKEN.state,
            Preferences.JELLYFIN_ALLOW_SELF_SIGNED.state,
            Preferences.JELLYFIN_CERTIFICATE_SHA256.state,
        ) { enabled, url, _, _, _ -> enabled && url.isNotBlank() },
        combine(
            Preferences.JELLYFIN_PROXY_ENABLED.state,
            Secrets.JELLYFIN_PROXY_TYPE.state,
            Secrets.JELLYFIN_PROXY_HOST.state,
            Secrets.JELLYFIN_PROXY_PORT.state,
        ) { enabled, type, host, port -> listOf(enabled, type, host, port) },
        attempt,
    ) { ready, proxy, tries -> Triple(ready, proxy, tries) }
        .transformLatest { (ready, _, _) ->
            if (!ready) {
                emit(CheckState.Idle)
            } else {
                emit(CheckState.Checking)
                emit(CheckState.Done(provider.check()))
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5.seconds), CheckState.Idle)

    val signingIn: StateFlow<Boolean> = _signingIn.asStateFlow()

    /** Why the last sign in didn't work, `null` when it did or none was tried. */
    val signInFailure: StateFlow<ServerCheck?> = _signInFailure.asStateFlow()

    fun retry() = attempt.update { it + 1 }

    /**
     * Syncs the favorite songs from now on, right away, or stops when [on] is `false`. Turning
     * them off only stops the syncing.
     */
    fun setSongSync(on: Boolean) {
        Preferences.JELLYFIN_SYNC_SONGS.update(on)
        if (on) library.refreshNow()
    }

    /**
     * Signs in at [url] and keeps the token, never the password. A token of another address is
     * forgotten before anything is sent to the new one.
     *
     * @param onSignedIn runs on the main thread once signed in
     */
    fun signIn(url: String, username: String, password: String, onSignedIn: () -> Unit) {
        if (_signingIn.value) return
        _signingIn.value = true
        _signInFailure.value = null

        viewModelScope.launch {
            try {
                if (url != Preferences.JELLYFIN_URL.value) {
                    signOut()
                    provider.forgetCertificate()
                    Preferences.JELLYFIN_URL.update(url)
                }
                val session = provider.signIn(username, password) ?: return@launch
                Secrets.JELLYFIN_USERNAME.update(username)
                Secrets.JELLYFIN_USER_ID.update(session.userId)
                Secrets.JELLYFIN_TOKEN.update(session.token)
                onSignedIn()
            } catch (e: JellyfinException) {
                _signInFailure.value = provider.checkOf(e)
            } finally {
                _signingIn.value = false
            }
        }
    }

    /** Forgets the sign in, the address stays. */
    fun signOut() {
        Secrets.JELLYFIN_USERNAME.clear()
        Secrets.JELLYFIN_USER_ID.clear()
        Secrets.JELLYFIN_TOKEN.clear()
    }

    fun trust(change: ServerCheck.CertificateChanged) {
        provider.trust(change)
        _signInFailure.value = null
        retry()
    }

    fun trust(certificate: SelfSignedCertificate) {
        provider.trust(certificate)
        _signInFailure.value = null
        retry()
    }

    /** Allows self-signed certificates, or stops allowing them and forgets the trusted one. */
    fun setAllowSelfSigned(on: Boolean) {
        if (!on) provider.forgetCertificate()
        Preferences.JELLYFIN_ALLOW_SELF_SIGNED.update(on)
    }

    fun forgetCertificate() {
        provider.forgetCertificate()
        retry()
    }
}
