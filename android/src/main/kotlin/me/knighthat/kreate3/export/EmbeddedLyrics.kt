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

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import co.touchlab.kermit.Logger
import com.kyant.taglib.TagLib
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads the lyrics tag of the files of songs on the device with TagLib (`USLT` of ID3, `LYRICS` of
 * Vorbis comments and FLAC, `©lyr` of MP4). The pictures of the file aren't read.
 */
class EmbeddedLyrics(private val resolver: ContentResolver) {

    constructor(context: Context) : this(context.contentResolver)

    /**
     * The lyrics tag of the file of the device song [songId] as it is written, `null` when the
     * song or the tag isn't there or the file can't be read.
     */
    suspend fun read(songId: String): String? {
        val id = songId.toLongOrNull() ?: return null
        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
        return withContext(Dispatchers.IO) {
            try {
                resolver.openFileDescriptor(uri, "r")?.use {
                    // TagLib closes the descriptor it is given
                    TagLib.getMetadataPropertyValues(it.dup().detachFd(), TagKeys.LYRICS)
                        ?.firstOrNull { text -> text.isNotBlank() }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't read the lyrics tag of song $songId" }
                null
            }
        }
    }

    private companion object {

        const val TAG = "EmbeddedLyrics"
    }
}
