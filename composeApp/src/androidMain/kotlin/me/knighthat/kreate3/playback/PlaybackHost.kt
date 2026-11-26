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

import androidx.media3.common.Player
import kotlinx.coroutines.Job

/** The service that owns the player, as [PlaybackLifecycle] sees it. */
interface PlaybackHost {

    /** The player of the session, `null` while there is none. */
    val player: Player?

    /**
     * Releases the player and its session.
     *
     * @return the writes of the session, the job completes when the last one is done; `null` when
     * there was no session
     */
    fun stop(): Job?
}
