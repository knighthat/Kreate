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

package me.knighthat.kreate3.tv.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.content.IntentCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import co.touchlab.kermit.Logger
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.guava.future
import me.knighthat.kreate3.playback.KreatePlayer
import me.knighthat.kreate3.playback.PlayNextCommand
import me.knighthat.kreate3.playback.PlaybackHost
import me.knighthat.kreate3.playback.PlaybackLifecycle
import me.knighthat.kreate3.playback.PlaybackLogger
import me.knighthat.kreate3.playback.PlayerBuild
import me.knighthat.kreate3.playback.QueueContinuationState
import me.knighthat.kreate3.playback.ResetModesCommand
import me.knighthat.kreate3.playback.SessionListeners
import me.knighthat.kreate3.playback.SetContinuationCommand
import me.knighthat.kreate3.playback.SongClips
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.tv.KreateActivity
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.parameter.parametersOf

/**
 * Plays the queue for KreateTV, the phone's player without what a TV has no use for: no Android
 * Auto library, no voice requests, no sleep timer, no downloads and no playing the saved queue
 * again from a media button while the app is closed. Screens connect to [mediaSession] with a
 * `MediaController`; the service owns the player, created with the session and released with it.
 * A media button's Stop pauses the song and takes it back to its start, the queue stays.
 *
 * Closing the app ends it, playing or not: the TV app doesn't run in the background.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService(), PlaybackHost, KoinComponent {

    private val playbackLifecycle: PlaybackLifecycle = get()
    private val songClips: SongClips = get()

    private var mediaSession: MediaSession? = null
    private var listeners: SessionListeners? = null

    // The player is used on the main thread, so is everything that follows it. One per session.
    private var scope: CoroutineScope? = null

    // Parent of the writes of a session, they come after its player is released, so it is a child
    // of the global scope. Once the session is released, it ends when the last write is done.
    private var writes: CompletableJob? = null

    /** The player of the session, `null` while there is none. */
    override val player: Player?
        get() = mediaSession?.player

    override fun onCreate() {
        super.onCreate()
        Logger.i(tag = TAG) { "The playback service started" }

        playbackLifecycle.attach(this)
        if (!playbackLifecycle.isStopped) createSession()
    }

    private fun createSession(): MediaSession {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val global = get<CoroutineScope>()
        val writes = SupervisorJob(global.coroutineContext[Job])
        val writeScope = CoroutineScope(global.coroutineContext + writes)
        this.scope = scope
        this.writes = writes

        val build = PlayerBuild.now()
        val player = get<KreatePlayer> { parametersOf(build) }
        player.addAnalyticsListener(PlaybackLogger())
        playbackLifecycle.playerMade(build)
        // Before the saved queue would be restored, which is skipped then
        val continuationState = get<QueueContinuationState>()
        playbackLifecycle.takeCarried()?.let {
            val continuation = continuationState.current.value
            it.applyTo(player)
            continuationState.set(continuation)
        }
        // Background playback off leaves nothing for a media button to play after a start that
        // wasn't a close, like the TV losing power: the saved queue is deleted then
        listeners = SessionListeners(
            player, this, scope, writeScope,
            restoresQueue = {
                Preferences.awaitLoaded()
                Preferences.TV_BACKGROUND_PLAYBACK.value
            },
            queued = songClips::queued
        )

        return MediaSession.Builder(this, player)
            .setCallback(SessionCallback(scope, player))
            // The system's "now playing" brings the app back instead of a second copy
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, KreateActivity::class.java)
                        .addFlags(
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        ),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            )
            .build()
            .also { mediaSession = it }
    }

    /**
     * Releases the player and its session, the service ends once nothing is bound to it.
     *
     * @return the writes of the session, the job completes when the last one is done; `null` when
     * there was no session
     */
    override fun stop(): Job? {
        val writes = releaseSession()
        stopSelf()
        return writes
    }

    private fun releaseSession(): Job? {
        val session = mediaSession ?: return null
        mediaSession = null

        // Before the player is released, the saved queue keeps where the song is
        listeners?.release()
        listeners = null
        scope?.cancel()
        scope = null
        session.player.release()
        session.release()
        playbackLifecycle.playerReleased()

        // No more writes are started, the job ends with the last one
        return writes?.also { it.complete() }.also { writes = null }
    }

    private inner class SessionCallback(
        private val scope: CoroutineScope,
        private val player: KreatePlayer,
    ) : MediaSession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            if (controller.packageName != packageName) return super.onConnect(session, controller)

            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                .buildUpon()
                .add(PlayNextCommand.COMMAND)
                .add(ResetModesCommand.COMMAND)
                .add(SetContinuationCommand.COMMAND)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> = scope.future {
            when (customCommand) {
                PlayNextCommand.COMMAND -> playNext(args)
                ResetModesCommand.COMMAND -> {
                    player.resetModes()
                    SessionResult(SessionResult.RESULT_SUCCESS)
                }

                SetContinuationCommand.COMMAND -> {
                    get<QueueContinuationState>().set(
                        SetContinuationCommand.continuationOf(args),
                        SetContinuationCommand.readyAtOf(args),
                    )
                    SessionResult(SessionResult.RESULT_SUCCESS)
                }

                else -> super.onCustomCommand(session, controller, customCommand, args).await()
            }
        }

        /** Adds the songs [args] carries after the current one, see [PlayNextCommand]. */
        private suspend fun playNext(args: Bundle): SessionResult {
            songClips.await()
            val items = PlayNextCommand.itemsOf(args)?.map {
                songClips.queued(it) ?: return SessionResult(SessionError.ERROR_BAD_VALUE)
            } ?: return SessionResult(SessionError.ERROR_BAD_VALUE)
            player.playNext(items)
            return SessionResult(SessionResult.RESULT_SUCCESS)
        }

        // Left to the session, Stop would leave the player idle where the song was, the queue's
        // next play going on from there
        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            val event = IntentCompat
                .getParcelableExtra(intent, Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            if (event?.keyCode != KeyEvent.KEYCODE_MEDIA_STOP)
                return super.onMediaButtonEvent(session, controllerInfo, intent)

            // Its release is taken too, a held key stops once
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                player.pause()
                player.seekTo(0)
            }
            return true
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> = scope.future {
            Logger.d(tag = TAG) { "${controller.packageName} adds ${mediaItems.size} songs" }
            songClips.await()
            mediaItems.map {
                songClips.queued(it)
                    ?: throw IllegalArgumentException("${it.mediaId} has no origin")
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession ?: if (playbackLifecycle.isStopped) null else createSession()

    /**
     * Closing the app ends the player whatever background playback says: the music stops, the
     * queue is emptied and the session released.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        Logger.i(tag = TAG) { "The app was closed" }
        mediaSession?.player?.run {
            stop()
            clearMediaItems()
        }
        stop()
    }

    override fun onDestroy() {
        Logger.i(tag = TAG) { "The playback service ends" }
        releaseSession()
        playbackLifecycle.detach(this)
        super.onDestroy()
    }

    private companion object {
        const val TAG = "PlaybackService"
    }
}
