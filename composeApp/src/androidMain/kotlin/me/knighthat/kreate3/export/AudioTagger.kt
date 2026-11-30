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

package me.knighthat.kreate3.export

import java.io.File
import java.io.IOException

/**
 * Reads and writes the tags of audio files. Bound by the app that exports songs, so the others
 * don't carry the library doing it. Both block, call them off the main thread.
 */
interface AudioTagger {

    /** @throws IOException when the tags of [file] can't be read */
    fun read(file: File): FileTags

    /**
     * Replaces every tag of [file] with [properties]: pass back what [read] gave of the ones to
     * keep.
     *
     * @param pictures replaces every picture of the file, `null` leaves them as they are
     * @throws IOException when the file can't be written
     */
    fun write(file: File, properties: Map<String, List<String>>, pictures: List<TagPicture>?)
}
