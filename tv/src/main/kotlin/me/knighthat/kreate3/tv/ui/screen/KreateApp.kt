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

package me.knighthat.kreate3.tv.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.tv.ui.component.HomeTopBar
import me.knighthat.kreate3.tv.ui.component.SettingsModal
import me.knighthat.kreate3.tv.ui.component.TopTab
import me.knighthat.kreate3.tv.ui.navigation.Account
import me.knighthat.kreate3.tv.ui.navigation.Home
import me.knighthat.kreate3.tv.ui.navigation.Route
import me.knighthat.kreate3.tv.ui.navigation.Search
import me.knighthat.kreate3.ui.theme.KreateTheme

/**
 * Everything KreateTV shows once the preferences are loaded: the theme, the top bar and the
 * screens, starting with [Home]. Settings is not a screen, it slides over the one shown.
 */
@Composable
fun KreateApp() {
    val themeMode by Preferences.THEME_MODE.collectAsStateWithLifecycle()
    val contrastLevel by Preferences.CONTRAST_LEVEL.collectAsStateWithLifecycle()

    val backStack = remember { mutableStateListOf<Route>(Home) }
    // Lives here so the search screen keeps it while another screen shows
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSettingsOpen by rememberSaveable { mutableStateOf(false) }

    KreateTheme(
        themeMode = themeMode,
        contrastLevel = contrastLevel,
        colorSeed = Color.Unspecified,
    ) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    // Safe area of a TV's overscan: 5% of the screen
                    .padding(horizontal = 48.dp, vertical = 27.dp)
            ) {
                HomeTopBar(
                    selected = TopTab.of(backStack.last()),
                    // A tab replaces the screen: the back stack never holds more than one
                    onTabClick = { tab ->
                        if (backStack.last() != tab.route) {
                            backStack.clear()
                            backStack.add(tab.route)
                        }
                    },
                    onSettingsClick = { isSettingsOpen = true }
                )
                NavDisplay(
                    backStack = backStack,
                    modifier = Modifier.weight(1f),
                    onBack = { if (backStack.size > 1) backStack.removeLast() },
                    entryProvider = entryProvider {
                        entry<Home> { HomeScreen() }
                        entry<Search> { SearchScreen(searchQuery, { searchQuery = it }) }
                        entry<Account> { AccountScreen() }
                    }
                )
            }

            if (isSettingsOpen) {
                SettingsModal(onDismiss = { isSettingsOpen = false })
            }
        }
    }
}
