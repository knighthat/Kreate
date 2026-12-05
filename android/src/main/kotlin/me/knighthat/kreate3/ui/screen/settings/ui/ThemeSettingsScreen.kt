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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_automatic
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_automatic_dynamic
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_dark
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_dark_dynamic
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_light
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_light_dynamic
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_pitch_black
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_presets
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_thumbnail
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_thumbnail_dark
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_thumbnail_light
import me.knighthat.kreate3.composeapp.resources.setting_title_theme
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.themeModeLabels
import me.knighthat.kreate3.ui.theme.LocalColorSeed
import me.knighthat.kreate3.ui.theme.isDark
import me.knighthat.kreate3.ui.theme.kreateColorScheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** What the theme does: its row in [UiSettingsScreen], and holding it here, say this. */
internal val ThemeMode.description: StringResource
    get() = when (this) {
        ThemeMode.AUTOMATIC -> Res.string.setting_description_theme_automatic
        ThemeMode.PITCH_BLACK -> Res.string.setting_description_theme_pitch_black
        ThemeMode.LIGHT -> Res.string.setting_description_theme_light
        ThemeMode.DARK -> Res.string.setting_description_theme_dark
        ThemeMode.AUTOMATIC_DYNAMIC -> Res.string.setting_description_theme_automatic_dynamic
        ThemeMode.LIGHT_DYNAMIC -> Res.string.setting_description_theme_light_dynamic
        ThemeMode.DARK_DYNAMIC -> Res.string.setting_description_theme_dark_dynamic
        ThemeMode.THUMBNAIL -> Res.string.setting_description_theme_thumbnail
        ThemeMode.THUMBNAIL_LIGHT -> Res.string.setting_description_theme_thumbnail_light
        ThemeMode.THUMBNAIL_DARK -> Res.string.setting_description_theme_thumbnail_dark
        ThemeMode.PRESETS -> Res.string.setting_description_theme_presets
    }

/**
 * The app's theme, opened from [UiSettingsScreen]: every [ThemeMode] on a row drawn in the
 * colors it gives at the current contrast. Holding a row says what its theme does.
 */
@Composable
fun ThemeSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val themeMode by Preferences.THEME_MODE.collectAsStateWithLifecycle()
    val contrastLevel by Preferences.CONTRAST_LEVEL.collectAsStateWithLifecycle()

    val notifier = koinInject<Notifier>()

    ThemeSettingsContent(
        themeMode = themeMode,
        contrastLevel = contrastLevel,
        onSelect = {
            // Reset for the modes without contrast levels
            Preferences.CONTRAST_LEVEL.update(it.contrast(contrastLevel))
            Preferences.THEME_MODE.update(it)
        },
        onDescribe = { notifier.post { Message(getString(it.description)) } },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
private fun ThemeSettingsContent(
    themeMode: ThemeMode,
    contrastLevel: ContrastLevel,
    onSelect: (ThemeMode) -> Unit,
    onDescribe: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seed = LocalColorSeed.current

    ColorChoicesPage(
        title = stringResource(Res.string.setting_title_theme),
        choices = ThemeMode.entries,
        selected = themeMode,
        label = themeModeLabels(),
        // At the contrast the picked mode leaves
        colors = { option, picked ->
            kreateColorScheme(option, picked.contrast(contrastLevel), seed)
        },
        isDark = { it.isDark() },
        onSelect = onSelect,
        onBack = onBack,
        modifier = modifier,
        onDescribe = onDescribe,
    )
}

@ScreenPreviews
@Composable
private fun ThemeSettingsPreview() = PreviewTheme {
    ThemeSettingsContent(
        themeMode = ThemeMode.AUTOMATIC,
        contrastLevel = ContrastLevel.NORMAL,
        onSelect = {},
        onDescribe = {},
        onBack = {},
    )
}
