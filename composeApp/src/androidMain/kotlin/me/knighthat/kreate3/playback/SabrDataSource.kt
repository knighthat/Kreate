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

import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import me.knighthat.kreate3.playback.SabrDataSource.Companion.REOPEN_AFTER
import me.knighthat.kreate3.provider.youtube.SabrSource
import java.io.IOException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Reads a song YouTube sends in parts as it plays (SABR) like a file: the player asks from a byte
 * and gets the bytes after it, see [SabrSource.read]. The address is `sabr://<id>`, the source of
 * the song is found with [sourceOf].
 *
 * The parts are fetched on a thread of their own, a few ahead of the player, and again from where
 * the player was after it left the song unread for [REOPEN_AFTER]. When YouTube stops sending,
 * [failed] hears of it and the read fails: the next read asks for another client.
 *
 * @param failed hears of the song whose parts couldn't be read
 */
@OptIn(UnstableApi::class)
internal class SabrDataSource(
    private val sourceOf: (QueuedSong) -> SabrSource?,
    private val failed: (QueuedSong) -> Unit,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : BaseDataSource(true) {

    private var uri: Uri? = null
    private var song: QueuedSong? = null
    private var source: SabrSource? = null
    private var scope: CoroutineScope? = null
    private var pieces: Channel<ByteArray>? = null
    private var current: ByteArray? = null
    private var offset = 0
    private var remaining = C.LENGTH_UNSET.toLong()
    private var isOpen = false

    /** The byte of the file the next read gives. */
    private var position = 0L
    private var lastReadAt = 0L

    override fun open(dataSpec: DataSpec): Long {
        val song = dataSpec.customData as? QueuedSong
            ?: throw DataSourceException(
                "A song in parts needs its song",
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            )
        val source = sourceOf(song)
            ?: throw DataSourceException(
                "No parts known for ${song.id}",
                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
            )
        transferInitializing(dataSpec)
        uri = dataSpec.uri
        this.song = song
        this.source = source
        position = dataSpec.position

        val total = source.contentLength?.let { it - dataSpec.position }?.coerceAtLeast(0)
        remaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            total != null -> total
            else -> C.LENGTH_UNSET.toLong()
        }
        // Nothing to fetch past the end of the file
        if (remaining != 0L) fetch()
        lastReadAt = now()
        isOpen = true
        transferStarted(dataSpec)
        return remaining
    }

    /** Fetches the parts from [position] on, on a thread of their own. */
    private fun fetch() {
        val source = checkNotNull(source)
        val channel = Channel<ByteArray>(PIECES_AHEAD)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        this.scope = scope
        pieces = channel
        val from = position
        scope.launch {
            try {
                source.read(from).collect { channel.send(it) }
                channel.close()
            } catch (e: CancellationException) {
                channel.cancel(e)
                throw e
            } catch (e: Throwable) {
                channel.close(e)
            }
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT

        // A song left unread for long (a pause) is asked for again where it was: YouTube may have
        // dropped what it kept for the stream meanwhile
        if ((now() - lastReadAt).milliseconds >= REOPEN_AFTER) {
            Logger.i(tag = TAG) {
                "Opening ${song?.id} again at $position, unread for ${(now() - lastReadAt) / 1000} s"
            }
            scope?.cancel()
            current = null
            this.offset = 0
            fetch()
        }

        var piece = current
        if (piece == null || this.offset >= piece.size) {
            piece = next() ?: return C.RESULT_END_OF_INPUT
            current = piece
            this.offset = 0
        }
        var count = minOf(length, piece.size - this.offset)
        if (remaining != C.LENGTH_UNSET.toLong()) count = minOf(count.toLong(), remaining).toInt()
        System.arraycopy(piece, this.offset, buffer, offset, count)
        this.offset += count
        position += count
        if (remaining != C.LENGTH_UNSET.toLong()) remaining -= count
        lastReadAt = now()
        bytesTransferred(count)
        return count
    }

    /** The next piece, `null` once the song is over. */
    private fun next(): ByteArray? {
        val channel = checkNotNull(pieces) { "Read before open" }
        val result = runBlocking { channel.receiveCatching() }
        if (result.isSuccess) return result.getOrThrow()
        val cause = result.exceptionOrNull() ?: return null
        song?.let {
            Logger.w(cause, TAG) { "The parts of ${it.id} stopped: ${cause.message}" }
            failed(it)
        }
        throw cause as? IOException ?: IOException(cause.message, cause)
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        try {
            scope?.cancel()
        } finally {
            scope = null
            pieces = null
            source = null
            current = null
            offset = 0
            uri = null
            song = null
            if (isOpen) {
                isOpen = false
                transferEnded()
            }
        }
    }

    companion object {
        /** The address scheme of a song in parts. */
        const val SCHEME = "sabr"

        /** Pieces of about 170 kB fetched before the player asks for them. */
        private const val PIECES_AHEAD = 3

        /** Milliseconds a song may stay unread before its parts are asked for again. */
        private val REOPEN_AFTER = 30.seconds
        private const val TAG = "SabrDataSource"
    }
}
