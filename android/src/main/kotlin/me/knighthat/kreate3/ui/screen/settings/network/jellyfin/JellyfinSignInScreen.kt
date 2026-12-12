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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_sign_in
import me.knighthat.kreate3.composeapp.resources.action_sign_out
import me.knighthat.kreate3.composeapp.resources.action_update
import me.knighthat.kreate3.composeapp.resources.dialog_body_sign_out_of_jellyfin
import me.knighthat.kreate3.composeapp.resources.dialog_title_sign_out
import me.knighthat.kreate3.composeapp.resources.screen_title_sign_in
import me.knighthat.kreate3.composeapp.resources.setting_description_server_url_host
import me.knighthat.kreate3.composeapp.resources.setting_description_server_url_scheme
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_untrusted_certificate
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_wrong_credentials
import me.knighthat.kreate3.composeapp.resources.setting_title_password
import me.knighthat.kreate3.composeapp.resources.setting_title_server_address
import me.knighthat.kreate3.composeapp.resources.setting_title_username
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SecureScreen
import me.knighthat.kreate3.ui.screen.detail.DetailScaffold
import me.knighthat.kreate3.ui.screen.settings.CredentialField
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.SelfSignedCertificateDialog
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/**
 * The address of the Jellyfin server and the account on it. Sign in asks the server for a token
 * and keeps that, never the password. Sign out forgets it once confirmed, the address stays.
 */
@Composable
fun JellyfinSignInScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: JellyfinSettingsViewModel = koinViewModel(),
) {
    val url by Preferences.JELLYFIN_URL.collectAsStateWithLifecycle()
    val allowSelfSigned by Preferences.JELLYFIN_ALLOW_SELF_SIGNED.collectAsStateWithLifecycle()
    val username by Secrets.JELLYFIN_USERNAME.collectAsStateWithLifecycle()
    val signingIn by viewModel.signingIn.collectFlowAsState()
    val failure by viewModel.signInFailure.collectFlowAsState()

    // A self-signed certificate met while signing in is asked about right here
    var denied by rememberSaveable { mutableStateOf<String?>(null) }
    val offered = (failure as? ServerCheck.UntrustedCertificate)?.selfSigned
        ?.takeIf { allowSelfSigned && it.fingerprint != denied }
    if (offered != null)
        SelfSignedCertificateDialog(
            certificate = offered,
            onAccept = { viewModel.trust(offered) },
            onDeny = { denied = offered.fingerprint },
        )

    JellyfinSignInContent(
        url = url,
        username = username,
        signingIn = signingIn,
        failure = failure?.signInMessage(),
        onSignIn = { address, user, password -> viewModel.signIn(address, user, password, onBack) },
        onSignOut = {
            viewModel.signOut()
            onBack()
        },
        onBack = onBack,
        modifier = modifier,
    )
}

/** What a failed sign in says: wrong credentials, an untrusted certificate or the server's state. */
@Composable
internal fun ServerCheck.signInMessage(): String? = when {
    this is ServerCheck.Rejected && code == 401 ->
        stringResource(Res.string.setting_description_sign_in_status_wrong_credentials)

    // The server's row says "below", the switch isn't on this screen
    this is ServerCheck.UntrustedCertificate -> stringResource(
        Res.string.setting_description_sign_in_status_untrusted_certificate,
        stringResource(Res.string.source_jellyfin),
    )

    else -> jellyfinSummary()
}

/**
 * @param failure why the last try didn't work
 * @param onSignIn the address (trimmed, no trailing `/`), username (trimmed) and password
 */
@Composable
internal fun JellyfinSignInContent(
    url: String,
    username: String,
    signingIn: Boolean,
    failure: String?,
    onSignIn: (String, String, String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SecureScreen()

    // `null` while untouched, the saved value shows: secrets are empty until their file is read
    var typedUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var typedUsername by rememberSaveable { mutableStateOf<String?>(null) }
    var password by rememberSaveable { mutableStateOf("") }
    var askSignOut by remember { mutableStateOf(false) }

    val shownUrl = typedUrl ?: url
    val cleanUrl = shownUrl.trim().trimEnd('/')
    val urlError = serverUrlValidator()(cleanUrl)
    val shownUsername = typedUsername ?: username
    // The server allows accounts without a password
    val canSignIn = !signingIn && cleanUrl.isNotEmpty() && urlError == null &&
            shownUsername.isNotBlank()
    val signedIn = username.isNotEmpty()

    if (askSignOut)
        KreateDialog(
            onDismissRequest = { askSignOut = false },
            title = {
                Text(
                    stringResource(
                        Res.string.dialog_title_sign_out,
                        stringResource(Res.string.source_jellyfin),
                    )
                )
            },
            text = { Text(stringResource(Res.string.dialog_body_sign_out_of_jellyfin)) },
            confirmButton = {
                TextButton(onClick = {
                    askSignOut = false
                    onSignOut()
                }) { Text(stringResource(Res.string.action_sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { askSignOut = false }) {
                    Text(stringResource(Res.string.action_cancel))
                }
            },
        )

    DetailScaffold(
        title = stringResource(Res.string.screen_title_sign_in),
        onBack = onBack,
        modifier = modifier,
        actions = {
            TextButton(onClick = { askSignOut = true }, enabled = signedIn) {
                Text(stringResource(Res.string.action_sign_out))
            }
            TextButton(
                onClick = {
                    // A new address forgets the saved username before the server answers
                    typedUsername = shownUsername
                    onSignIn(cleanUrl, shownUsername.trim(), password)
                },
                enabled = canSignIn,
            ) {
                Text(
                    stringResource(
                        if (signedIn)
                            Res.string.action_update
                        else
                            Res.string.action_sign_in
                    )
                )
            }
        },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            CredentialField(
                label = stringResource(Res.string.setting_title_server_address),
                value = shownUrl,
                onValueChange = { typedUrl = it },
                hidden = false,
                imeAction = ImeAction.Next,
                placeholder = "https://media.example.com",
                keyboardType = KeyboardType.Uri,
                error = urlError,
            )
            CredentialField(
                label = stringResource(Res.string.setting_title_username),
                value = shownUsername,
                onValueChange = { typedUsername = it },
                hidden = false,
                imeAction = ImeAction.Next,
            )
            CredentialField(
                label = stringResource(Res.string.setting_title_password),
                value = password,
                onValueChange = { password = it },
                hidden = true,
                imeAction = ImeAction.Done,
            )
            if (signingIn)
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            else if (failure != null)
                Text(
                    text = failure,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
        }
    }
}

@ScreenPreviews
@Composable
private fun JellyfinSignInPreview() = PreviewTheme {
    JellyfinSignInContent(
        url = "https://media.example.com",
        username = "neon",
        signingIn = false,
        failure = null,
        onSignIn = { _, _, _ -> },
        onSignOut = {},
        onBack = {},
    )
}

/**
 * Only an address starting with `http://` or `https://` and naming a host is accepted.
 * An empty one is, signing in needs one anyway.
 *
 * @return a check that gives the reason the address is not acceptable, `null` when it is
 */
@Composable
private fun serverUrlValidator(): (String) -> String? {
    val scheme = stringResource(Res.string.setting_description_server_url_scheme)
    val host = stringResource(Res.string.setting_description_server_url_host)
    return { url ->
        when {
            url.isEmpty() -> null
            !url.startsWith("https://") && !url.startsWith("http://") -> scheme
            url.substringAfter("://").isBlank() -> host
            else -> null
        }
    }
}
