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
package me.knighthat.kreate3.provider.youtube

import co.touchlab.kermit.Logger
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrBootstrap
import com.metrolist.innertubex.sabr.SabrChunk
import com.metrolist.innertubex.sabr.SabrProtocolException
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flow
import okio.IOException

/**
 * A song YouTube sends in parts as the player's position moves on (SABR), not as a file to ask
 * ranges of. The parts are the file's own bytes in order, so [read] hands out the file from any
 * byte, like a range request would.
 *
 * A PO token is only asked for once the song is playing ([poToken], see the library's late
 * token): the first minute plays without one.
 *
 * @param poToken makes the PO token of the stream, `null` when none can be made
 */
@OptIn(ExperimentalSabrApi::class)
class SabrSource internal constructor(
    private val client: HttpClient,
    private val bootstrap: SabrBootstrap,
    private val poToken: suspend () -> ByteArray?,
    private val logger: InnerTubeLogger = InnerTubeLogger.NONE,
) {

    /** Size of the whole file in bytes, `null` when YouTube didn't say. */
    val contentLength: Long?
        get() = bootstrap.contentLengthBytes

    /** Where the file's parts are, known once its header was read. */
    @Volatile
    private var index: ClusterIndex? = null

    @Volatile
    private var hasNoIndex = false

    /**
     * The file from [position] on, in pieces.
     *
     * @throws SabrReadException when YouTube stopped sending, with the reason
     */
    fun read(position: Long): Flow<ByteArray> = flow {
        val startMs = if (position > 0) startTimeOf(position) else 0L
        Logger.d(tag = TAG) {
            "Reading ${bootstrap.videoId} from byte $position, stream from $startMs ms, " +
                    "PO token: ${if (bootstrap.poToken == null) "late" else "in the request"}"
        }
        // The next byte to hand out
        var next = position
        try {
            stream(startMs).collect { chunk ->
                if (chunk.isInitialization) learn(chunk.data)
                val end = chunk.endRangeExclusive
                if (end <= next) return@collect
                if (chunk.startRange > next) {
                    throw SabrReadException("A part is missing: got ${chunk.startRange}, wanted $next")
                }
                val from = (next - chunk.startRange).toInt()
                if (next == position) {
                    Logger.d(tag = TAG) { "First bytes of ${bootstrap.videoId} at $position" }
                }
                emit(if (from == 0) chunk.data else chunk.data.copyOfRange(from, chunk.data.size))
                next = end
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SabrReadException) {
            throw e
        } catch (e: SabrProtocolException) {
            throw SabrReadException("YouTube stopped sending: ${e.message}", e)
        } catch (e: IOException) {
            throw SabrReadException("Couldn't read the song from YouTube: ${e.message}", e)
        }
    }

    private fun stream(startMs: Long): Flow<SabrChunk> =
        SabrAudioStream(
            httpClient = client,
            bootstrap = bootstrap,
            initialPlayerTimeMs = startMs,
            logger = logger,
            tokenSupplier = poToken,
        ).chunks()

    /**
     * Where to start the stream to have the byte at [position], a little before the cluster it
     * is in: the parts before it are skipped. Without the index, the start of the song.
     */
    private suspend fun startTimeOf(position: Long): Long {
        if (index == null && !hasNoIndex) {
            try {
                stream(0).firstOrNull { it.isInitialization }?.let { learn(it.data) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't read the header of ${bootstrap.videoId}" }
            }
            if (index == null) hasNoIndex = true
        }
        val cluster = index?.clusterAt(position) ?: return 0L
        return (cluster.timeMs - 1).coerceAtLeast(0L)
    }

    private fun learn(header: ByteArray) {
        if (index != null) return
        index = ClusterIndex.of(header, bootstrap.mimeType)
        Logger.d(tag = TAG) {
            "Header of ${bootstrap.videoId}: ${header.size} bytes, ${index?.clusters?.size ?: 0} clusters"
        }
    }

    private companion object {
        const val TAG = "SabrSource"
    }
}

/** YouTube stopped sending a SABR song, or sent it with a part missing. */
class SabrReadException(message: String, cause: Throwable? = null) : IOException(message, cause)
