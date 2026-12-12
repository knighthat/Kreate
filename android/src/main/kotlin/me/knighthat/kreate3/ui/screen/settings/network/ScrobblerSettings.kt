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


package me.knighthat.kreate3.ui.screen.settings.network

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_enable_anyway
import me.knighthat.kreate3.composeapp.resources.action_sign_out
import me.knighthat.kreate3.composeapp.resources.action_use_this_instead
import me.knighthat.kreate3.composeapp.resources.dialog_body_sign_out_of_scrobbler
import me.knighthat.kreate3.composeapp.resources.dialog_title_sign_out
import me.knighthat.kreate3.composeapp.resources.dialog_title_songs_sent_twice
import me.knighthat.kreate3.composeapp.resources.listen
import me.knighthat.kreate3.composeapp.resources.setting_description_sign_in_status_signed_in_as
import me.knighthat.kreate3.composeapp.resources.setting_header_sources
import me.knighthat.kreate3.composeapp.resources.setting_title_account
import me.knighthat.kreate3.composeapp.resources.setting_title_scrobbler_enabled
import me.knighthat.kreate3.composeapp.resources.setting_title_unsent_listens
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.composeapp.resources.source_local
import me.knighthat.kreate3.composeapp.resources.source_opensubsonic
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.composeapp.resources.status_not_signed_in
import me.knighthat.kreate3.composeapp.resources.status_off
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.ComponentPreviews
import me.knighthat.kreate3.ui.component.KreateDialog
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.openSubsonicName
import me.knighthat.kreate3.ui.screen.settings.MainSwitch
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.SwitchSetting
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the row of Network settings that opens a scrobbling service's page says: off, or who is
 * signed in.
 *
 * @param user name of the signed in account, empty for nobody
 */
@Composable
internal fun scrobblerSummary(enabled: Boolean, user: String): String = when {
    !enabled -> stringResource(Res.string.status_off)
    user.isEmpty() -> stringResource(Res.string.status_not_signed_in)
    else -> stringResource(Res.string.setting_description_sign_in_status_signed_in_as, user)
}

/**
 * What the OpenSubsonic server Kreate reports plays to is called (see [openSubsonicName]), `null`
 * while no server is told.
 */
@Composable
internal fun reportingServer(): String? {
    val enabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val reports by Preferences.OPEN_SUBSONIC_REPORT_PLAYS.collectAsStateWithLifecycle()
    return if (enabled && reports) openSubsonicName() else null
}

/** Whether the Jellyfin server is told what plays, so it may pass them on itself. */
@Composable
internal fun reportingJellyfin(): Boolean {
    val enabled by Preferences.JELLYFIN_ENABLED.collectAsStateWithLifecycle()
    val reports by Preferences.JELLYFIN_REPORT_PLAYS.collectAsStateWithLifecycle()
    return enabled && reports
}

/**
 * The page of a service listens are sent to: its switch, the [account] rows, the listens waiting
 * to be sent and which sources are sent. Everything under the switch hides while it is off.
 *
 * @param service the service's name
 * @param waiting how many listens haven't been sent
 * @param sending whether they are being sent
 * @param reportingServer see [reportingServer], turning the OpenSubsonic source on warns while
 * there is one
 * @param reportingJellyfin see [reportingJellyfin], the same for the Jellyfin source
 * @param account the rows under the Account header
 */
