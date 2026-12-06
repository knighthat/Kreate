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

@file:OptIn(UnstableApi::class)

package me.knighthat.kreate3.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import co.touchlab.kermit.Logger
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.tanh

/**
 * How much louder or quieter each song is to play, in dB, for [LoudnessGainProcessor]. The
 * [LoudnessNormalizer] writes it from the main thread, the processor reads it on the playback
 * thread while it makes the sound.
 */
class LoudnessGains {

    private val dbs = ConcurrentHashMap<String, Float>()

    /** While `false` every song plays as it is. */
    @Volatile
    var enabled = true

    fun set(songId: String, db: Float) {
        dbs[songId] = db
    }

    fun remove(songId: String) {
        dbs.remove(songId)
    }

    /** Forgets every song but [songIds]. */
    fun retain(songIds: Set<String>) {
        dbs.keys.retainAll(songIds)
    }

    /**
     * The dB to change the samples of [songId] by: `0` for a sound that isn't a song's or while
     * levelling is off, [Float.NEGATIVE_INFINITY] (silence) for a song whose gain isn't known yet.
     */
    fun dbFor(songId: String?): Float = when {
        songId == null || !enabled -> 0f
        else -> dbs[songId] ?: Float.NEGATIVE_INFINITY
    }
}

/** The factor that changes the level by [db], `0` for silence. */
fun dbToFactor(db: Float): Float = if (db == Float.NEGATIVE_INFINITY) 0f else 10f.pow(db / 20f)

/** Where a boosted sound starts to be bent instead of clipped, of full scale. */
private const val KNEE = 0.89f

/**
 * [sample], from -1 to 1 and already boosted, kept under full scale: left alone up to the knee,
 * then bent smoothly towards 1, so a boosted peak never clips.
 */
fun softLimit(sample: Float): Float {
    val magnitude = abs(sample)
    if (magnitude <= KNEE) return sample

    val bent = KNEE + (1f - KNEE) * tanh((magnitude - KNEE) / (1f - KNEE))
    return if (sample < 0f) -bent else bent
}

/**
 * Changes the loudness of the song the sound belongs to, in the sound itself, so the change starts
 * with the song's first sample. A volume set on the player when the song changes comes after the
 * output's buffers, which an optical output or Bluetooth makes long enough to hear: the first
 * moments of a loud song played at the quiet song's level.
 *
 * [songId] is set before every buffer, by the renderer that knows which song it came from. A song
 * whose gain isn't in [gains] yet is silent until it is. A gain that changes during a song, as a
 * setting does, takes the length of one buffer to get there. 16, 24 and 32-bit and float sound,
 * other sound passes untouched (and is logged).
 */
class LoudnessGainProcessor(private val gains: LoudnessGains) : BaseAudioProcessor() {

    /** The song the next buffer belongs to, `null` for one that isn't a song's. */
    @Volatile
    var songId: String? = null

    private var lastSongId: String? = null
    private var lastFactor = 1f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding in HANDLED_ENCODINGS) return inputAudioFormat

        Logger.w(tag = TAG) { "Not levelling sound of encoding ${inputAudioFormat.encoding}" }
        return AudioFormat.NOT_SET
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        lastSongId = null
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        // The sink drains the pipeline with the shared empty buffer. Until real sound came in, so
        // does our own output, and putting a buffer into itself throws
        if (!inputBuffer.hasRemaining()) return

        val song = songId
        val target = dbToFactor(gains.dbFor(song))
        // A new song starts at its own level, never ramped from the last one's
        val start = if (song == lastSongId) lastFactor else target
        if (song != lastSongId) {
            Logger.d(tag = TAG) { "First sound of $song, changed by ${gains.dbFor(song)} dB" }
        }
        lastSongId = song
        lastFactor = target

        val output = replaceOutputBuffer(inputBuffer.remaining())
        if (start == 1f && target == 1f) {
            output.put(inputBuffer)
        } else {
            val channels = inputAudioFormat.channelCount
            val frames = inputBuffer.remaining() / (inputAudioFormat.bytesPerFrame)
            val boosting = start > 1f || target > 1f
            for (frame in 0 until frames) {
                val factor = start + (target - start) * (frame + 1) / frames
                repeat(channels) {
                    when (inputAudioFormat.encoding) {
                        C.ENCODING_PCM_FLOAT -> {
                            val scaled = inputBuffer.getFloat() * factor
                            output.putFloat(if (boosting) softLimit(scaled) else scaled)
                        }

                        C.ENCODING_PCM_16BIT -> {
                            val scaled = inputBuffer.getShort() / 32768f * factor
                            val limited = if (boosting) softLimit(scaled) else scaled
                            output.putShort(toInt(limited, 32767).coerceIn(-32768, 32767).toShort())
                        }

                        C.ENCODING_PCM_24BIT -> {
                            // Little endian, three bytes, sign in the last
                            val b0 = inputBuffer.get().toInt() and 0xFF
                            val b1 = inputBuffer.get().toInt() and 0xFF
                            val b2 = inputBuffer.get().toInt()
                            val sample = (b2 shl 16) or (b1 shl 8) or b0
                            val scaled = sample / 8388608f * factor
                            val limited = if (boosting) softLimit(scaled) else scaled
                            val out = toInt(limited, 8388607).coerceIn(-8388608, 8388607)
                            output.put(out.toByte())
                            output.put((out shr 8).toByte())
                            output.put((out shr 16).toByte())
                        }

                        else -> {
                            // 32-bit
                            val scaled = (inputBuffer.getInt() / 2147483648.0 * factor).toFloat()
                            val limited = if (boosting) softLimit(scaled) else scaled
                            output.putInt(
                                (limited.toDouble() * 2147483647.0).roundToLong()
                                    .coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())
                                    .toInt()
                            )
                        }
                    }
                }
            }
        }
        output.flip()
    }

    private fun toInt(sample: Float, fullScale: Int): Int = (sample * fullScale).roundToInt()

    private companion object {

        const val TAG = "LoudnessGainProcessor"

        val HANDLED_ENCODINGS = setOf(
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_24BIT, C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT
        )
    }
}
