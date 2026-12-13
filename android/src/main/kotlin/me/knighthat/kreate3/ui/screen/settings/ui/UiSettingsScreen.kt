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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import me.knighthat.kreate3.AppIcon
import me.knighthat.kreate3.AppLanguage
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.gb
import me.knighthat.kreate3.composeapp.resources.gib
import me.knighthat.kreate3.composeapp.resources.mb
import me.knighthat.kreate3.composeapp.resources.mib
import me.knighthat.kreate3.composeapp.resources.screen_title_ui
import me.knighthat.kreate3.composeapp.resources.setting_description_apply_to_details_off
import me.knighthat.kreate3.composeapp.resources.setting_description_apply_to_details_on
import me.knighthat.kreate3.composeapp.resources.setting_description_binary_sizes
import me.knighthat.kreate3.composeapp.resources.setting_description_centered_texts_off
import me.knighthat.kreate3.composeapp.resources.setting_description_centered_texts_on
import me.knighthat.kreate3.composeapp.resources.setting_description_contrast_presets
import me.knighthat.kreate3.composeapp.resources.setting_description_contrast_wallpaper
import me.knighthat.kreate3.composeapp.resources.setting_description_icon_only
import me.knighthat.kreate3.composeapp.resources.setting_description_request_language
import me.knighthat.kreate3.composeapp.resources.setting_description_text_outline
import me.knighthat.kreate3.composeapp.resources.setting_description_translate_language
import me.knighthat.kreate3.composeapp.resources.setting_header_album
import me.knighthat.kreate3.composeapp.resources.setting_header_artist
import me.knighthat.kreate3.composeapp.resources.setting_header_launcher
import me.knighthat.kreate3.composeapp.resources.setting_header_layout
import me.knighthat.kreate3.composeapp.resources.setting_header_player
import me.knighthat.kreate3.composeapp.resources.setting_header_playlist
import me.knighthat.kreate3.composeapp.resources.setting_header_song
import me.knighthat.kreate3.composeapp.resources.setting_title_app_icon
import me.knighthat.kreate3.composeapp.resources.setting_title_apply_to_details
import me.knighthat.kreate3.composeapp.resources.setting_title_binary_sizes
import me.knighthat.kreate3.composeapp.resources.setting_title_centered_texts
import me.knighthat.kreate3.composeapp.resources.setting_title_contrast
import me.knighthat.kreate3.composeapp.resources.setting_title_details_roundness
import me.knighthat.kreate3.composeapp.resources.setting_title_icon_only
import me.knighthat.kreate3.composeapp.resources.setting_title_language
import me.knighthat.kreate3.composeapp.resources.setting_title_playlist_initial
import me.knighthat.kreate3.composeapp.resources.setting_title_request_language
import me.knighthat.kreate3.composeapp.resources.setting_title_text_outline
import me.knighthat.kreate3.composeapp.resources.setting_title_text_outline_lyrics
import me.knighthat.kreate3.composeapp.resources.setting_title_text_outline_queue
import me.knighthat.kreate3.composeapp.resources.setting_title_theme
import me.knighthat.kreate3.composeapp.resources.setting_title_theme_presets
import me.knighthat.kreate3.composeapp.resources.setting_title_thumbnail_roundness
import me.knighthat.kreate3.composeapp.resources.setting_title_translate_language
import me.knighthat.kreate3.composeapp.resources.status_system
import me.knighthat.kreate3.composeapp.resources.stroke_width
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.constant.ThemePreset
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.presence.DiscordCovers
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.ScreenPreviews
import me.knighthat.kreate3.ui.component.SliderIcon
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.labelsOf
import me.knighthat.kreate3.ui.component.labelsOfResources
import me.knighthat.kreate3.ui.component.rememberOpenLink
import me.knighthat.kreate3.ui.screen.settings.ChoiceSetting
import me.knighthat.kreate3.ui.screen.settings.CountSetting
import me.knighthat.kreate3.ui.screen.settings.PercentSetting
import me.knighthat.kreate3.ui.screen.settings.SettingsItem
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.screen.settings.SettingsSection
import me.knighthat.kreate3.ui.screen.settings.SliderSetting
import me.knighthat.kreate3.ui.screen.settings.SwitchSetting
import org.jetbrains.compose.resources.stringResource
import java.util.Locale

