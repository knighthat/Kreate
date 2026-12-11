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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_sign_in
import me.knighthat.kreate3.composeapp.resources.dialog_body_sign_in_to_listenbrainz
import me.knighthat.kreate3.composeapp.resources.error_invalid_token
import me.knighthat.kreate3.composeapp.resources.setting_description_token_rejected
import me.knighthat.kreate3.composeapp.resources.setting_title_sign_in
import me.knighthat.kreate3.composeapp.resources.sign_in_to
import me.knighthat.kreate3.composeapp.resources.status_token_rejected
import me.knighthat.kreate3.composeapp.resources.status_unreachable
import me.knighthat.kreate3.listenbrainz.TokenCheck
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.scrobble.ListenBrainz
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.network.ScrobblerSettingsContent
import me.knighthat.kreate3.ui.screen.settings.network.ScrobblerSignOutDialog
import me.knighthat.kreate3.ui.screen.settings.network.reportingJellyfin
import me.knighthat.kreate3.ui.screen.settings.network.reportingServer
import me.knighthat.kreate3.ui.screen.settings.network.scrobblerSummary
import me.knighthat.kreate3.ui.screen.settings.rememberSyncedTextFieldState
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/** What the row of Network settings that opens the ListenBrainz page says. */
@Composable
fun listenBrainzSummary(listenBrainz: ListenBrainz = koinInject()): String {
    val enabled by Preferences.LISTENBRAINZ_ENABLED.collectAsStateWithLifecycle()
    val name by Secrets.LISTENBRAINZ_USER.collectAsStateWithLifecycle()
    val token by Secrets.LISTENBRAINZ_TOKEN.collectAsStateWithLifecycle()
    val rejected by listenBrainz.scrobbler.rejectedToken.collectFlowAsState()

    return if (enabled && name.isNotEmpty() && token == rejected)
        stringResource(Res.string.status_token_rejected)
    else
        scrobblerSummary(enabled, name)
}

/**
 * Sending listens to ListenBrainz: the switch, the account of the active profile and which sources
 * are sent.
 */
