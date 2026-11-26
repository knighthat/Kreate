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

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_playback_decoding_failed
import me.knighthat.kreate3.composeapp.resources.error_playback_file_damaged
import me.knighthat.kreate3.composeapp.resources.error_playback_file_missing
import me.knighthat.kreate3.composeapp.resources.error_playback_format_unsupported
import me.knighthat.kreate3.composeapp.resources.error_playback_no_connection
import me.knighthat.kreate3.composeapp.resources.error_playback_not_playable
import me.knighthat.kreate3.composeapp.resources.error_playback_permission_denied
import me.knighthat.kreate3.composeapp.resources.error_playback_server_refused
import me.knighthat.kreate3.composeapp.resources.error_playback_source_off
import me.knighthat.kreate3.composeapp.resources.error_unknown
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.composeapp.resources.snackbar_cant_play
import me.knighthat.kreate3.composeapp.resources.snackbar_this_song
import me.knighthat.kreate3.ui.component.UiText
import org.jetbrains.compose.resources.StringResource

/** The song's source is off or not set up, like an OpenSubsonic server without a sign in. */
const val ERROR_CODE_SOURCE_OFF = PlaybackException.CUSTOM_ERROR_CODE_BASE + 1

/** The song's source has nothing to play for it, like a video YouTube doesn't stream. */
const val ERROR_CODE_NOT_PLAYABLE = PlaybackException.CUSTOM_ERROR_CODE_BASE + 2

/**
 * The song's source says it is unavailable, like a YouTube song taken down or published again
 * under another id. Told like [ERROR_CODE_NOT_PLAYABLE], `PlaybackRecovery` looks for the song
 * published in its place before trying again.
 */
const val ERROR_CODE_UNAVAILABLE = PlaybackException.CUSTOM_ERROR_CODE_BASE + 3

/** The title of this song, `null` when it has none to show. */
fun MediaItem?.songTitle(): String? =
    this?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }

/**
 * What to tell the user when [item] failed to play with this error, like
 * `Couldn't play "Song": file doesn't exist`.
 */
fun PlaybackException.userMessage(item: MediaItem?): UiText = cantPlayMessage(item, reasonRes())

/** What to tell the user when [item] failed to play because of [reason], see [userMessage]. */
fun cantPlayMessage(item: MediaItem?, reason: StringResource): UiText {
    val song = item.songTitle()?.let { UiText.Res(Res.string.quoted, it) }
        ?: UiText.Res(Res.string.snackbar_this_song)
    return UiText.Res(Res.string.snackbar_cant_play, song, UiText.Res(reason))
}

/** Why a song failed to play, in words for the user. */
fun PlaybackException.reasonRes(): StringResource = playbackReasonRes(errorCode)

/**
 * Why reading a song failed, in words for the user, from a [PlaybackException] error code, like
 * a `DataSourceException`'s reason. Downloads say it too.
 */
fun playbackReasonRes(errorCode: Int): StringResource = when (errorCode) {
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> Res.string.error_playback_file_missing

    PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> Res.string.error_playback_permission_denied

    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> Res.string.error_playback_no_connection

    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
    PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE -> Res.string.error_playback_server_refused

    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> Res.string.error_playback_file_damaged

    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES -> Res.string.error_playback_format_unsupported

    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
    PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED -> Res.string.error_playback_decoding_failed

    ERROR_CODE_SOURCE_OFF -> Res.string.error_playback_source_off

    ERROR_CODE_NOT_PLAYABLE,
    ERROR_CODE_UNAVAILABLE -> Res.string.error_playback_not_playable

    else -> Res.string.error_unknown
}
