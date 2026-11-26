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

import androidx.lifecycle.SavedStateHandle
import com.eygraber.uri.Uri
import com.eygraber.uri.toKmpUri
import me.knighthat.kreate3.ui.navigation.OPENED_NAME
import me.knighthat.kreate3.ui.navigation.OPENED_PICTURE

/**
 * What the card or row an artist or album was opened from showed of it, see
 * [me.knighthat.kreate3.ui.navigation.artistRoute] and
 * [me.knighthat.kreate3.ui.navigation.albumRoute]. Its page shows it until it has its own.
 *
 * @property picture the picture as the card loaded it, the page's picture grows from it
 */
data class OpenedItem(val name: String?, val picture: Uri?)

/** The [OpenedItem] in the arguments of a screen, nothing when opened by id alone. */
fun SavedStateHandle.openedItem(): OpenedItem =
    OpenedItem(get<String>(OPENED_NAME), get<String>(OPENED_PICTURE)?.toKmpUri())
