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

import android.os.ParcelFileDescriptor
import com.kyant.taglib.Picture
import com.kyant.taglib.TagLib
import java.io.File
import java.io.IOException

/**
 * [AudioTagger] over TagLib. Each call hands TagLib a descriptor of its own, which it closes.
 */
class TagLibTagger : AudioTagger {

    override fun read(file: File): FileTags {
        val metadata = file.descriptor(ParcelFileDescriptor.MODE_READ_ONLY) {
            TagLib.getMetadata(it, readPictures = true)
        } ?: throw IOException("TagLib can't read the file")
        return FileTags(
            properties = metadata.propertyMap.mapValues { it.value.toList() },
            pictures = metadata.pictures.map {
                TagPicture(it.data, it.mimeType, it.pictureType, it.description)
            },
        )
    }

    override fun write(
        file: File,
        properties: Map<String, List<String>>,
        pictures: List<TagPicture>?,
    ) {
        val values = HashMap<String, Array<String>>()
        properties.forEach { (key, value) -> values[key] = value.toTypedArray() }
        val saved = file.descriptor(ParcelFileDescriptor.MODE_READ_WRITE) {
            TagLib.savePropertyMap(it, values)
        }
        if (!saved) throw IOException("TagLib can't write the tags")

        if (pictures == null) return
        val covers = pictures.map {
            Picture(it.data, it.description, it.type, it.mimeType)
        }.toTypedArray()
        val pictured = file.descriptor(ParcelFileDescriptor.MODE_READ_WRITE) {
            TagLib.savePictures(it, covers)
        }
        if (!pictured) throw IOException("TagLib can't write the pictures")
    }

    private fun <T> File.descriptor(mode: Int, use: (Int) -> T): T =
        ParcelFileDescriptor.open(this, mode).use { use(it.dup().detachFd()) }
}
