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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.knighthat.kreate3.tv.R

private const val FADE_IN_MILLIS = 600

/**
 * What the window shows from its first frame until the app is ready (before the theme, which
 * comes from the preferences, exists, so it takes its colors from resources): the logo, the name and
 * a progress bar, fading in.
 */
@Composable
fun SplashScreen() {
    val visibility = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        visibility.animateTo(1f, tween(FADE_IN_MILLIS, easing = FastOutSlowInEasing))
    }

    SplashContent(visibility.value)
}

@Composable
private fun SplashContent(visibility: Float) {
    val foreground = colorResource(R.color.splash_icon)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colorResource(R.color.window_background))
            // Safe area of a TV's overscan: 5% of the screen
            .padding(horizontal = 48.dp, vertical = 27.dp)
            .alpha(visibility),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_splash),
            contentDescription = null,
            modifier = Modifier.size(240.dp)
        )
        // The brand name, not translated
        Text(
            text = "KreateTV",
            color = foreground,
            fontSize = 40.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(32.dp))
        LinearProgressIndicator(
            modifier = Modifier.width(240.dp),
            color = foreground,
            trackColor = foreground.copy(alpha = 0.2f)
        )
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun SplashScreenPreview() = SplashContent(visibility = 1f)
