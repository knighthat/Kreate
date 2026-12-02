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

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import me.knighthat.kreate3.database.model.SongFormat
import me.knighthat.kreate3.database.repository.SongRepository
import me.knighthat.kreate3.provider.opensubsonic.RAW_FORMAT
import me.knighthat.kreate3.source.local.REFERENCE_LUFS

/** Quietest a loud song is made, in dB. */
private const val MAX_CUT_DB = 24f

/** Loudest a quiet song is made, in dB. A boost can distort, so it stops well short of the cut. */
private const val MAX_BOOST_DB = 6f

/**
 * How many dB to change the volume by so a song with [gain] plays at [targetLufs], `0` when the
 * gain isn't known. A gain is the song's loudness over [REFERENCE_LUFS], positive for a louder
 * song; a song louder than the target is cut, a quieter one is boosted, up to [MAX_BOOST_DB].
 */
fun normalizationDb(gain: Float?, targetLufs: Float = REFERENCE_LUFS.toFloat()): Float =
    if (gain == null)
        0f
    else
        ((targetLufs - REFERENCE_LUFS).toFloat() - gain).coerceIn(-MAX_CUT_DB, MAX_BOOST_DB)

/**
 * The gain, over [REFERENCE_LUFS], of a song whose [replayGain] brings it to [taggedLufs]: a
 * ReplayGain of `-7.5` against -18 LUFS is a song at -10.5 LUFS, `3.5` over -14 LUFS.
 */
fun replayGainLoudness(replayGain: Float, taggedLufs: Int): Float =
    (taggedLufs - REFERENCE_LUFS).toFloat() - replayGain

/**
 * Evens out the loudness of songs by telling the player's [LoudnessGainProcessor], through
 * [gains], how much to change each song by. The processor changes the sound itself, from the
 * song's first sample, so it doesn't matter how long the output (an optical link, Bluetooth) holds
 * the sound before it is heard. The gain comes from the formats of the song, so a song that hasn't
 * been measured plays as it is. A song not stored yet has its formats in [formats] until it is,
 * they are looked up there first, so the gain is known as soon as the song loads instead of once
 * it is stored.
 *
 * The processor reaches the first sample of the next song before the player says the song has
 * changed, so the gains of the songs before and after the one playing are read ahead, from the
 * database and the formats in memory, and given to it in advance. A song whose gain isn't known
 * yet (a jump, the first song) is silent until it is.
 *
 * Songs are brought to [targetLufs]. OpenSubsonic's gain is the server's ReplayGain, read against
 * [replayGainLufs]. While [enabled] is off every song plays as it is. The settings are followed
 * while playing, a change applies to the song playing at once.
 *
 * Use it on the main thread, [scope] has to run there. Call [release] with the player.
 */
