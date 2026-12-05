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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_automatic
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_automatic_dynamic
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_dark
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_dark_dynamic
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_light
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_light_dynamic
import me.knighthat.kreate3.composeapp.resources.setting_description_theme_pitch_black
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
import me.knighthat.kreate3.ui.screen.settings.SettingsPage
import me.knighthat.kreate3.ui.theme.LocalColorSeed
import me.knighthat.kreate3.ui.theme.SystemBarIcons
import me.knighthat.kreate3.ui.theme.isDark
import me.knighthat.kreate3.ui.theme.kreateColorScheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.math.hypot
import kotlin.math.max

private val ROW_CORNER = 12.dp
private val ROW_SHAPE = RoundedCornerShape(ROW_CORNER)
private const val SPREAD_MILLIS = 450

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
    }

/**
 * A picked theme on its way in: its page shows in a circle growing from the tap, at [from], up to
 * the radius [reach], which covers the screen.
 */
private class Spread(val mode: ThemeMode, val from: Offset, val reach: Float)

/**
 * The app's theme, opened from [UiSettingsScreen]: every [ThemeMode] on a row drawn in the
 * colors it gives at the current contrast. The picked colors then spread over the screen from
 * the tap. Holding a row says what its theme does.
 */
@Composable
fun ThemeSettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val themeMode by Preferences.THEME_MODE.collectAsStateWithLifecycle()
    val contrastLevel by Preferences.CONTRAST_LEVEL.collectAsStateWithLifecycle()

    MaterialTheme.colorScheme.tertiary

    val notifier = koinInject<Notifier>()

    ThemeSettingsContent(
        themeMode = themeMode,
        contrastLevel = contrastLevel,
        onSelect = {
            // Reset for the wallpaper modes, which have no contrast levels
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
    val scope = rememberCoroutineScope()
    val applied by rememberUpdatedState(themeMode)
    var spread by remember { mutableStateOf<Spread?>(null) }
    val progress = remember { Animatable(0f) }
    // Shared, so the page coming in is scrolled like the one it covers
    val scrollState = rememberScrollState()
    // Where the screen is, only read on a tap
    val screen = remember { mutableMapOf<Unit, Rect>() }
    val title = stringResource(Res.string.setting_title_theme)

    fun pick(option: ThemeMode, tap: Offset) {
        if (spread != null || option == themeMode) return

        val bounds = screen.getValue(Unit)
        val from = tap - bounds.topLeft
        // As far as the farthest corner
        val reach = hypot(max(from.x, bounds.width - from.x), max(from.y, bounds.height - from.y))
        spread = Spread(option, from, reach)
        scope.launch {
            var stored = false
            try {
                progress.snapTo(0f)
                progress.animateTo(1f, tween(SPREAD_MILLIS, easing = LinearEasing))
                // Only now, so nothing changes color ahead of the circle
                onSelect(option)
                stored = true
                snapshotFlow { applied }.first { it == option }
                withFrameNanos {}
            } finally {
                // Leaving the screen early still keeps the choice
                if (!stored) onSelect(option)
                spread = null
            }
        }
    }

    Box(modifier.onGloballyPositioned { screen[Unit] = it.boundsInRoot() }) {
        // A new page for a new choice: the old one's top bar and rows would still be animating to
        // the new colors as the cover leaves
        key(themeMode) {
            SettingsPage(title, onBack, scrollState = scrollState) {
                ThemeRows(themeMode, contrastLevel, ::pick, onDescribe)
            }
        }

        // The same page in the picked colors, over the current one
        spread?.let { coming ->
            // The system's bar icons follow once the circle is up there with them
            val atTop by remember(coming) {
                derivedStateOf { progress.value * coming.reach >= coming.from.y }
            }
            if (atTop)
                SystemBarIcons(coming.mode.isDark())

            MaterialTheme(
                colorScheme = kreateColorScheme(coming.mode, contrastLevel, LocalColorSeed.current),
                typography = MaterialTheme.typography,
            ) {
                SettingsPage(
                    title = title,
                    onBack = onBack,
                    scrollState = scrollState,
                    modifier = Modifier.drawWithContent {
                        val circle = Path().apply {
                            addOval(
                                Rect(
                                    coming.from,
                                    coming.reach * progress.value
                                )
                            )
                        }
                        clipPath(circle) { this@drawWithContent.drawContent() }
                    },
                ) {
                    // At the contrast the pick leaves, so no row changes after the spread
                    ThemeRows(coming.mode, coming.mode.contrast(contrastLevel), ::pick, onDescribe)
                }
            }
        }
    }
}

@Composable
private fun ThemeRows(
    selected: ThemeMode,
    contrastLevel: ContrastLevel,
    onSelect: (ThemeMode, Offset) -> Unit,
    onDescribe: (ThemeMode) -> Unit,
) {
    val seed = LocalColorSeed.current
    val label = themeModeLabels()

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.selectableGroup()
    ) {
        ThemeMode.entries.forEach { option ->
            val colors = kreateColorScheme(option, contrastLevel, seed)

            // Where the row is and where it was last touched, the middle for a key press
            val place = remember { mutableMapOf<Unit, Rect>() }
            val touch = remember { mutableMapOf<Unit, Offset>() }

            ListItem(
                content = { Text(label(option)) },
                leadingContent = {
                    Icon(
                        painterResource(R.drawable.palette),
                        contentDescription = null,
                        tint = colors.primary
                    )
                },
                trailingContent = {
                    RadioButton(
                        selected = option == selected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = colors.tertiary,
                            unselectedColor = colors.tertiary,
                        ),
                    )
                },
                // background is what the pages are painted with, a Scaffold's default
                // The row is marked as selected, so the text takes its "selected" color too once picked
                colors = ListItemDefaults.colors(
                    containerColor = colors.background,
                    contentColor = colors.onBackground,
                    selectedContainerColor = colors.background,
                    selectedContentColor = colors.onBackground,
                ),
                // The app's own outline, a row's colors can match the page's. The picked one has none
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .onGloballyPositioned { place[Unit] = it.boundsInRoot() }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            // Only watches, the click is the combinedClickable's
                            val down = awaitFirstDown(requireUnconsumed = false)
                            touch[Unit] = down.position
                        }
                    }
                    .then(
                        if (option == selected)
                            Modifier
                        else
                            Modifier.border(1.dp, MaterialTheme.colorScheme.outline, ROW_SHAPE)
                    )
                    .clip(ROW_SHAPE)
                    // No ripple, the spreading colors answer the tap
                    .semantics { this.selected = option == selected }
                    .combinedClickable(
                        interactionSource = null,
                        indication = null,
                        role = Role.RadioButton,
                        onLongClick = { onDescribe(option) },
                        onClick = {
                            val bounds = place.getValue(Unit)
                            val tap =
                                touch.remove(Unit)?.let { bounds.topLeft + it } ?: bounds.center
                            onSelect(option, tap)
                        },
                    ),
                shapes = ListItemDefaults.shapes(
                    shape = RectangleShape,
                    selectedShape = RectangleShape,
                    pressedShape = RectangleShape,
                    focusedShape = RectangleShape,
                    hoveredShape = RectangleShape,
                    draggedShape = RectangleShape
                ),
            )
        }
    }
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