/** The Crowdin project, where the app is translated and new languages are asked for. */
private const val CROWDIN_PROJECT_URL = "https://translate.kreate.knighthat.me/project/kreate"

/**
 * What the user sees and touches: the theme, the language and the app icon.
 */
@Composable
fun UiSettingsScreen(
    onBack: () -> Unit,
    onOpenTheme: () -> Unit,
    onOpenThemePresets: () -> Unit,
    onOpenLanguages: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val themeMode by Preferences.THEME_MODE.collectAsStateWithLifecycle()
    val contrastLevel by Preferences.CONTRAST_LEVEL.collectAsStateWithLifecycle()
    val themePreset by Preferences.THEME_PRESET.collectAsStateWithLifecycle()
    val iconOnly by Preferences.ICON_ONLY.collectAsStateWithLifecycle()
    val playlistInitial by Preferences.PLAYLIST_INITIAL.collectAsStateWithLifecycle()
    val binarySizes by Preferences.BINARY_SIZES.collectAsStateWithLifecycle()
    val textOutline by Preferences.PLAYER_TEXT_OUTLINE_WIDTH.collectAsStateWithLifecycle()
    val outlineLyrics by Preferences.PLAYER_TEXT_OUTLINE_LYRICS.collectAsStateWithLifecycle()
    val outlineQueue by Preferences.PLAYER_TEXT_OUTLINE_QUEUE.collectAsStateWithLifecycle()
    val songRoundness by Preferences.SONG_THUMBNAIL_ROUNDNESS.collectAsStateWithLifecycle()
    val albumRoundness by Preferences.ALBUM_THUMBNAIL_ROUNDNESS.collectAsStateWithLifecycle()
    val albumApply by Preferences.ALBUM_DETAILS_APPLY_ROUNDNESS.collectAsStateWithLifecycle()
    val albumDetails by Preferences.ALBUM_DETAILS_ROUNDNESS.collectAsStateWithLifecycle()
    val playlistApply by Preferences.PLAYLIST_DETAILS_APPLY_ROUNDNESS.collectAsStateWithLifecycle()
    val playlistDetails by Preferences.PLAYLIST_DETAILS_ROUNDNESS.collectAsStateWithLifecycle()
    val albumCentered by Preferences.ALBUM_CENTERED_TEXTS.collectAsStateWithLifecycle()
    val artistRoundness by Preferences.ARTIST_THUMBNAIL_ROUNDNESS.collectAsStateWithLifecycle()
    val artistCentered by Preferences.ARTIST_CENTERED_TEXTS.collectAsStateWithLifecycle()
    val playlistRoundness by Preferences.PLAYLIST_THUMBNAIL_ROUNDNESS.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var appIcon by remember { mutableStateOf(AppIcon.current(context)) }
    val language by Preferences.LANGUAGE.collectAsStateWithLifecycle()
    val openLink = rememberOpenLink()

    UiSettingsContent(
        themeMode = themeMode,
        contrastLevel = contrastLevel,
        themePreset = themePreset,
        iconOnly = iconOnly,
        playlistInitial = playlistInitial,
        binarySizes = binarySizes,
        textOutline = textOutline,
        outlineLyrics = outlineLyrics,
        outlineQueue = outlineQueue,
        songRoundness = songRoundness,
        albumRoundness = albumRoundness,
        albumApply = albumApply,
        albumDetails = albumDetails,
        albumCentered = albumCentered,
        playlistApply = playlistApply,
        playlistDetails = playlistDetails,
        artistRoundness = artistRoundness,
        artistCentered = artistCentered,
        playlistRoundness = playlistRoundness,
        appIcon = appIcon,
        onAppIconChange = {
            it.apply(context)
            appIcon = it
        },
        language = AppLanguage.of(language),
        onOpenTheme = onOpenTheme,
        onOpenThemePresets = onOpenThemePresets,
        onOpenLanguages = onOpenLanguages,
        onOpenCrowdin = { openLink(CROWDIN_PROJECT_URL) },
        fontSettings = { FontSettings() },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
private fun UiSettingsContent(
    themeMode: ThemeMode,
    contrastLevel: ContrastLevel,
    themePreset: ThemePreset,
    iconOnly: Boolean,
    playlistInitial: Boolean,
    binarySizes: Boolean,
    textOutline: Int,
    outlineLyrics: Boolean,
    outlineQueue: Boolean,
    songRoundness: Int,
    albumRoundness: Int,
    albumApply: Boolean,
    albumDetails: Int,
    albumCentered: Boolean,
    playlistApply: Boolean,
    playlistDetails: Int,
    artistRoundness: Int,
    artistCentered: Boolean,
    playlistRoundness: Int,
    appIcon: AppIcon,
    onAppIconChange: (AppIcon) -> Unit,
    language: Locale?,
    onOpenTheme: () -> Unit,
    onOpenThemePresets: () -> Unit,
    onOpenLanguages: () -> Unit,
    onOpenCrowdin: () -> Unit,
    fontSettings: @Composable () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SettingsPage(stringResource(Res.string.screen_title_ui), onBack, modifier) {
        SettingsSection(stringResource(Res.string.setting_title_theme))
        // A page of its own, which previews the colors (ThemeSettingsScreen)
        SettingsItem(
            title = stringResource(Res.string.setting_title_theme),
            summary = stringResource(themeMode.description),
            onClick = onOpenTheme,
        )
        if (themeMode == ThemeMode.PRESETS)
            SettingsItem(
                title = stringResource(Res.string.setting_title_theme_presets),
                summary = stringResource(themePreset.labelRes),
                onClick = onOpenThemePresets,
            )
        val contrastNames = labelsOfResources(ContrastLevel.entries) { it.labelRes }
        // Some themes have no levels, the locked slider says so where the level's name goes
        val noContrast = stringResource(
            if (themeMode.isWallpaper)
                Res.string.setting_description_contrast_wallpaper
            else
                Res.string.setting_description_contrast_presets
        )
        SliderSetting(
            title = stringResource(Res.string.setting_title_contrast),
            value = themeMode.contrast(contrastLevel),
            options = ContrastLevel.entries,
            label = {
                if (themeMode.hasContrastLevels)
                    contrastNames(it)
                else
                    noContrast
            },
            onSelect = { Preferences.CONTRAST_LEVEL.update(it) },
            enabled = themeMode.hasContrastLevels,
            leadingIcon = { SliderIcon(R.drawable.contrast, R.drawable.remove) },
            trailingIcon = { SliderIcon(R.drawable.contrast, R.drawable.add) },
        )

        SettingsSection(stringResource(Res.string.setting_title_language))
        // The list is a page of its own (LanguageSettingsScreen), "null" follows the device
        SettingsItem(
            title = stringResource(Res.string.setting_title_language),
            summary = language?.let(AppLanguage::displayName)
                ?: stringResource(Res.string.status_system),
            onClick = onOpenLanguages,
        )
        // Both lead to the Crowdin project, which lists every language. Translating needs a
        // language picked, "System" names none and English is the source
        if (language != null && language.language != "en")
            SettingsItem(
                title = stringResource(Res.string.setting_title_translate_language),
                summary = stringResource(Res.string.setting_description_translate_language),
                onClick = onOpenCrowdin,
            )
        SettingsItem(
            title = stringResource(Res.string.setting_title_request_language),
            summary = stringResource(Res.string.setting_description_request_language),
            onClick = onOpenCrowdin,
        )

        SettingsSection(stringResource(Res.string.setting_header_layout))
        SwitchSetting(
            title = stringResource(Res.string.setting_title_icon_only),
            checked = iconOnly,
            onCheckedChange = { Preferences.ICON_ONLY.update(it) },
            summary = stringResource(Res.string.setting_description_icon_only),
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_playlist_initial),
            checked = playlistInitial,
            onCheckedChange = { Preferences.PLAYLIST_INITIAL.update(it) },
            summary = stringResource(
                if (playlistInitial)
                    R.string.setting_description_playlist_initial_on
                else
                    R.string.setting_description_playlist_initial_off
            ),
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_binary_sizes),
            checked = binarySizes,
            onCheckedChange = {
                Preferences.BINARY_SIZES.update(it)
                // Discord's cover sizes have their stops in these units
                DiscordCovers.snapSettings(it)
            },
            summary = binarySizesSummary(binarySizes),
        )

        fontSettings()

        SettingsSection(stringResource(Res.string.setting_header_song))
        ThumbnailRoundnessSetting(songRoundness) {
            Preferences.SONG_THUMBNAIL_ROUNDNESS.update(it)
        }

        SettingsSection(stringResource(Res.string.setting_header_album))
        ThumbnailRoundnessSetting(albumRoundness) {
            Preferences.ALBUM_THUMBNAIL_ROUNDNESS.update(it)
        }
        DetailsRoundnessSettings(
            apply = albumApply,
            roundness = albumDetails,
            onApplyChange = { Preferences.ALBUM_DETAILS_APPLY_ROUNDNESS.update(it) },
            onRoundnessChange = { Preferences.ALBUM_DETAILS_ROUNDNESS.update(it) },
        )
        CenteredTextsSetting(albumCentered) { Preferences.ALBUM_CENTERED_TEXTS.update(it) }

        SettingsSection(stringResource(Res.string.setting_header_artist))
        ThumbnailRoundnessSetting(artistRoundness) {
            Preferences.ARTIST_THUMBNAIL_ROUNDNESS.update(it)
        }
        CenteredTextsSetting(artistCentered) { Preferences.ARTIST_CENTERED_TEXTS.update(it) }

        SettingsSection(stringResource(Res.string.setting_header_playlist))
        ThumbnailRoundnessSetting(playlistRoundness) {
            Preferences.PLAYLIST_THUMBNAIL_ROUNDNESS.update(it)
        }
        DetailsRoundnessSettings(
            apply = playlistApply,
            roundness = playlistDetails,
            onApplyChange = { Preferences.PLAYLIST_DETAILS_APPLY_ROUNDNESS.update(it) },
            onRoundnessChange = { Preferences.PLAYLIST_DETAILS_ROUNDNESS.update(it) },
        )

        SettingsSection(stringResource(Res.string.setting_header_player))
        CountSetting(
            title = stringResource(Res.string.setting_title_text_outline),
            value = textOutline,
            range = 0..10,
            unit = { stringResource(Res.string.stroke_width) },
            onSelect = { Preferences.PLAYER_TEXT_OUTLINE_WIDTH.update(it) },
            summary = stringResource(Res.string.setting_description_text_outline),
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_text_outline_lyrics),
            checked = outlineLyrics,
            onCheckedChange = { Preferences.PLAYER_TEXT_OUTLINE_LYRICS.update(it) },
            enabled = textOutline > 0,
        )
        SwitchSetting(
            title = stringResource(Res.string.setting_title_text_outline_queue),
            checked = outlineQueue,
            onCheckedChange = { Preferences.PLAYER_TEXT_OUTLINE_QUEUE.update(it) },
            enabled = textOutline > 0,
        )

        SettingsSection(stringResource(Res.string.setting_header_launcher))
        ChoiceSetting(
            title = stringResource(Res.string.setting_title_app_icon),
            value = appIcon,
            options = AppIcon.entries,
            label = labelsOf(AppIcon.entries) { it.labelRes },
            onSelect = onAppIconChange,
        )
    }
}

