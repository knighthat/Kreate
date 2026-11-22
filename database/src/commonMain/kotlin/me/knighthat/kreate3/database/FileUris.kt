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

import com.eygraber.uri.Uri
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/**
 * The `file:` address of the file at this absolute path, like `Uri.fromFile` did.
 */
fun Path.toFileUri(): Uri = Uri.Builder().scheme("file").authority("").path(toString()).build()

/**
 * The path a `file:` address points at, `null` for any other kind of address.
 */
fun Uri.toFilePathOrNull(): Path? =
    if (scheme == "file") path?.takeIf { it.isNotEmpty() }?.toPath() else null

/** Whether [path] is an existing regular file. */
fun FileSystem.isFile(path: Path): Boolean = metadataOrNull(path)?.isRegularFile == true

/** Whether [path] is an existing folder. */
fun FileSystem.isDirectory(path: Path): Boolean = metadataOrNull(path)?.isDirectory == true

/** The size of the file at [path] in bytes, `0` when there is none. */
fun FileSystem.sizeOf(path: Path): Long = metadataOrNull(path)?.size ?: 0L
