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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.tv.ui.screen.KreateApp
import me.knighthat.kreate3.tv.ui.screen.SplashScreen
import org.koin.android.ext.android.inject

class KreateActivity : ComponentActivity() {

    private val playback: PlaybackController by inject()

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
                KreateApp()
            } else {
                SplashScreen()
            }
        }
    }

    // Home or another app: without background playback, the music stops and its queue goes as
    // the app leaves, nothing is left for a media button to resume. Not onStop, the screen saver
    // stops the activity too
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        stopUnlessInBackground()
    }

    override fun onDestroy() {
        // Back out of the app closes it: the music stops and its queue goes, background playback
        // or not
        if (isFinishing) playback.stop()
        super.onDestroy()
    }

    private fun stopUnlessInBackground() {
        if (!Preferences.TV_BACKGROUND_PLAYBACK.value) playback.stop()
    }
}