/** How round a kind of item's thumbnail is, from a square to a circle. */
@Composable
private fun ThumbnailRoundnessSetting(value: Int, onSelect: (Int) -> Unit) = PercentSetting(
    title = stringResource(Res.string.setting_title_thumbnail_roundness),
    value = value,
    range = 0..100,
    onSelect = onSelect,
    leadingIcon = { SliderIcon(R.drawable.shape_square) },
    trailingIcon = { SliderIcon(R.drawable.shape_circle) },
)

/**
 * Whether the page of an album or playlist rounds its cover like the thumbnails; off, a slider of
 * its own shows.
 */
@Composable
private fun DetailsRoundnessSettings(
    apply: Boolean,
    roundness: Int,
    onApplyChange: (Boolean) -> Unit,
    onRoundnessChange: (Int) -> Unit,
) {
    SwitchSetting(
        title = stringResource(Res.string.setting_title_apply_to_details),
        checked = apply,
        onCheckedChange = onApplyChange,
        summary = stringResource(
            if (apply)
                Res.string.setting_description_apply_to_details_on
            else
                Res.string.setting_description_apply_to_details_off
        ),
    )
    if (!apply)
        PercentSetting(
            title = stringResource(Res.string.setting_title_details_roundness),
            value = roundness,
            range = 0..100,
            onSelect = onRoundnessChange,
            leadingIcon = { SliderIcon(R.drawable.shape_square) },
            trailingIcon = { SliderIcon(R.drawable.shape_circle) },
        )
}

