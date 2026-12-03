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

package me.knighthat.kreate3.ui.screen.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.cryptocurrency
import me.knighthat.kreate3.composeapp.resources.liberapay_logo_black_on_yellow
import me.knighthat.kreate3.composeapp.resources.patreon_symbol_black
import me.knighthat.kreate3.composeapp.resources.setting_description_supporter_crypto
import me.knighthat.kreate3.composeapp.resources.setting_description_supporter_liberapay
import me.knighthat.kreate3.composeapp.resources.setting_description_supporter_patreon
import me.knighthat.kreate3.composeapp.resources.setting_title_supporter
import me.knighthat.kreate3.composeapp.resources.setting_title_supporter_crypto
import me.knighthat.kreate3.ui.component.rememberOpenLink
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

// Patreon and Liberapay as in the README's Donation table, crypto addresses are on the website
private const val PATREON_URL = "https://patreon.com/knighthat"
private const val LIBERAPAY_URL = "https://liberapay.com/knighthat"
private const val CRYPTO_URL = "https://kreate.knighthat.me/#support-kreate"

/** Where the project can be supported, a tap opens the page in the browser. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SupporterSheet(onDismiss: () -> Unit) {
    val openLink = rememberOpenLink()

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(
                text = stringResource(Res.string.setting_title_supporter),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            SettingsItem(
                title = "Patreon",
                summary = stringResource(Res.string.setting_description_supporter_patreon),
                onClick = { openLink(PATREON_URL) },
                // One color, tinted to stay visible on a dark sheet
                leading = {
                    Icon(
                        painter = painterResource(Res.drawable.patreon_symbol_black),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp),
                    )
                },
            )
            SettingsItem(
                title = "Liberapay",
                summary = stringResource(Res.string.setting_description_supporter_liberapay),
                onClick = { openLink(LIBERAPAY_URL) },
                // Keeps its own colors
                leading = {
                    Image(
                        painter = painterResource(Res.drawable.liberapay_logo_black_on_yellow),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                    )
                },
            )
            SettingsItem(
                title = stringResource(Res.string.setting_title_supporter_crypto),
                summary = stringResource(Res.string.setting_description_supporter_crypto),
                onClick = { openLink(CRYPTO_URL) },
                leading = {
                    Icon(
                        painter = painterResource(Res.drawable.cryptocurrency),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp),
                    )
                },
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