@OptIn(UnstableApi::class)
class LoudnessNormalizer(
    private val player: ExoPlayer,
    private val gains: LoudnessGains,
    private val songs: SongRepository,
    private val formats: SongFormatRecorder,
    private val enabled: StateFlow<Boolean>,
    private val targetLufs: StateFlow<Float>,
    private val replayGainLufs: StateFlow<Int>,
    private val scope: CoroutineScope,
) : Player.Listener {

    private var following: Job? = null

    /** The song playing. */
    private var songId: String? = null

    /** The format of the song playing that holds its gain. */
    private var gainFormat: SongFormat? = null

    /** The song playing and the change last logged for it, so a repeated one isn't logged again. */
    private var logged: Pair<String, Float?>? = null

    /** Whether the gain of the song playing is known, or it has none. It is silent until it is. */
    private var gainKnown = true

    /**
     * Gain formats of the songs before and after the one playing, `null` for a song with none,
     * read ahead of their turn. Changed on the main thread only.
     */
    private val readAhead = HashMap<String, SongFormat?>()
    private var readingAhead: Job? = null
    private val settings = scope.launch {
        combine(enabled, targetLufs, replayGainLufs) { _, _, _ -> }.collect { apply() }
    }

    init {
        player.addListener(this)
        follow(player.currentMediaItem)
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = follow(mediaItem)

    override fun onTimelineChanged(timeline: Timeline, reason: Int) = readAhead()

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = readAhead()

    override fun onRepeatModeChanged(repeatMode: Int) = readAhead()

    fun release() {
        player.removeListener(this)
        following?.cancel()
        readingAhead?.cancel()
        settings.cancel()
    }

    private fun follow(item: MediaItem?) {
        following?.cancel()
        val id = item?.mediaId
        songId = id
        // Never the last song's gain, the one of this song when it's in memory already: kept
        // while it isn't stored, or read ahead of its turn
        val pending = id?.let { gainFormatOf(formats.pendingFormatsOf(it)) }
        gainKnown = id == null || pending != null || id in readAhead
        gainFormat = pending ?: id?.let { readAhead[it] }
        apply()
        readAhead()

        id ?: return
        following = scope.launch {
            try {
                // Its formats move from memory to the database once it is stored, for a moment
                // it has neither: a gain found stays until another one is
                merge(
                    songs.formatsOf(id).map { it to true },
                    formats.pendingFormats(id).map { it to false },
                ).collect { (found, fromDatabase) ->
                    val format = gainFormatOf(found)
                    if (format != null) gainFormat = format
                    // Memory without a gain doesn't tell, the database may still have one
                    if (format != null || fromDatabase) {
                        gainKnown = true
                        apply()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't read the gain of $id" }
                // Never left silent
                gainKnown = true
                apply()
            }
        }
    }

    /**
     * Reads the gains of the songs before and after the one playing into [readAhead] and follows
     * them, so the processor has them when their turn comes. The ones of other songs are dropped.
     */
    private fun readAhead() {
        readingAhead?.cancel()
        val ids = listOf(player.previousMediaItemIndex, player.nextMediaItemIndex)
            .filter { it != C.INDEX_UNSET }
            .map { player.getMediaItemAt(it).mediaId }
            .toSet()
        readAhead.keys.retainAll(ids)
        apply()
        if (ids.isEmpty()) return

        readingAhead = scope.launch {
            ids.forEach { id ->
                launch {
                    try {
                        // As the song playing is followed: a song not stored yet has its formats
                        // in memory, which don't tell when they have no gain
                        merge(
                            songs.formatsOf(id).map { it to true },
                            formats.pendingFormats(id).map { it to false },
                        ).collect { (found, fromDatabase) ->
                            val format = gainFormatOf(found)
                            if (format != null) {
                                readAhead[id] = format
                            } else if (fromDatabase) {
                                if (id !in readAhead) readAhead[id] = null
                            } else {
                                return@collect
                            }
                            apply()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Logger.w(e, TAG) { "Couldn't read the gain of $id ahead" }
                    }
                }
            }
        }
    }

    private fun gainFormatOf(formats: List<SongFormat>): SongFormat? =
        formats.firstOrNull { it.gain != null }

    /** How many dB to change a song with the gain in [format] by, with the settings as they are. */
    private fun dbOf(format: SongFormat?): Float {
        val gain = format?.gain?.let {
            if (format.tag == RAW_FORMAT) replayGainLoudness(it, replayGainLufs.value) else it
        }
        return normalizationDb(gain, targetLufs.value)
    }

    /**
     * Gives the processor the gain of the song playing and of the ones read ahead, with the
     * settings as they are now. Songs not known yet are left out: they are silent.
     */
    private fun apply() {
        gains.enabled = enabled.value
        val ids = HashSet<String>()
        songId?.let { id ->
            ids += id
            val db = if (gainKnown) dbOf(gainFormat) else null
            if (db != null) gains.set(id, db) else gains.remove(id)
            if (id to db != logged) {
                logged = id to db
                Logger.d(tag = TAG) {
                    if (db != null) "Adjusting $id by $db dB" else "Silent until the gain of $id is read"
                }
            }
        }
        readAhead.forEach { (id, format) ->
            if (ids.add(id)) gains.set(id, dbOf(format))
        }
        gains.retain(ids)
    }

    private companion object {

        const val TAG = "LoudnessNormalizer"
    }
}
