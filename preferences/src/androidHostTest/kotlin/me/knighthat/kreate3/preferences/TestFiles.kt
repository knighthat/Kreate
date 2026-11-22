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

package me.knighthat.kreate3.preferences

import okio.FileSystem
import okio.Path
import kotlin.uuid.Uuid

// Shorthands over okio for the tests' files, named like the java.io ones they replace

/** A new empty folder in the system's temporary one. */
fun tempDirectory(prefix: String): Path =
    (FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "$prefix-${Uuid.random()}")
        .also { FileSystem.SYSTEM.createDirectories(it) }

val Path.isFile: Boolean get() = FileSystem.SYSTEM.metadataOrNull(this)?.isRegularFile == true

val Path.isDirectory: Boolean get() = FileSystem.SYSTEM.metadataOrNull(this)?.isDirectory == true

fun Path.exists(): Boolean = FileSystem.SYSTEM.exists(this)

fun Path.length(): Long = FileSystem.SYSTEM.metadata(this).size ?: 0L

fun Path.mkdirs() = FileSystem.SYSTEM.createDirectories(this)

fun Path.deleteRecursively() = FileSystem.SYSTEM.deleteRecursively(this)

fun Path.delete() = FileSystem.SYSTEM.delete(this, mustExist = false)

fun Path.readBytes(): ByteArray = FileSystem.SYSTEM.read(this) { readByteArray() }

fun Path.readText(): String = FileSystem.SYSTEM.read(this) { readUtf8() }

fun Path.writeBytes(bytes: ByteArray) {
    parent?.let(FileSystem.SYSTEM::createDirectories)
    FileSystem.SYSTEM.write(this) { write(bytes) }
}

fun Path.writeText(text: String) = writeBytes(text.encodeToByteArray())

/** The files and folders directly in this folder, none for a missing one. */
fun Path.listFiles(): List<Path> = FileSystem.SYSTEM.listOrNull(this).orEmpty()

fun Path.copyRecursively(target: Path) {
    FileSystem.SYSTEM.createDirectories(target)
    FileSystem.SYSTEM.listRecursively(this).forEach {
        val to = target / it.relativeTo(this).toString()
        if (it.isDirectory) FileSystem.SYSTEM.createDirectories(to) else FileSystem.SYSTEM.copy(
            it,
            to
        )
    }
}
