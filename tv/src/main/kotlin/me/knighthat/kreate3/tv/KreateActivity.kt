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

package me.knighthat.kreate3.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.tv.ui.screen.SplashScreen
import me.knighthat.kreate3.ui.theme.KreateTheme
import kotlin.time.Duration.Companion.seconds

class KreateActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // No system splash API: a TV may not draw one, and holding the first frame with it leaves
        // a window that shows what is behind it. The first frame is drawn at once and it is the
        // SplashScreen below.
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            var isReady by remember { mutableStateOf(Preferences.isLoaded) }
            LaunchedEffect(Unit) {
                Preferences.awaitLoaded()
                isReady = true
            }

            if (isReady) {
                val themeMode by Preferences.THEME_MODE.collectAsStateWithLifecycle()
                val contrastLevel by Preferences.CONTRAST_LEVEL.collectAsStateWithLifecycle()

                KreateTheme(
                    themeMode = themeMode,
                    contrastLevel = contrastLevel,
                    colorSeed = Color.Unspecified,
                ) {
                    // The screens come here
                    Surface(Modifier.fillMaxSize()) {}
                }
            } else {
                SplashScreen()
            }
        }
    }
}
