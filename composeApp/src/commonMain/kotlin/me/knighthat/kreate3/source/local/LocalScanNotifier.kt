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

package me.knighthat.kreate3.source.local

/** A song whose loudness couldn't be measured, [name] is `null` when the library has none. */
data class LoudnessFailure(val songId: String, val name: String?)

/**
 * What the device scan and the loudness measuring tell the user while they run. The app binds the
 * one that posts notifications; an app without any binds none and the workers don't run.
 */
interface LocalScanNotifier {

    /** The device's music is being read. */
    fun scanning()

    /** [count] songs were found, and the library changed. */
    fun scanned(count: Int)

    /** Takes the scan's notification away: it changed nothing, was stopped or failed. */
    fun cancelScan()

    /** [measured] of [total] songs were measured so far. */
    fun measuring(measured: Int, total: Int)

    /** [analyzed] of [total] songs were measured, [failed] couldn't be. */
    fun measured(analyzed: Int, total: Int, failed: List<LoudnessFailure>)

    fun cancelLoudness()
}
