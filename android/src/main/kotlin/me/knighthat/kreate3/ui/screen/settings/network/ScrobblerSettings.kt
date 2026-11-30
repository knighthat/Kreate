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

import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.source_local
import me.knighthat.kreate3.composeapp.resources.source_opensubsonic
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.composeapp.resources.status_not_signed_in
import me.knighthat.kreate3.composeapp.resources.status_off
import me.knighthat.kreate3.ui.screen.settings.MainSwitch
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.SwitchSetting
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
    else -> stringResource(R.string.setting_description_sign_in_status_signed_in_as, user)
}

/**
 * The page of a service listens are sent to: its switch, the [account] rows, the listens waiting
 * to be sent and which sources are sent. Everything under the switch hides while it is off.
 *
 * @param service the service's name
 * @param waiting how many listens haven't been sent
 * @param sending whether they are being sent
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
    local: Boolean,
    onLocalChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    account: @Composable () -> Unit,
) {
    SettingsPage(service, onBack, modifier) {
        MainSwitch(
            title = stringResource(R.string.setting_title_scrobbler_enabled, service),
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

        SettingsSection(stringResource(R.string.setting_title_account))
        account()
        if (waiting > 0)
            SettingsItem(
                title = stringResource(R.string.setting_title_unsent_listens),
                summary = stringResource(
                    R.string.setting_description_unsent_listens,
                    pluralStringResource(R.plurals.listen, waiting, waiting)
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

        SettingsSection(stringResource(R.string.setting_header_sources))
        val sourceSummary = stringResource(R.string.setting_description_scrobbler_source)
        SwitchSetting(
            title = stringResource(Res.string.source_ytm),
            checked = youTube,
            onCheckedChange = onYouTubeChange,
            summary = sourceSummary,
        )
        SwitchSetting(
            title = stringResource(Res.string.source_opensubsonic),
            checked = openSubsonic,
            onCheckedChange = onOpenSubsonicChange,
            summary = stringResource(
                R.string.setting_description_scrobbler_source_opensubsonic,
                service
            ),
        )
        SwitchSetting(
            title = stringResource(Res.string.source_local),
            checked = local,
            onCheckedChange = onLocalChange,
            summary = sourceSummary,
        )
    }
}

/** Asks whether to sign out of [service], which deletes what it hasn't been sent. */
@Composable
internal fun ScrobblerSignOutDialog(service: String, onSignOut: () -> Unit, onDismiss: () -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_title_sign_out, service)) },
        text = { Text(stringResource(R.string.dialog_body_sign_out_of_scrobbler)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onSignOut()
            }) { Text(stringResource(R.string.action_sign_out)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
