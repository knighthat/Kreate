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

package me.knighthat.kreate3

import me.knighthat.kreate3.scrobble.LastFmOff
import me.knighthat.kreate3.update.AutoUpdateOff
import org.koin.dsl.module

/**
 * What only the foss build has: no updating itself, its Auto update mode kept off, and no
 * Last.fm, kept off too.
 */
val platformModule = module {
    single(createdAtStart = true) { AutoUpdateOff(get()) }
    single(createdAtStart = true) { LastFmOff(get(), get()) }
}
