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

import android.content.Context
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import me.knighthat.kreate3.database.repository.RemoteCatalogRepository
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.scrobble.ScrobbleRecorder
import me.knighthat.kreate3.scrobble.Scrobbler
import me.knighthat.kreate3.source.SongStore
import me.knighthat.kreate3.source.youtube.queuePart
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/**
 * What every app's playback service runs beside the player of a session: loudness
 * ([LoudnessNormalizer]), failures ([PlaybackRecovery]), history ([PlaybackHistoryRecorder]), the
 * saved queue ([PersistentQueue]), the queue's next part ([QueueExtender]), the songs stored as
 * they play ([PlayedSongRecorder]), changes to the songs' starts and ends ([SongClips]) and what
 * the app's [Scrobbler]s are told ([ScrobbleRecorder]). Made with the session, which
 * gives its player the default repeat and shuffle ([PlayerModes]), [release] before its player.
 *
 * @param context the service, failures are told in its language
 * @param scope the session's, on the main thread like the player
 * @param writeScope where the writes go, they may come after the player is released
 * @param restoresQueue whether the saved queue comes back when the session starts, see
 * [PersistentQueue]; asked once, it may wait for the settings
 * @param queued the item as the player queues it, `null` when it can't be
 */
class SessionListeners(
    player: KreatePlayer,
    context: Context,
    scope: CoroutineScope,
    writeScope: CoroutineScope,
    restoresQueue: suspend () -> Boolean = { true },
    queued: (MediaItem) -> MediaItem?,
) : KoinComponent {

    private val normalizer = LoudnessNormalizer(
        player = player,
        gains = player.gains,
        songs = get(),
        formats = get(),
        enabled = Preferences.LOUDNESS_NORMALIZATION.state,
        targetLufs = Preferences.LOUDNESS_TARGET_LUFS.state,
        replayGainLufs = Preferences.OPEN_SUBSONIC_REPLAY_GAIN_LUFS.state,
        scope = scope,
    )

    private val recovery: PlaybackRecovery

    /** The saved queue of the session. */
    val persistentQueue: PersistentQueue

    private val queueExtender: QueueExtender

    /** `null` in an app that tells no service what is listened to. */
    private val scrobbles: ScrobbleRecorder?

    private val clipping: Job

    init {
        PlayerModes(player, get(), scope)
        val youTube = get<YouTubeProvider>()
        val catalog = get<RemoteCatalogRepository>()
        recovery = PlaybackRecovery(player, get(), context, scope) { item ->
            youTube.checkUnavailable(item, queued, catalog::replaceSong)
        }
        PlaybackHistoryRecorder(player, get(), writeScope)
        scrobbles = getKoin().getAll<Scrobbler>()
            .takeIf { it.isNotEmpty() }
            ?.let { ScrobbleRecorder(player, it, scope) }
        val clips = get<SongClips>()
        persistentQueue = PersistentQueue(
            player = player,
            queue = get(),
            scope = scope,
            writeScope = writeScope,
            store = get<SongStore>()::storeInCatalog,
            queued = queued,
            ready = clips::await,
            restores = restoresQueue,
        )
        // A start or end changed while its song is queued
        clipping = scope.launch { clips.current.filterNotNull().collect(player::applyClips) }
        // The next part of a radio or a playlist, as playback gets close to it
        val songs = get<UserSongRepository>()
        val radio = get<Radio>()
        queueExtender = QueueExtender(
            player = player,
            scope = scope,
            state = get(),
            lookahead = { Preferences.QUEUE_FETCH_AHEAD_SONGS.value },
        ) { continuation ->
            val part = if (continuation is QueueContinuation.Similar)
                radio.more(continuation, RADIO_SIZE)
            else
                youTube.queuePart(continuation, songs.listDislikedIds())
            QueuePart(part.items.mapNotNull(queued), part.next)
        }
        PlayedSongRecorder(
            player = player,
            library = get(),
            catalog = get(),
            formats = get(),
            youTube = get(),
            openSubsonic = get(),
            jellyfin = get(),
            scope = writeScope,
            playerScope = scope,
            onStored = { persistentQueue.refresh() },
        )
    }

    /** Stops them all; before the player is released, the saved queue keeps where the song is. */
    fun release() {
        clipping.cancel()
        normalizer.release()
        recovery.release()
        persistentQueue.release()
        queueExtender.release()
        scrobbles?.release()
    }
}
