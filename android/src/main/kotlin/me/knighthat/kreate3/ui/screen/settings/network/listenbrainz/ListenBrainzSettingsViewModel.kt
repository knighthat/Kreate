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

package me.knighthat.kreate3.ui.screen.settings.network.listenbrainz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import me.knighthat.kreate3.listenbrainz.TokenCheck
import me.knighthat.kreate3.scrobble.ListenBrainz

/** How far a sign in with a typed token is. */
sealed interface SignInState {

    data object Idle : SignInState

    data object Checking : SignInState

    data object Done : SignInState

    /** @property check what ListenBrainz said instead of who it is */
    data class Failed(val check: TokenCheck) : SignInState
}

/**
 * The ListenBrainz page: signing in and out, and the listens waiting to be sent.
 */
class ListenBrainzSettingsViewModel(
    private val listenBrainz: ListenBrainz,
) : ViewModel() {

    private val scrobbler = listenBrainz.scrobbler

    private val _signIn = MutableStateFlow<SignInState>(SignInState.Idle)
    private var signingIn: Job? = null

    val signIn: StateFlow<SignInState> = _signIn.asStateFlow()

    /** Who is signed in, `null` for nobody. */
    val user: StateFlow<String?> =
        scrobbler.user.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** How many listens are waiting to be sent. */
    val waiting: StateFlow<Int> =
        scrobbler.waiting.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), 0)

    val rejectedToken: StateFlow<String?> = scrobbler.rejectedToken

    val sending: StateFlow<Boolean> = scrobbler.sending

    fun signIn(token: String) {
        if (signingIn?.isActive == true) return
        _signIn.value = SignInState.Checking
        signingIn = viewModelScope.launch {
            val check = listenBrainz.signIn(token)
            _signIn.value =
                if (check is TokenCheck.Valid)
                    SignInState.Done
                else
                    SignInState.Failed(check)
        }
    }

    /** Back to [SignInState.Idle], like when the dialog closes or the typed token changes. */
    fun resetSignIn() {
        signingIn?.cancel()
        _signIn.value = SignInState.Idle
    }

    fun signOut() {
        viewModelScope.launch { scrobbler.signOut() }
    }

    /** Sends the waiting listens now, the scrobbler says why when it can't. */
    fun send() {
        viewModelScope.launch { scrobbler.sendNow() }
    }
}
