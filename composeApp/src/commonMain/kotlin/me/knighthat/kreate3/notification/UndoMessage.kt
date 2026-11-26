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

package me.knighthat.kreate3.notification

import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_undo
import org.jetbrains.compose.resources.getString

/**
 * [text] with an Undo button that runs [undo], on the main thread: it hands any slow work to a
 * scope that outlives the screen, the message can outlive it. Only on screen, never as a system
 * notification.
 */
suspend fun undoMessage(text: String, undo: () -> Unit): Message = Message(
    text = text,
    actionLabel = getString(Res.string.action_undo),
    onAction = undo,
)
