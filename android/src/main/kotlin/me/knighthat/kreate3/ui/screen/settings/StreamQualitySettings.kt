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

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.painterResource
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.setting_title_on_mobile_data
import me.knighthat.kreate3.composeapp.resources.setting_title_on_wifi
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.preferences.Preference
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import org.jetbrains.compose.resources.stringResource

/**
 * How good the songs of a source streamed on Wi-Fi and on mobile data are, a slider for each.
 * A quality that isn't one of [options] shows as [StreamQuality.HIGH], which it plays as.
 */
@Composable
fun StreamQualitySettings(
    wifi: Preference<StreamQuality>,
    mobile: Preference<StreamQuality>,
    label: (StreamQuality) -> String,
    options: List<StreamQuality> = StreamQuality.entries,
) {
    val onWifi by wifi.collectAsStateWithLifecycle()
    val onMobile by mobile.collectAsStateWithLifecycle()

    StreamQualitySettings(
        wifi = onWifi,
        mobile = onMobile,
        label = label,
        onWifiChange = { wifi.update(it) },
        onMobileChange = { mobile.update(it) },
        options = options,
    )
}

/**
 * [StreamQualitySettings] with the qualities given, each change goes to its callback. The sliders
 * are grayed out while not [enabled].
 */
@Composable
fun StreamQualitySettings(
    wifi: StreamQuality,
    mobile: StreamQuality,
    label: (StreamQuality) -> String,
    onWifiChange: (StreamQuality) -> Unit,
    onMobileChange: (StreamQuality) -> Unit,
    options: List<StreamQuality> = StreamQuality.entries,
    enabled: Boolean = true,
) {
    SliderSetting(
        title = stringResource(Res.string.setting_title_on_wifi),
        value = wifi.offeredIn(options),
        options = options,
        label = label,
        onSelect = onWifiChange,
        enabled = enabled,
        leadingIcon = { Icon(painterResource(R.drawable.sd), contentDescription = null) },
        trailingIcon = { Icon(painterResource(R.drawable.hd), contentDescription = null) },
    )
    SliderSetting(
        title = stringResource(Res.string.setting_title_on_mobile_data),
        value = mobile.offeredIn(options),
        options = options,
        label = label,
        onSelect = onMobileChange,
        enabled = enabled,
        leadingIcon = { Icon(painterResource(R.drawable.sd), contentDescription = null) },
        trailingIcon = { Icon(painterResource(R.drawable.hd), contentDescription = null) },
    )
}

private fun StreamQuality.offeredIn(options: List<StreamQuality>): StreamQuality =
    if (this in options) this else StreamQuality.HIGH
