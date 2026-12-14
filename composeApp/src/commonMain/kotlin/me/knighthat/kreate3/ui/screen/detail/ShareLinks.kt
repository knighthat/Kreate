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

package me.knighthat.kreate3.ui.screen.detail

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.opensubsonic.Shareable
import kotlin.time.Duration.Companion.seconds

/** Whether the user may make shares on the server, `false` until that is known. */
fun OpenSubsonicProvider.canShare(scope: CoroutineScope): StateFlow<Boolean> =
    flow { emit(shareRole() != false) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5.seconds), false)

/**
 * A link to [item] that anyone can open, asked of the server at every tap. It gives a share it
 * has already or makes one. Links aren't stored, a share can expire or be deleted on the server.
 *
 * @param name shown on the shared page of a new share
 * @return the link, or why there is none
 */
suspend fun OpenSubsonicProvider.shareLinkOf(
    item: Shareable,
    name: String?,
): Result<String> = runCatching {
    checkNotNull(shareLink(item, name)) { "The server is turned off" }
}
