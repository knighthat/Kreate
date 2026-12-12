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


package me.knighthat.kreate3.ui.screen.settings.network.lastfm

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_lastfm
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_sign_in_again
import me.knighthat.kreate3.composeapp.resources.setting_title_sign_in
import me.knighthat.kreate3.composeapp.resources.status_waiting_for_sign_in_page
import me.knighthat.kreate3.patreon.lastfm.LastFm
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.rememberOpenLink
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.network.ScrobblerSettingsContent
import me.knighthat.kreate3.ui.screen.settings.network.ScrobblerSignOutDialog
import me.knighthat.kreate3.ui.screen.settings.network.reportingJellyfin
import me.knighthat.kreate3.ui.screen.settings.network.reportingServer
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/**
 * Scrobbling to Last.fm: the switch, the account of the active profile and which sources are
 * sent.
 */
@Composable
fun LastFmSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    lastFm: LastFm = koinInject(),
) {
    val enabled by Preferences.LASTFM_ENABLED.collectAsStateWithLifecycle()
    val youTube by Preferences.LASTFM_YOUTUBE.collectAsStateWithLifecycle()
    val openSubsonic by Preferences.LASTFM_OPEN_SUBSONIC.collectAsStateWithLifecycle()
    val jellyfin by Preferences.LASTFM_JELLYFIN.collectAsStateWithLifecycle()
    val local by Preferences.LASTFM_LOCAL.collectAsStateWithLifecycle()
    val user by Secrets.LASTFM_USER.collectAsStateWithLifecycle()
    val key by Secrets.LASTFM_SESSION_KEY.collectAsStateWithLifecycle()
    val rejected by lastFm.scrobbler.rejectedToken.collectFlowAsState()
    val signingIn by lastFm.signingIn.collectFlowAsState()
    val waitingListens = remember(lastFm) { lastFm.scrobbler.waiting }
    val waiting by waitingListens.collectFlowAsState(0)
    val sending by lastFm.scrobbler.sending.collectFlowAsState()
    val openLink = rememberOpenLink()

    // Back from Last.fm's page without an answer, the user left it
    LifecycleResumeEffect(lastFm) {
        lastFm.abandon()
        onPauseOrDispose {}
    }

    LastFmSettingsContent(
        enabled = enabled,
        user = user.ifEmpty { null },
        signInRejected = user.isNotEmpty() && key == rejected,
        signingIn = signingIn,
        waiting = waiting,
        sending = sending,
        youTube = youTube,
        openSubsonic = openSubsonic,
        reportingServer = reportingServer(),
        jellyfin = jellyfin,
        reportingJellyfin = reportingJellyfin(),
        local = local,
        onSignIn = { openLink(lastFm.start()) },
        onSignOut = lastFm::signOut,
        onSend = lastFm::send,
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * @param user who is signed in, `null` for nobody
 * @param signInRejected whether Last.fm refused the saved sign in
 * @param signingIn whether a sign in waits for Last.fm's page
 * @param waiting how many listens haven't been sent
 */
@Composable
private fun LastFmSettingsContent(
    enabled: Boolean,
    user: String?,
    signInRejected: Boolean,
    signingIn: Boolean,
    waiting: Int,
    sending: Boolean,
    youTube: Boolean,
    openSubsonic: Boolean,
    reportingServer: String?,
    jellyfin: Boolean,
    reportingJellyfin: Boolean,
    local: Boolean,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSend: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val service = stringResource(R.string.lastfm)
    var askSignOut by remember { mutableStateOf(false) }

    ScrobblerSettingsContent(
        service = service,
        enabled = enabled,
        onEnabledChange = { Preferences.LASTFM_ENABLED.update(it) },
        waiting = waiting,
        sending = sending,
        onSend = onSend,
        youTube = youTube,
        onYouTubeChange = { Preferences.LASTFM_YOUTUBE.update(it) },
        openSubsonic = openSubsonic,
        onOpenSubsonicChange = { Preferences.LASTFM_OPEN_SUBSONIC.update(it) },
        reportingServer = reportingServer,
        jellyfin = jellyfin,
        onJellyfinChange = { Preferences.LASTFM_JELLYFIN.update(it) },
        reportingJellyfin = reportingJellyfin,
        local = local,
        onLocalChange = { Preferences.LASTFM_LOCAL.update(it) },
        onBack = onBack,
        modifier = modifier,
    ) {
        when {
            // Again while waiting, in case the page was closed
            signingIn || user == null -> SettingsItem(
                title = stringResource(Res.string.setting_title_sign_in),
                summary = if (signingIn)
                    stringResource(Res.string.status_waiting_for_sign_in_page)
                else
                    stringResource(Res.string.setting_description_sign_in_lastfm, service),
                onClick = onSignIn,
            )

            // Signing in to the same account keeps the listens waiting for it
            signInRejected -> SettingsItem(
                title = user,
                summary = stringResource(Res.string.setting_description_sign_in_status_sign_in_again),
                onClick = onSignIn,
            )

            else -> SettingsItem(
                title = user,
                summary = stringResource(R.string.setting_description_tap_to_sign_out),
                onClick = { askSignOut = true },
            )
        }
    }

    if (askSignOut)
        ScrobblerSignOutDialog(
            service = service,
            onSignOut = onSignOut,
            onDismiss = { askSignOut = false },
        )
}

@ScreenPreviews
@Composable
private fun LastFmSettingsPreview() = PreviewTheme {
    LastFmSettingsContent(
        enabled = true,
        user = "neoncoast",
        signInRejected = false,
        signingIn = false,
        waiting = 3,
        sending = false,
        youTube = true,
        openSubsonic = false,
        reportingServer = "Navidrome",
        jellyfin = false,
        reportingJellyfin = false,
        local = true,
        onSignIn = {},
        onSignOut = {},
        onSend = {},
        onBack = {},
    )
}
