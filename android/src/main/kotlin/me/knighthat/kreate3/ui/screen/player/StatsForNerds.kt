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

package me.knighthat.kreate3.ui.screen.player

import android.content.ContentResolver
import android.content.ContentUris
import android.os.SystemClock
import android.provider.MediaStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.db
import me.knighthat.kreate3.composeapp.resources.details_adjustment
import me.knighthat.kreate3.composeapp.resources.details_bitrate
import me.knighthat.kreate3.composeapp.resources.details_buffered
import me.knighthat.kreate3.composeapp.resources.details_cached
import me.knighthat.kreate3.composeapp.resources.details_channels
import me.knighthat.kreate3.composeapp.resources.details_codec
import me.knighthat.kreate3.composeapp.resources.details_file_path
import me.knighthat.kreate3.composeapp.resources.details_file_size
import me.knighthat.kreate3.composeapp.resources.details_itag
import me.knighthat.kreate3.composeapp.resources.details_loudness
import me.knighthat.kreate3.composeapp.resources.details_replay_gain
import me.knighthat.kreate3.composeapp.resources.details_sample_rate
import me.knighthat.kreate3.composeapp.resources.details_song_id
import me.knighthat.kreate3.composeapp.resources.details_streaming_bitrate
import me.knighthat.kreate3.composeapp.resources.kbps
import me.knighthat.kreate3.composeapp.resources.khz
import me.knighthat.kreate3.composeapp.resources.lufs
import me.knighthat.kreate3.composeapp.resources.status_off
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.database.model.SongFormat
import me.knighthat.kreate3.database.repository.SongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.playback.PlayingAudio
import me.knighthat.kreate3.playback.QueuedSong
import me.knighthat.kreate3.playback.SongCaches
import me.knighthat.kreate3.playback.SongFormatRecorder
import me.knighthat.kreate3.playback.StreamMeter
import me.knighthat.kreate3.playback.normalizationDb
import me.knighthat.kreate3.playback.replayGainLoudness
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.opensubsonic.RAW_FORMAT
import me.knighthat.kreate3.source.local.REFERENCE_LUFS
import me.knighthat.kreate3.ui.component.ComponentPreviews
import me.knighthat.kreate3.ui.component.PlayerText
import me.knighthat.kreate3.ui.component.PreviewTheme
import me.knighthat.kreate3.ui.component.asString
import me.knighthat.kreate3.ui.component.fileSize
import me.knighthat.kreate3.ui.component.labelRes
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.ui.screen.account.timeSpent
import me.knighthat.kreate3.utils.IS_ANDROID_10_AND_UP
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val TAG = "StatsForNerds"

/**
 * Whether the full player shows [StatsForNerds] in place of the cover, switched at the end of its
 * ⋮ menu. Held while the app runs, off again the next time it starts.
 */
@Stable
class StatsForNerdsSwitch {
    var isOn by mutableStateOf(false)
}

/** One fact of the song, [label] names [value]. */
@Immutable
private data class Stat(val label: String, val value: String)

/**
 * Technical details of [item], the song playing, shown by the full player in place of its cover:
 * the audio the player reads, what is stored of its format and loudness, and how much of it is
 * loaded and kept. What other screens show already isn't repeated, what isn't known is left out.
 * It scrolls when it doesn't fit.
 */
