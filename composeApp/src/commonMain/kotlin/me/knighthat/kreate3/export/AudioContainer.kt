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

/**
 * The kind of file a song is, told by how it starts: a server sends whatever it has, and what
 * it says the type is can't be relied on.
 *
 * @property extension of a file of this kind
 */
enum class AudioContainer(val extension: String) {
    MP4("m4a"),
    WEBM("webm"),
    MATROSKA("mka"),

    /** Opus in Ogg. */
    OPUS("opus"),

    /** Anything else in Ogg, like Vorbis. */
    OGG("ogg"),
    MP3("mp3"),
    AAC("aac"),
    FLAC("flac"),
    WAV("wav"),
    AIFF("aiff"),
    WMA("wma"),
    WAVPACK("wv"),
    APE("ape"),
    DSF("dsf"),
    MUSEPACK("mpc"),
}

/** A file's first bytes, enough to tell its kind and the codec of a Matroska or Ogg one. */
const val CONTAINER_HEADER_BYTES = 64 * 1024

/** The size of the header of an ID3 tag, which holds the tag's size. */
private const val ID3_HEADER = 10

/** @return the kind of the file starting with [header], `null` when it isn't a known one */
fun audioContainerOf(header: ByteArray): AudioContainer? = when {
    header.has("ftyp", at = 4) -> AudioContainer.MP4
    // The EBML header of Matroska and of WebM, which says it is one
    header.startsWith(0x1A, 0x45, 0xDF, 0xA3) ->
        if (header.contains("webm", within = 64))
            AudioContainer.WEBM
        else
            AudioContainer.MATROSKA

    header.has("OggS") ->
        if (header.contains("OpusHead", within = 64))
            AudioContainer.OPUS
        else
            AudioContainer.OGG

    header.has("fLaC") -> AudioContainer.FLAC
    header.has("RIFF") && header.has("WAVE", at = 8) -> AudioContainer.WAV
    header.has("FORM") && header.has("AIF", at = 8) -> AudioContainer.AIFF
    header.startsWith(0x30, 0x26, 0xB2, 0x75) -> AudioContainer.WMA
    header.has("wvpk") -> AudioContainer.WAVPACK
    header.has("MAC ") -> AudioContainer.APE
    header.has("DSD ") -> AudioContainer.DSF
    header.has("MPCK") || header.has("MP+") -> AudioContainer.MUSEPACK
    // A tag in front of MP3, now and then of FLAC
    header.has("ID3") ->
        if (header.has("fLaC", at = id3Length(header)))
            AudioContainer.FLAC
        else
            AudioContainer.MP3

    else -> mpegContainerOf(header)
}

/** Whether the Matroska or WebM file starting with [header] holds Opus. */
fun holdsOpus(header: ByteArray): Boolean = header.contains("A_OPUS", within = header.size)

/** MP3 and bare AAC start with a frame: eleven or twelve set bits, then the layer. */
private fun mpegContainerOf(header: ByteArray): AudioContainer? {
    if (header.size < 2 || header[0] != 0xFF.toByte()) return null
    val second = header[1].toInt() and 0xFF
    return when {
        // ADTS, its layer is always 0
        second and 0xF6 == 0xF0 -> AudioContainer.AAC
        second and 0xE0 == 0xE0 && second and 0x06 != 0 -> AudioContainer.MP3
        else -> null
    }
}

/** The bytes the ID3 tag starting [header] takes, its size is written 7 bits to a byte. */
private fun id3Length(header: ByteArray): Int {
    if (header.size < ID3_HEADER) return header.size
    val size = (6 until ID3_HEADER).fold(0) { total, index ->
        (total shl 7) or (header[index].toInt() and 0x7F)
    }
    return ID3_HEADER + size
}

private fun ByteArray.startsWith(vararg bytes: Int): Boolean =
    size >= bytes.size && bytes.indices.all { this[it] == bytes[it].toByte() }

private fun ByteArray.has(text: String, at: Int = 0): Boolean =
    at >= 0 && at <= size - text.length &&
            text.indices.all { this[at + it] == text[it].code.toByte() }

/** Whether [text] starts somewhere in the first [within] bytes. */
private fun ByteArray.contains(text: String, within: Int): Boolean =
    (0 until minOf(within, size)).any { has(text, it) }