@Composable
fun ListenBrainzSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ListenBrainzSettingsViewModel = koinViewModel(),
) {
    val enabled by Preferences.LISTENBRAINZ_ENABLED.collectAsStateWithLifecycle()
    val youTube by Preferences.LISTENBRAINZ_YOUTUBE.collectAsStateWithLifecycle()
    val openSubsonic by Preferences.LISTENBRAINZ_OPEN_SUBSONIC.collectAsStateWithLifecycle()
    val jellyfin by Preferences.LISTENBRAINZ_JELLYFIN.collectAsStateWithLifecycle()
    val local by Preferences.LISTENBRAINZ_LOCAL.collectAsStateWithLifecycle()
    val token by Secrets.LISTENBRAINZ_TOKEN.collectAsStateWithLifecycle()
    val user by viewModel.user.collectFlowAsState()
    val rejected by viewModel.rejectedToken.collectFlowAsState()
    val waiting by viewModel.waiting.collectFlowAsState()
    val sending by viewModel.sending.collectFlowAsState()
    val signIn by viewModel.signIn.collectFlowAsState()

    ListenBrainzSettingsContent(
        enabled = enabled,
        user = user,
        tokenRejected = user != null && token == rejected,
        waiting = waiting,
        sending = sending,
        youTube = youTube,
        openSubsonic = openSubsonic,
        reportingServer = reportingServer(),
        jellyfin = jellyfin,
        reportingJellyfin = reportingJellyfin(),
        local = local,
        signIn = signIn,
        onSignIn = viewModel::signIn,
        onResetSignIn = viewModel::resetSignIn,
        onSignOut = viewModel::signOut,
        onSend = viewModel::send,
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * @param user who is signed in, `null` for nobody
 * @param tokenRejected whether the server refused the saved token
 * @param waiting how many listens haven't been sent
 */
@Composable
private fun ListenBrainzSettingsContent(
    enabled: Boolean,
    user: String?,
    tokenRejected: Boolean,
    waiting: Int,
    sending: Boolean,
    youTube: Boolean,
    openSubsonic: Boolean,
    reportingServer: String?,
    jellyfin: Boolean,
    reportingJellyfin: Boolean,
    local: Boolean,
    signIn: SignInState,
    onSignIn: (String) -> Unit,
    onResetSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSend: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val service = stringResource(R.string.listenbrainz)
    var askToken by rememberSaveable { mutableStateOf(false) }
    var askSignOut by remember { mutableStateOf(false) }

    ScrobblerSettingsContent(
        service = service,
        enabled = enabled,
        onEnabledChange = { Preferences.LISTENBRAINZ_ENABLED.update(it) },
        waiting = waiting,
        sending = sending,
        onSend = onSend,
        youTube = youTube,
        onYouTubeChange = { Preferences.LISTENBRAINZ_YOUTUBE.update(it) },
        openSubsonic = openSubsonic,
        onOpenSubsonicChange = { Preferences.LISTENBRAINZ_OPEN_SUBSONIC.update(it) },
        reportingServer = reportingServer,
        jellyfin = jellyfin,
        onJellyfinChange = { Preferences.LISTENBRAINZ_JELLYFIN.update(it) },
        reportingJellyfin = reportingJellyfin,
        local = local,
        onLocalChange = { Preferences.LISTENBRAINZ_LOCAL.update(it) },
        onBack = onBack,
        modifier = modifier,
    ) {
        if (user == null)
            SettingsItem(
                title = stringResource(Res.string.setting_title_sign_in),
                summary = stringResource(
                    R.string.setting_description_sign_in_listenbrainz,
                    service
                ),
                onClick = { askToken = true },
            )
        else
            SettingsItem(
                title = user,
                summary = stringResource(R.string.setting_description_tap_to_sign_out),
                onClick = { askSignOut = true },
            )
        if (tokenRejected)
            SettingsItem(
                title = stringResource(Res.string.status_token_rejected),
                summary = stringResource(Res.string.setting_description_token_rejected),
                onClick = { askToken = true },
            )
    }

    if (askToken) {
        val close = {
            askToken = false
            onResetSignIn()
        }
        LaunchedEffect(signIn) {
            if (signIn == SignInState.Done) close()
        }
        TokenDialog(
            service = service,
            state = signIn,
            onTyped = onResetSignIn,
            onSignIn = onSignIn,
            onDismiss = close,
        )
    }

    if (askSignOut)
        ScrobblerSignOutDialog(
            service = service,
            onSignOut = onSignOut,
            onDismiss = { askSignOut = false },
        )
}

/**
 * Asks for the user token and shows why it didn't sign in.
 *
 * @param onTyped called when the text changes, the failure shown no longer applies
 */
@Composable
private fun TokenDialog(
    service: String,
    state: SignInState,
    onTyped: () -> Unit,
    onSignIn: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Not saved with the screen's state, it is a credential
    var token by remember { mutableStateOf("") }
    val error = (state as? SignInState.Failed)?.let {
        when (it.check) {
            TokenCheck.Invalid -> stringResource(Res.string.error_invalid_token)
            TokenCheck.Unreachable -> stringResource(Res.string.status_unreachable, service)

            is TokenCheck.Refused -> stringResource(
                R.string.setting_description_sign_in_status_refused,
                service,
                it.check.status
            )

            is TokenCheck.Valid -> null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.sign_in_to, service)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.dialog_body_sign_in_to_listenbrainz, service))
                OutlinedSecureTextField(
                    state = rememberSyncedTextFieldState(token) {
                        if (it != token) {
                            token = it
                            onTyped()
                        }
                    },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    textObfuscationMode = TextObfuscationMode.Hidden,
                )
            }
        },
        confirmButton = {
            if (state == SignInState.Checking)
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            else
                TextButton(enabled = token.isNotBlank(), onClick = { onSignIn(token) }) {
                    Text(stringResource(Res.string.action_sign_in))
                }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )
}

@ScreenPreviews
@Composable
private fun ListenBrainzSettingsPreview() = PreviewTheme {
    ListenBrainzSettingsContent(
        enabled = true,
        user = "neoncoast",
        tokenRejected = false,
        waiting = 3,
        sending = false,
        youTube = true,
        openSubsonic = false,
        reportingServer = "Navidrome",
        jellyfin = false,
        reportingJellyfin = false,
        local = true,
        signIn = SignInState.Idle,
        onSignIn = {},
        onResetSignIn = {},
        onSignOut = {},
        onSend = {},
        onBack = {},
    )
}
