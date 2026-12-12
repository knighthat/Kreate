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

package me.knighthat.kreate3.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class LoudnessGainProcessorTest {

    private val gains = LoudnessGains()
    private val processor = LoudnessGainProcessor(gains).apply {
        configure(AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        flush(AudioProcessor.StreamMetadata.DEFAULT)
    }

    private fun run(vararg samples: Short): List<Int> {
        val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach { input.putShort(it) }
        input.flip()
        processor.queueInput(input)
        val output = processor.output
        return List(output.remaining() / 2) { output.getShort().toInt() }
    }

    @Test
    fun emptyInputBeforeAnySoundChangesNothing() {
        // The sink drains the pipeline with the shared empty buffer, before any sound came in
        processor.songId = null
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertFalse(processor.output.hasRemaining())

        processor.songId = "a"
        gains.set("a", 0f)
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertFalse(processor.output.hasRemaining())
    }

    @Test
    fun soundThatIsNoSongsPassesAsItIs() {
        processor.songId = null
        assertEquals(listOf(1000, -1000), run(1000, -1000))
    }

    @Test
    fun emptyInputBeforeAnySoundIsTaken() {
        // The processor before it may have nothing yet, like one trimming the start of a song
        processor.queueInput(AudioProcessor.EMPTY_BUFFER)
        assertEquals(0, processor.output.remaining())
    }

    @Test
    fun songWithoutGainYetIsSilent() {
        processor.songId = "a"
        assertEquals(listOf(0, 0), run(1000, -1000))
    }

    @Test
    fun cutScalesTheSamples() {
        gains.set("a", -6.0206f)
        processor.songId = "a"
        val out = run(10_000, -10_000)
        assertEquals(5000.0, out[0].toDouble(), 5.0)
        assertEquals(-5000.0, out[1].toDouble(), 5.0)
    }

    @Test
    fun boostNeverClips() {
        gains.set("a", 6f)
        processor.songId = "a"
        val out = run(30_000, -30_000, 32_767)
        assertTrue(out.all { it in -32_768..32_767 })
        assertTrue(out[0] > 30_000)
    }

    @Test
    fun levellingOffPlaysEverySongAsItIs() {
        gains.set("a", -20f)
        gains.enabled = false
        processor.songId = "a"
        assertEquals(listOf(1000), run(1000))
    }

    @Test
    fun newSongStartsAtItsOwnGainFromItsFirstSample() {
        gains.set("quiet", 6f)
        gains.set("loud", -12f)
        processor.songId = "quiet"
        run(1000, 1000)
        processor.songId = "loud"
        // Not ramped down from the quiet song's boost: the first sample is already cut
        val first = run(10_000, 10_000, 10_000, 10_000)[0]
        assertEquals(2512.0, first.toDouble(), 10.0)
    }

    @Test
    fun gainChangedDuringASongRampsToIt() {
        gains.set("a", 0f)
        processor.songId = "a"
        run(10_000, 10_000)
        gains.set("a", -20f)
        val out = run(10_000, 10_000, 10_000, 10_000)
        assertTrue(out[0] > out[3])
        assertEquals(1000.0, out[3].toDouble(), 5.0)
    }

    @Test
    fun otherEncodingsAreLeftAlone() {
        val other = LoudnessGainProcessor(gains)
        other.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_8BIT))
        assertFalse(other.isActive)
    }

    @Test
    fun twentyFourBitSoundIsChangedToo() {
        val p24 = LoudnessGainProcessor(gains)
        p24.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_24BIT))
        p24.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertTrue(p24.isActive)
        gains.set("a", -6.0206f)
        p24.songId = "a"
        // 4_000_000 and -4_000_000, little endian
        fun bytes(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte())
        val input = ByteBuffer.allocateDirect(6).order(ByteOrder.nativeOrder())
        input.put(bytes(4_000_000)).put(bytes(-4_000_000)).flip()
        p24.queueInput(input)
        val out = p24.output
        fun read(): Int {
            val b0 = out.get().toInt() and 0xFF
            val b1 = out.get().toInt() and 0xFF
            val b2 = out.get().toInt()
            return (b2 shl 16) or (b1 shl 8) or b0
        }
        assertEquals(2_000_000.0, read().toDouble(), 2_000.0)
        assertEquals(-2_000_000.0, read().toDouble(), 2_000.0)
    }

    @Test
    fun thirtyTwoBitSoundIsChangedToo() {
        val p32 = LoudnessGainProcessor(gains)
        p32.configure(AudioFormat(48_000, 1, C.ENCODING_PCM_32BIT))
        p32.flush(AudioProcessor.StreamMetadata.DEFAULT)
        gains.set("a", -6.0206f)
        p32.songId = "a"
        val input = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder())
        input.putInt(1_000_000_000).flip()
        p32.queueInput(input)
        assertEquals(500_000_000.0, p32.output.getInt().toDouble(), 500_000.0)
    }

    @Test
    fun softLimitKeepsUnderFullScale() {
        assertEquals(0.5f, softLimit(0.5f), 0f)
        assertTrue(softLimit(3f) <= 1f)
        assertTrue(softLimit(-3f) >= -1f)
        assertEquals(-softLimit(1.4f), softLimit(-1.4f), 0f)
    }

    @Test
    fun dbToFactorSilencesMinusInfinity() {
        assertEquals(0f, dbToFactor(Float.NEGATIVE_INFINITY), 0f)
        assertEquals(0.5f, dbToFactor(-6.0206f), 0.001f)
    }
}
