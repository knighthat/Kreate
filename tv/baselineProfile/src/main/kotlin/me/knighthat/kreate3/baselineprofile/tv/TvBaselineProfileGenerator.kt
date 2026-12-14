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

package me.knighthat.kreate3.baselineprofile.tv

import android.view.KeyEvent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.milliseconds

/**
 * Records what KreateTV runs while it starts and while the user moves around it with the remote:
 * those classes and methods are compiled ahead of time once the profile ships with the app.
 *
 * It only looks, nothing is played, liked or changed: it moves the cursor and opens pages, it never
 * enters a settings page, and it doesn't press a card. It needs an app that is set up. The keys
 * are the remote's, a screen it can't reach is left out, not failed.
 */
@RunWith(AndroidJUnit4::class)
class TvBaselineProfileGenerator {

    companion object {
        private const val PACKAGE = "me.knighthat.kreate3.tv"

        // A page needs a moment to draw and to fill with what the sources answer
        private val PAGE_WAIT = 1500.milliseconds
        private val STEP_WAIT = 400.milliseconds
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
        Thread.sleep(PAGE_WAIT.inWholeMilliseconds)

        // The rail from Discover down to Playlists, each page given a moment, and the cursor
        // moved into its first shelf and back
        repeat(4) {
            press(Key.DOWN)
            Thread.sleep(PAGE_WAIT.inWholeMilliseconds)
            press(Key.RIGHT, Key.DOWN, Key.DOWN)
            Thread.sleep(PAGE_WAIT.inWholeMilliseconds)
            press(Key.LEFT, Key.LEFT)
        }
        press(Key.UP, Key.UP, Key.UP, Key.UP)

        // Settings: up to the bar, along it to the gear, and each page of the list named
        press(Key.UP, *Array(6) { Key.RIGHT }, Key.CENTER)
        Thread.sleep(PAGE_WAIT.inWholeMilliseconds)
        repeat(4) { press(Key.DOWN, Key.CENTER) }
        press(Key.BACK)
        Thread.sleep(PAGE_WAIT.inWholeMilliseconds)

        // Search, which stays open: Back from it leaves the app
        startActivityAndWait()
        press(Key.UP, Key.RIGHT, Key.CENTER)
        Thread.sleep(PAGE_WAIT.inWholeMilliseconds)
    }

    private enum class Key(val code: Int) {
        UP(KeyEvent.KEYCODE_DPAD_UP),
        DOWN(KeyEvent.KEYCODE_DPAD_DOWN),
        LEFT(KeyEvent.KEYCODE_DPAD_LEFT),
        RIGHT(KeyEvent.KEYCODE_DPAD_RIGHT),
        CENTER(KeyEvent.KEYCODE_DPAD_CENTER),
        BACK(KeyEvent.KEYCODE_BACK),
    }

    /** Presses the remote's keys one after the other, a moment apart. */
    private fun MacrobenchmarkScope.press(vararg keys: Key) = keys.forEach {
        device.pressKeyCode(it.code)
        Thread.sleep(STEP_WAIT.inWholeMilliseconds)
    }
}
