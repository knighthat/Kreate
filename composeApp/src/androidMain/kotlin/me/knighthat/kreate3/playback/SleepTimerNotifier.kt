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

package me.knighthat.kreate3.playback

import android.app.Notification
import me.knighthat.kreate3.constant.SleepTimerStep
import kotlin.time.Duration

/** What [SleepTimerRunner] shows of the running timer and of the one that ran out. */
interface SleepTimerNotifier {

    /** Whether the running timer's notification is showing. */
    val isShowing: Boolean

    /** Whether the service is in the foreground because of it. */
    val isForeground: Boolean

    fun show(timer: SleepTimer, removeStep: SleepTimerStep, addStep: SleepTimerStep)

    /** The notification of the running [timer], for the service's foreground. */
    fun build(timer: SleepTimer, removeStep: SleepTimerStep, addStep: SleepTimerStep): Notification

    /** Tells that the timer ran out. */
    fun finished(at: Long, restartWith: Duration?, endedSong: String?)

    fun cancel()

    fun cancelRunning()
}