@Composable
internal fun StatsForNerds(
    item: MediaItem,
    controller: PlaybackController,
    modifier: Modifier = Modifier,
    songs: SongRepository = koinInject(),
    recorder: SongFormatRecorder = koinInject(),
    caches: SongCaches = koinInject(),
    meter: StreamMeter = koinInject(),
) {
    val context = LocalContext.current
    val id = item.mediaId
    val origin = item.origin
    val audio by controller.audio.collectAsStateWithLifecycle()

    // A song not stored yet has its formats in memory
    val formats by remember(id) {
        combine(songs.formatsOf(id), recorder.pendingFormats(id)) { stored, pending ->
            stored.ifEmpty { pending }
        }
    }.collectAsStateWithLifecycle(emptyList())
    val path by produceState<String?>(null, id, origin) {
        value = null
        if (origin == Origin.LOCAL)
            value = withContext(Dispatchers.IO) { context.contentResolver.pathOf(id) }
    }

    // What changes while the song plays, read again every second
    val live by produceState(Live(), id, origin) {
        value = Live()
        var received = meter.received
        var readAt = SystemClock.elapsedRealtime()
        while (true) {
            val buffered = controller.buffered()
            val total = meter.received
            val now = SystemClock.elapsedRealtime()
            // Unknown on the first read, no time has passed to measure it in
            val streaming =
                if (now > readAt) (total - received) * 8_000 / (now - readAt) else null
            received = total
            readAt = now
            value = if (origin == null || origin == Origin.LOCAL) {
                Live(buffered)
            } else {
                withContext(Dispatchers.IO) {
                    val song = QueuedSong(origin, id)
                    // Nothing to stream of a song the device has the whole of
                    val whole = caches.cached(song) != null || caches.downloaded(song) != null
                    Live(
                        buffered = buffered,
                        cached = caches.held(caches.cache, song),
                        streaming = if (whole) null else streaming,
                    )
                }
            }
            delay(1.seconds)
        }
    }
    val normalized by Preferences.LOUDNESS_NORMALIZATION.collectAsStateWithLifecycle()
    val targetLufs by Preferences.LOUDNESS_TARGET_LUFS.collectAsStateWithLifecycle()
    val replayGainLufs by Preferences.OPEN_SUBSONIC_REPLAY_GAIN_LUFS.collectAsStateWithLifecycle()

    val outlineWidth by Preferences.PLAYER_TEXT_OUTLINE_WIDTH.collectAsStateWithLifecycle()

    // Of several stored formats the one of the stream found last, else those of the codec playing
    val foundTag = recorder.foundTagOf(id)
    val playing = formats.filter { it.tag == foundTag }.ifEmpty { audio.formatsAmong(formats) }
    val format = playing.singleOrNull()
    // The one the sound is levelled by, see LoudnessNormalizer
    val gain = formats.firstOrNull { it.gain != null }

    val stats = buildList {
        fun add(label: String, value: String?) {
            if (!value.isNullOrBlank()) add(Stat(label, value))
        }

        add(stringResource(Res.string.details_song_id), id)
        add(
            stringResource(Res.string.details_codec),
            audio?.let { it.codecs ?: it.mimeType?.substringAfter('/') }
                ?: format?.mimetype?.let(::codecOf),
        )
        if (origin == Origin.YOUTUBE)
            add(stringResource(Res.string.details_itag), playing.joinToString { it.tag })
        (audio?.bitrate ?: format?.bitrate)?.let {
            add(
                stringResource(Res.string.details_bitrate),
                stringResource(Res.string.kbps, (it / 1000).toString()),
            )
        }
        live.streaming?.let {
            add(
                stringResource(Res.string.details_streaming_bitrate),
                stringResource(Res.string.kbps, (it / 1000).toString()),
            )
        }
        audio?.sampleRate?.let {
            add(
                stringResource(Res.string.details_sample_rate),
                stringResource(Res.string.khz, decimal(it / 1000.0)),
            )
        }
        add(stringResource(Res.string.details_channels), audio?.channels?.toString())
        format?.length?.let {
            add(stringResource(Res.string.details_file_size), fileSize(it).asString())
        }
        gain?.gain?.let {
            val isReplayGain = gain.tag == RAW_FORMAT
            // How loud the song is over the reference of 14 LUFS under full scale
            val overReference =
                if (isReplayGain) replayGainLoudness(it, replayGainLufs) else it
            if (isReplayGain)
                add(
                    stringResource(Res.string.details_replay_gain),
                    stringResource(Res.string.db, decimal(it.toDouble())),
                )
            add(
                stringResource(Res.string.details_loudness),
                stringResource(Res.string.lufs, decimal(REFERENCE_LUFS + overReference.toDouble())),
            )
            val change = normalizationDb(overReference, targetLufs)
            add(
                stringResource(Res.string.details_adjustment),
                if (normalized)
                    stringResource(
                        Res.string.db,
                        (if (change > 0) "+" else "") + decimal(change.toDouble())
                    )
                else
                    stringResource(Res.string.status_off),
            )
        }
        add(
            stringResource(Res.string.details_buffered),
            timeSpent(live.buffered.milliseconds).asString()
        )
        add(stringResource(Res.string.details_cached), heldText(live.cached))
        add(stringResource(Res.string.details_file_path), path)
    }

    StatsPanel(stats, modifier, outlineWidth)
}

