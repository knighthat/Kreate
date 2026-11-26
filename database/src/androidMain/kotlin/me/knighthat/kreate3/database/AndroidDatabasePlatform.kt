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

import android.content.Context
import androidx.room.Room
import okio.Path.Companion.toOkioPath
import okio.Path.Companion.toPath

/** The database of the app in the folder Android keeps databases in. */
fun DatabasePlatform(context: Context): DatabasePlatform = DatabasePlatform(
    databaseFile = context.getDatabasePath(DATABASE_FILE_NAME).toOkioPath(),
    builderOf = { file -> Room.databaseBuilder<AppDatabase>(context, file.toString()) },
)

/** Replaces the database with the file at [source], see [DatabaseBackup.restore]. */
fun DatabaseBackup.Companion.restore(context: Context, source: okio.Path) =
    restore(DatabasePlatform(context), source)
