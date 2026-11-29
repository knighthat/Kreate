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

package me.knighthat.kreate3.database.model

/**
 * What a list asks of one thing its items can be, e.g. bookmarked.
 */
enum class Requirement {
    /** Items show whether they are or not. */
    NEUTRAL,

    /** Only the items that are. */
    MUST_HAVE,

    /** Only the items that aren't. */
    MUST_NOT_HAVE;

    /** The requirement after a tap on its chip: neutral → must have → must not have → neutral. */
    fun next(): Requirement = when (this) {
        NEUTRAL -> MUST_HAVE
        MUST_HAVE -> MUST_NOT_HAVE
        MUST_NOT_HAVE -> NEUTRAL
    }

    /** Whether an item shows, where [has] says whether it is what is asked about. */
    fun keeps(has: Boolean): Boolean = when (this) {
        NEUTRAL -> true
        MUST_HAVE -> has
        MUST_NOT_HAVE -> !has
    }
}