@Composable
internal fun ScrobblerSettingsContent(
    service: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    waiting: Int,
    sending: Boolean,
    onSend: () -> Unit,
    youTube: Boolean,
    onYouTubeChange: (Boolean) -> Unit,
    openSubsonic: Boolean,
    onOpenSubsonicChange: (Boolean) -> Unit,
    reportingServer: String?,
    jellyfin: Boolean,
    onJellyfinChange: (Boolean) -> Unit,
    reportingJellyfin: Boolean,
    local: Boolean,
    onLocalChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    account: @Composable () -> Unit,
) {
    var warnTwice by rememberSaveable { mutableStateOf(false) }
    var warnTwiceJellyfin by rememberSaveable { mutableStateOf(false) }

    SettingsPage(service, onBack, modifier) {
        MainSwitch(
            title = stringResource(Res.string.setting_title_scrobbler_enabled, service),
            summary = stringResource(
                if (enabled)
                    R.string.setting_description_scrobbler_enabled_on
                else
                    R.string.setting_description_scrobbler_enabled_off,
                service
            ),
            checked = enabled,
            onCheckedChange = onEnabledChange,
        )
        // The account and the values stay when hidden
        if (!enabled) return@SettingsPage

        SettingsSection(stringResource(Res.string.setting_title_account))
        account()
        if (waiting > 0)
            SettingsItem(
                title = stringResource(Res.string.setting_title_unsent_listens),
                summary = stringResource(
                    R.string.setting_description_unsent_listens,
                    pluralStringResource(Res.plurals.listen, waiting, waiting)
                ),
                onClick = if (sending) null else onSend,
                trailing = {
                    if (sending)
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                },
            )

        SettingsSection(stringResource(Res.string.setting_header_sources))
        SwitchSetting(
            title = stringResource(Res.string.source_ytm),
            checked = youTube,
            onCheckedChange = onYouTubeChange,
        )
        SwitchSetting(
            title = stringResource(Res.string.source_opensubsonic),
            checked = openSubsonic,
            onCheckedChange = {
                if (it && reportingServer != null)
                    warnTwice = true
                else
                    onOpenSubsonicChange(it)
            },
            summary = stringResource(
                R.string.setting_description_scrobbler_source_opensubsonic,
                service
            ),
        )
        SwitchSetting(
            title = stringResource(Res.string.source_jellyfin),
            checked = jellyfin,
            onCheckedChange = {
                if (it && reportingJellyfin)
                    warnTwiceJellyfin = true
                else
                    onJellyfinChange(it)
            },
            summary = stringResource(
                R.string.setting_description_scrobbler_source_opensubsonic,
                service
            ),
        )
        SwitchSetting(
            title = stringResource(Res.string.source_local),
            checked = local,
            onCheckedChange = onLocalChange,
        )
    }

    if (warnTwiceJellyfin && reportingJellyfin)
        SentTwiceDialog(
            server = stringResource(Res.string.source_jellyfin),
            service = service,
            onEnable = {
                warnTwiceJellyfin = false
                onJellyfinChange(true)
            },
            onStopReporting = {
                warnTwiceJellyfin = false
                Preferences.JELLYFIN_REPORT_PLAYS.update(false)
                onJellyfinChange(true)
            },
            onClose = { warnTwiceJellyfin = false },
        )

    if (warnTwice && reportingServer != null)
        SentTwiceDialog(
            server = reportingServer,
            service = service,
            onEnable = {
                warnTwice = false
                onOpenSubsonicChange(true)
            },
            onStopReporting = {
                warnTwice = false
                Preferences.OPEN_SUBSONIC_REPORT_PLAYS.update(false)
                onOpenSubsonicChange(true)
            },
            onClose = { warnTwice = false },
        )
}

/**
 * Warns that [service] may get the songs of [server] twice: from the server, which is told what
 * plays, and from Kreate.
 *
 * @param onStopReporting stops telling the server, then sends the songs to [service]
 */
@Composable
private fun SentTwiceDialog(
    server: String,
    service: String,
    onEnable: () -> Unit,
    onStopReporting: () -> Unit,
    onClose: () -> Unit,
) = KreateDialog(
    onDismissRequest = onClose,
    title = { Text(stringResource(Res.string.dialog_title_songs_sent_twice)) },
    text = {
        Text(
            stringResource(
                R.string.dialog_body_songs_sent_twice,
                server,
                service,
                stringResource(R.string.app_name)
            )
        )
    },
    confirmButton = {
        // Stacked at the end, one under the other
        Column(horizontalAlignment = Alignment.End) {
            TextButton(onClick = onEnable) { Text(stringResource(Res.string.action_enable_anyway)) }
            TextButton(onClick = onStopReporting) {
                Text(stringResource(Res.string.action_use_this_instead))
            }
            TextButton(onClick = onClose) { Text(stringResource(R.string.action_close)) }
        }
    },
)

/** Asks whether to sign out of [service], which deletes what it hasn't been sent. */
@Composable
internal fun ScrobblerSignOutDialog(service: String, onSignOut: () -> Unit, onDismiss: () -> Unit) =
    KreateDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.dialog_title_sign_out, service)) },
        text = { Text(stringResource(Res.string.dialog_body_sign_out_of_scrobbler)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onSignOut()
            }) { Text(stringResource(Res.string.action_sign_out)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        },
    )

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun SentTwiceDialogPreview() = PreviewTheme {
    Surface { SentTwiceDialog("Navidrome", "ListenBrainz", {}, {}, {}) }
}
//</editor-fold>
