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
package me.knighthat.kreate3.ui.screen.settings.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.setting_title_theme_presets
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.PresetBrightness
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.constant.ThemePreset
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.labelsOfResources
import me.knighthat.kreate3.ui.theme.LocalColorSeed
import me.knighthat.kreate3.ui.theme.isDark
import me.knighthat.kreate3.ui.theme.kreateColorScheme
import org.jetbrains.compose.resources.stringResource

/**
 * The color schemes of [ThemeMode.PRESETS], opened from [UiSettingsScreen]: every [ThemePreset] on
 * a row drawn in its colors, light or dark as the [PresetBrightness] picked above them.
 */
@Composable
fun ThemePresetsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val preset by Preferences.THEME_PRESET.collectAsStateWithLifecycle()
    val brightness by Preferences.THEME_PRESET_BRIGHTNESS.collectAsStateWithLifecycle()

    ThemePresetsContent(
        preset = preset,
        brightness = brightness,
        onBrightnessChange = { Preferences.THEME_PRESET_BRIGHTNESS.update(it) },
        onSelect = { Preferences.THEME_PRESET.update(it) },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
private fun ThemePresetsContent(
    preset: ThemePreset,
    brightness: PresetBrightness,
    onBrightnessChange: (PresetBrightness) -> Unit,
    onSelect: (ThemePreset) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seed = LocalColorSeed.current
    val brightnessLabel = labelsOfResources(PresetBrightness.entries) { it.labelRes }

    ColorChoicesPage(
        title = stringResource(Res.string.setting_title_theme_presets),
        choices = ThemePreset.entries,
        selected = preset,
        label = labelsOfResources(ThemePreset.entries) { it.labelRes },
        colors = { option, _ ->
            kreateColorScheme(
                ThemeMode.PRESETS, ContrastLevel.NORMAL, seed, option, brightness
            )
        },
        isDark = { ThemeMode.PRESETS.isDark(brightness) },
        onSelect = onSelect,
        onBack = onBack,
        modifier = modifier,
        header = {
            // Joined, round only at the two ends of the row
            SingleChoiceSegmentedButtonRow(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                PresetBrightness.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == brightness,
                        onClick = { onBrightnessChange(option) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index,
                            PresetBrightness.entries.size
                        ),
                        icon = {},
                        label = { Text(brightnessLabel(option)) },
                    )
                }
            }
        },
    )
}

@ScreenPreviews
@Composable
private fun ThemePresetsPreview() = PreviewTheme {
    ThemePresetsContent(
        preset = ThemePreset.EMBER,
        brightness = PresetBrightness.AUTO,
        onBrightnessChange = {},
        onSelect = {},
        onBack = {},
    )
}
