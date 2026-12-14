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

package me.knighthat.kreate3.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.seconds

/**
 * Records what the app runs while it starts and while the user moves around its home screens:
 * those classes and methods are compiled ahead of time once the profile ships with the app.
 *
 * It only looks, nothing is played, liked or changed. It needs an app that is set up (the wizard
 * done) and English texts, a screen it can't find is left out, not failed.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    companion object {
        private const val PACKAGE = "me.knighthat.kreate3"
        private val WAIT = 5.seconds
        private val TABS = listOf("Songs", "Albums", "Artists", "Playlists")
    }

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = PACKAGE,
        // Every round starts the app from nothing, which syncs the user's sources again: a few
        // rounds are enough for the methods that show up each time
        maxIterations = 4,
        stableIterations = 2,
    ) {
        pressHome()
        startActivityAndWait()

        // Every tab of the home screen, scrolled once
        TABS.forEach { tab ->
            device.wait(Until.hasObject(By.text(tab)), WAIT.inWholeMilliseconds)
            device.findObject(By.text(tab))?.click()
            device.waitForIdle()
            device.findObject(By.scrollable(true))?.apply {
                setGestureMargin(device.displayWidth / 5)
                fling(Direction.DOWN)
            }
            device.waitForIdle()
        }

        // Search and Settings open and close
        listOf("Search", "Settings").forEach { button ->
            device.findObject(By.desc(button))?.let {
                it.click()
                device.waitForIdle()
                device.pressBack()
                device.waitForIdle()
            }
        }
    }
}
