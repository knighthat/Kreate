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

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/** Larger than any packet of Opus, for a track that doesn't say its largest. */
private const val PACKET_BYTES = 256 * 1024

/**
 * Writes the Opus audio of [source], a WebM or Matroska file, into [target] as an Ogg file. The
 * audio is moved as it is, nothing is encoded again; the tags and pictures of [source] aren't.
 *
 * @throws IOException when [source] has no Opus audio or can't be read
 */
@RequiresApi(29)
internal fun remuxToOgg(source: File, target: File) {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(source.path)
        val track = (0 until extractor.trackCount).firstOrNull {
            extractor.getTrackFormat(it)
                .getString(MediaFormat.KEY_MIME) == MediaFormat.MIMETYPE_AUDIO_OPUS
        } ?: throw IOException("No Opus audio in the file")
        val format = extractor.getTrackFormat(track)
        extractor.selectTrack(track)

        val muxer = MediaMuxer(target.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG)
        try {
            val output = muxer.addTrack(format)
            muxer.start()
            val size = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE))
                maxOf(format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE), PACKET_BYTES)
            else
                PACKET_BYTES
            val buffer = ByteBuffer.allocate(size)
            val info = MediaCodec.BufferInfo()
            while (true) {
                val read = extractor.readSampleData(buffer, 0)
                if (read < 0) break
                // Every packet of Opus can be played from
                info.set(0, read, extractor.sampleTime, MediaCodec.BUFFER_FLAG_KEY_FRAME)
                muxer.writeSampleData(output, buffer, info)
                extractor.advance()
            }
            // Writes the end of the file, a failure here leaves it unusable
            muxer.stop()
        } finally {
            muxer.release()
        }
    } finally {
        extractor.release()
    }
}
