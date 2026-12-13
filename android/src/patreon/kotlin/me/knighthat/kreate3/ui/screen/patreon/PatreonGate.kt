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

package me.knighthat.kreate3.ui.screen.patreon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import me.knighthat.kreate3.BuildConfig
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_check_again
import me.knighthat.kreate3.composeapp.resources.action_sign_in
import me.knighthat.kreate3.composeapp.resources.action_sign_out
import me.knighthat.kreate3.composeapp.resources.app_name
import me.knighthat.kreate3.composeapp.resources.status_waiting_for_sign_in_page
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.patreon.PatreonAccount
import me.knighthat.kreate3.patreon.PatreonAccountState
import me.knighthat.kreate3.patreon.PatreonSession
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.ShowMessages
import me.knighthat.kreate3.ui.navigation.AppGate
import me.knighthat.kreate3.ui.theme.KreateTheme
import org.jetbrains.compose.resources.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/**
 * Puts the Patreon sign in in front of the app: the app opens only while a Patreon account whose
 * token has [me.knighthat.kreate3.api.PatreonFeature.APP] (the Voter tier and above, or a
 * whitelisted account) is signed in ([me.knighthat.kreate3.patreon.PatreonMember.canUseApp]).
 * Signed out, signed in with a lower pledge or after the pledge ended (the next refresh shows it),
 * the app is replaced by [PatreonGateContent]. This only adjusts the UI: the API still decides
 * what the token allows.
 */
class PatreonGate(
    private val session: PatreonSession,
    private val account: PatreonAccount,
    private val notifier: Notifier,
) : AppGate {

    @Composable
    override fun Gate(content: @Composable () -> Unit) {
        // The secrets are read from disk: until then nobody is known to be signed out
        val loaded by produceState(false) {
            Secrets.PATREON_TOKEN.current()
            value = true
        }
        val member by session.member.collectFlowAsState()

        when {
            !loaded -> Unit

            member?.canUseApp == true -> {
                // A pledge that ended shows with the next token
                LaunchedEffect(account) { account.renewIfDue() }
                content()
            }

            else -> {
                val state by account.state.collectFlowAsState()
                val checking by account.checking.collectFlowAsState()
                val openLink = rememberOpenLink()
                val snackbar = remember { SnackbarHostState() }

                // Back from the login page without an answer, the user left it
                LifecycleResumeEffect(account) {
                    account.abandon()
                    onPauseOrDispose {}
                }
                // The app's own screen isn't there to show what the sign in has to say
                ShowMessages(notifier, snackbar)

                // The app's theme isn't there yet, so the system's decides
                KreateTheme(
                    themeMode = ThemeMode.AUTOMATIC,
                    contrastLevel = ContrastLevel.NORMAL,
                    colorSeed = Color.Unspecified,
                ) {
                    PatreonGateContent(
                        state = state,
                        checking = checking,
                        snackbar = snackbar,
                        onSignIn = { account.start()?.let(openLink) },
                        onCheckAgain = account::checkMembership,
                        // The patreon build's homepage is its Patreon page, with the tiers
                        onUpgrade = { openLink(BuildConfig.HOMEPAGE_URL) },
                        onOtherVersions = { openLink(OTHER_VERSIONS_URL) },
                        onSignOut = account::signOut,
                    )
                }
            }
        }
    }
}

// The download page, with the builds that need no pledge
private const val OTHER_VERSIONS_URL = "https://kreate.knighthat.me/download"

/** Opens [uri] in a browser, nothing when none is installed. */
@Composable
private fun rememberOpenLink(): (String) -> Unit {
    val uriHandler = LocalUriHandler.current
    return remember(uriHandler) {
        { uri ->
            try {
                uriHandler.openUri(uri)
            } catch (_: IllegalArgumentException) {
                // No app can open it, like an emulator without a browser
            }
        }
    }
}

/**
 * What stands in for the app: why it can't open and what to do about it.
 *
 * @param checking whether the membership is being asked again
 * @param onUpgrade opens the Patreon page with the tiers, offered once signed in
 * @param onOtherVersions opens the releases page, offered while signed out
 */
@Composable
private fun PatreonGateContent(
    state: PatreonAccountState,
    checking: Boolean,
    snackbar: SnackbarHostState,
    onSignIn: () -> Unit,
    onCheckAgain: () -> Unit,
    onUpgrade: () -> Unit,
    onOtherVersions: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val patreon = stringResource(R.string.patreon)
    val signedIn = state is PatreonAccountState.SignedIn

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(Res.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (signedIn)
                    stringResource(R.string.status_patreon_tier_too_low, patreon)
                else
                    stringResource(
                        R.string.status_patreon_sign_in_required,
                        patreon,
                        stringResource(Res.string.app_name),
                    ),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))

            if (signedIn) {
                Button(onClick = onCheckAgain, enabled = !checking) {
                    if (checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    Text(stringResource(Res.string.action_check_again))
                }
            } else {
                // Again while waiting, in case the page was closed
                Button(onClick = onSignIn) { Text(stringResource(Res.string.action_sign_in)) }
                if (state == PatreonAccountState.SigningIn) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(Res.string.status_waiting_for_sign_in_page),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            if (signedIn) {
                OutlinedButton(onClick = onUpgrade) {
                    Text(stringResource(R.string.action_upgrade))
                }
                TextButton(onClick = onSignOut) {
                    Text(stringResource(Res.string.action_sign_out))
                }
            } else {
                OutlinedButton(onClick = onOtherVersions) {
                    Text(stringResource(R.string.action_download_other_versions))
                }
            }
        }
    }
}

@ScreenPreviews
@Composable
private fun PatreonGateSignedOutPreview() = PreviewTheme {
    PatreonGateContent(
        state = PatreonAccountState.SignedOut,
        checking = false,
        snackbar = remember { SnackbarHostState() },
        onSignIn = {},
        onCheckAgain = {},
        onUpgrade = {},
        onOtherVersions = {},
        onSignOut = {},
    )
}

@ScreenPreviews
@Composable
private fun PatreonGateTooLowPreview() = PreviewTheme {
    PatreonGateContent(
        state = PatreonAccountState.SignedIn(null),
        checking = false,
        snackbar = remember { SnackbarHostState() },
        onSignIn = {},
        onCheckAgain = {},
        onUpgrade = {},
        onOtherVersions = {},
        onSignOut = {},
    )
}