/** What of the song changes while it plays. */
@Immutable
private data class Live(
    val buffered: Long = 0,
    val cached: Pair<Long, Set<StreamQuality>>? = null,
    /** Bits per second arriving from the network, `null` for a song that isn't streamed. */
    val streaming: Long? = null,
)

/** The size and the qualities of what is kept of a song, `null` when nothing is. */
@Composable
private fun heldText(held: Pair<Long, Set<StreamQuality>>?): String? {
    val [bytes, qualities] = held ?: return null
    if (bytes <= 0) return null
    val size = fileSize(bytes).asString()
    val names = qualities.sorted().map { stringResource(it.labelRes) }.joinToString()
    return if (names.isEmpty()) size else "$size · $names"
}

/** The [stats] as rows of a card over the player, in the middle of the room given. */
@Composable
private fun StatsPanel(
    stats: List<Stat>,
    modifier: Modifier = Modifier,
    outlineWidth: Int = 0,
) =
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        // Selectable, to copy an id or a path
        SelectionContainer {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                stats.forEach { stat ->
                    Row {
                        PlayerText(
                            text = stat.label,
                            outlineWidth = outlineWidth,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        PlayerText(
                            text = stat.value,
                            outlineWidth = outlineWidth,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }

/**
 * The [formats] the audio playing can be, by its codec; all of them when there is one or nothing
 * tells them apart.
 */
private fun PlayingAudio?.formatsAmong(formats: List<SongFormat>): List<SongFormat> {
    if (formats.size < 2) return formats
    val codec = this?.codecs ?: this?.mimeType?.substringAfter('/') ?: return formats
    return formats.filter { codec in it.mimetype }.ifEmpty { formats }
}

/** The codec a stored type names (`audio/webm; codecs="opus"`), else its subtype. */
private fun codecOf(mimeType: String): String =
    mimeType.substringAfter("codecs=\"", "").substringBefore('"')
        .ifEmpty { mimeType.substringBefore(';').substringAfter('/') }

/** [value] with up to two decimals, as the device's language writes them. */
private fun decimal(value: Double): String =
    java.text.NumberFormat.getNumberInstance(Locale.getDefault())
        .apply { maximumFractionDigits = 2 }
        .format(value)

/**
 * Where the file of the device song [songId] is, from the root of its storage since Android 10,
 * the whole path below. `null` when the media index doesn't say.
 */
private fun ContentResolver.pathOf(songId: String): String? {
    val id = songId.toLongOrNull() ?: return null
    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
    // The whole path is deprecated from Android 10 on, where the folder and the name replace it
    @Suppress("DEPRECATION")
    val columns =
        if (IS_ANDROID_10_AND_UP)
            arrayOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DISPLAY_NAME)
        else
            arrayOf(MediaStore.MediaColumns.DATA)
    return try {
        query(uri, columns, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            columns.indices.joinToString("") { cursor.getString(it).orEmpty() }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Logger.w(e, TAG) { "Couldn't read the path of song $songId" }
        null
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun StatsPanelPreview() = StatsPanelSample(outlineWidth = 0)

@ComponentPreviews
@Composable
private fun StatsPanelOutlinedPreview() = StatsPanelSample(outlineWidth = 4)

@Composable
private fun StatsPanelSample(outlineWidth: Int) = PreviewTheme {
    Surface {
        StatsPanel(
            stats = listOf(
                Stat("Song ID", "dQw4w9WgXcQ"),
                Stat("Codec", "opus"),
                Stat("itag", "251"),
                Stat("Bitrate", "141 kbps"),
                Stat("Streaming bitrate", "2350 kbps"),
                Stat("Sample rate", "48 kHz"),
                Stat("Channels", "2"),
                Stat("Loudness", "-10.8 LUFS"),
                Stat("Volume adjustment", "-3.2 dB"),
                Stat("Buffered ahead", "45 seconds"),
                Stat("Cached", "4.1 MB · High"),
            ),
            modifier = Modifier
                .width(360.dp)
                .height(420.dp)
                .padding(16.dp),
            outlineWidth = outlineWidth,
        )
    }
}
//</editor-fold>