/** Whether the texts under a kind of item's thumbnail are centered, else at the start. */
@Composable
private fun CenteredTextsSetting(checked: Boolean, onCheckedChange: (Boolean) -> Unit) =
    SwitchSetting(
        title = stringResource(Res.string.setting_title_centered_texts),
        checked = checked,
        onCheckedChange = onCheckedChange,
        summary = stringResource(
            if (checked)
                Res.string.setting_description_centered_texts_on
            else
                Res.string.setting_description_centered_texts_off
        ),
    )

@ScreenPreviews
@Composable
private fun UiSettingsPreview() = PreviewTheme {
    UiSettingsContent(
        themeMode = ThemeMode.THUMBNAIL,
        contrastLevel = ContrastLevel.NORMAL,
        themePreset = ThemePreset.EMBER,
        iconOnly = false,
        playlistInitial = true,
        binarySizes = true,
        textOutline = 3,
        outlineLyrics = true,
        outlineQueue = false,
        songRoundness = 33,
        albumRoundness = 22,
        albumApply = true,
        albumDetails = 22,
        albumCentered = false,
        playlistApply = false,
        playlistDetails = 33,
        artistRoundness = 100,
        artistCentered = true,
        playlistRoundness = 33,
        appIcon = AppIcon.BLACK,
        onAppIconChange = {},
        language = Locale.forLanguageTag("vi"),
        onOpenTheme = {},
        onOpenThemePresets = {},
        onOpenLanguages = {},
        onOpenCrowdin = {},
        fontSettings = {
            FontSettings(
                appName = "Roboto Mono",
                appCustom = true,
                lyricsName = "Roboto Mono",
                lyricsCustom = false,
                onPick = {},
                onReset = {},
            )
        },
        onBack = {},
    )
}

/** How [binary] sizes are counted: 1024 MiB as 1 GiB, or 1000 MB as 1 GB. */
@Composable
private fun binarySizesSummary(binary: Boolean): String {
    val locale = LocalResources.current.configuration.locales[0]
    val count = { n: Int -> "%d".format(locale, n) }
    return if (binary) {
        stringResource(
            Res.string.setting_description_binary_sizes,
            stringResource(Res.string.mib, count(1024)),
            stringResource(Res.string.gib, count(1)),
        )
    } else {
        stringResource(
            Res.string.setting_description_binary_sizes,
            stringResource(Res.string.mb, count(1000)),
            stringResource(Res.string.gb, count(1)),
        )
    }
}
