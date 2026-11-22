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

package me.knighthat.kreate3.database

import androidx.room.RoomDatabase
import okio.Path

/**
 * What the platform gives the database: the file it lives in and how Room builds a database of a
 * file. Make one with `DatabasePlatform(context)` on Android, or with a path on the JVM, and
 * bind it before [databaseModule].
 */
class DatabasePlatform internal constructor(
    internal val databaseFile: Path,
    internal val builderOf: (Path) -> RoomDatabase.Builder<AppDatabase>,
)
