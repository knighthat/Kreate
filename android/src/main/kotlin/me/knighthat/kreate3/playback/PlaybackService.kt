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

import android.app.Notification
import android.app.PendingIntent
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.ServiceCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import co.touchlab.kermit.Logger
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableJob
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.knighthat.kreate3.AppLanguage
import me.knighthat.kreate3.KreateActivity
import me.knighthat.kreate3.R
import me.knighthat.kreate3.auto.ArtworkProvider
import me.knighthat.kreate3.auto.AutoLibrary
import me.knighthat.kreate3.auto.AutoNode
import me.knighthat.kreate3.auto.VoiceSearch
import me.knighthat.kreate3.auto.coverSource
import me.knighthat.kreate3.auto.grantArtwork
import me.knighthat.kreate3.auto.smallCoverJpeg
import me.knighthat.kreate3.auto.withServedArtwork
import me.knighthat.kreate3.database.repository.RemoteCatalogRepository
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.notification.AppChannel
import me.knighthat.kreate3.notification.DownloadedSongAction
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.notification.notificationBuilder
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.SongStore
import me.knighthat.kreate3.source.youtube.queuePart
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.utils.IS_ANDROID_10_AND_UP
import org.koin.core.component.KoinComponent
import org.koin.core.component.get
import org.koin.core.parameter.parametersOf
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Plays music in the background and shows the playback notification.
 *
 * Screens don't touch the player, they connect to [mediaSession] with a `MediaController`.
 * The service owns the player: it is created with the session and released with it.
 *
 * Android Auto browses the library through the session too, see [AutoLibrary].
 *
 * Play with nothing queued, like from headphones after the app was closed, plays the saved queue
 * again, see [SessionCallback.onPlaybackResumption].
 *
 * [PlaybackLifecycle] can release the session before the service ends, see [stop]. A controller
 * that connects afterwards gets a new one, unless the lifecycle holds playback stopped.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService(), PlaybackHost, KoinComponent {

    private val playbackLifecycle: PlaybackLifecycle = get()

    private var mediaSession: MediaLibrarySession? = null
    private var normalizer: LoudnessNormalizer? = null
    private var recovery: PlaybackRecovery? = null
    private var persistentQueue: PersistentQueue? = null
    private var queueExtender: QueueExtender? = null
    private var audioEffects: AudioEffectSession? = null
    private var sleepTimer: SleepTimerRunner? = null
    private var presence: PresenceReporter? = null

    // The player is used on the main thread, so is everything that follows it. One per session.
    private var scope: CoroutineScope? = null

    // Parent of the writes of a session, they come after its player is released, so it is a child
    // of the global scope. Once the session is released, it ends when the last write is done.
    private var writes: CompletableJob? = null

    /** The player of the session, `null` while there is none. */
    override val player: Player?
        get() = mediaSession?.player

    // In the language picked in the app, see AppLanguage
    override fun attachBaseContext(newBase: Context) =
        super.attachBaseContext(AppLanguage.wrap(newBase))

    override fun onCreate() {
        super.onCreate()
        Logger.i(tag = TAG) { "The playback service started" }

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                // The icon in the status bar and at the top of the notification
                setSmallIcon(R.drawable.ic_monochrome)
            }
        )

        playbackLifecycle.attach(this)
        if (!playbackLifecycle.isStopped) createSession()
    }

    private fun createSession(): MediaLibrarySession {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val global = get<CoroutineScope>()
        val writes = SupervisorJob(global.coroutineContext[Job])
        val writeScope = CoroutineScope(global.coroutineContext + writes)
        this.scope = scope
        this.writes = writes

        val build = PlayerBuild.now()
        val player = get<KreatePlayer> { parametersOf(build) }
        player.addAnalyticsListener(PlaybackLogger())
        Logger.i(tag = TAG) { "Playback session created, keeping played songs: ${build.keepPlayed}" }
        playbackLifecycle.playerMade(build)
        // Before the saved queue would be restored, which is skipped then
        val continuationState = get<QueueContinuationState>()
        playbackLifecycle.takeCarried()?.let {
            // The same queue on a new player goes on with what it did
            val continuation = continuationState.current.value
            it.applyTo(player)
            continuationState.set(continuation)
        }
        normalizer = LoudnessNormalizer(
            player = player,
            songs = get(),
            formats = get(),
            enabled = Preferences.LOUDNESS_NORMALIZATION.state,
            targetLufs = Preferences.LOUDNESS_TARGET_LUFS.state,
            replayGainLufs = Preferences.OPEN_SUBSONIC_REPLAY_GAIN_LUFS.state,
            scope = scope,
        )
        val youTube = get<YouTubeProvider>()
        val catalog = get<RemoteCatalogRepository>()
        recovery = PlaybackRecovery(player, get(), this, scope) { item ->
            youTube.checkUnavailable(item, { it.queued() }, catalog::replaceSong)
        }
        PlaybackHistoryRecorder(player, get(), writeScope)
        // What plays, for Discord
        presence = PresenceReporter(player, get())
        persistentQueue = PersistentQueue(
            player = player,
            queue = get(),
            scope = scope,
            writeScope = writeScope,
            store = get<SongStore>()::storeInCatalog,
            queued = { it.queued() },
        )
        // The next part of a radio or a playlist, as playback gets close to it
        val songs = get<UserSongRepository>()
        val radio = get<Radio>()
        queueExtender = QueueExtender(
            player = player,
            scope = scope,
            state = continuationState,
            lookahead = { Preferences.QUEUE_FETCH_AHEAD_SONGS.value },
        ) { continuation ->
            val part = if (continuation is QueueContinuation.Similar)
                radio.more(continuation, RADIO_SIZE)
            else
                youTube.queuePart(continuation, songs.listDislikedIds())
            QueuePart(part.items.mapNotNull { it.queued() }, part.next)
        }
        PlayedSongRecorder(
            player = player,
            library = get(),
            catalog = get(),
            formats = get(),
            youTube = get(),
            openSubsonic = get(),
            scope = writeScope,
            playerScope = scope,
            onStored = { persistentQueue?.refresh() },
        )

        return MediaLibrarySession.Builder(this, player, SessionCallback(scope, player))
            // Tapping the notification brings the app back with the player open, instead of
            // opening a second copy
            .setSessionActivity(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, KreateActivity::class.java)
                        .setAction(KreateActivity.OPEN_PLAYER_ACTION)
                        .addFlags(
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        ),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            )
            .build()
            .also {
                mediaSession = it
                audioEffects = AudioEffectSession(this, player, it)
                sleepTimer = SleepTimerRunner(
                    player = player,
                    session = it,
                    notification = SleepTimerNotification(this),
                    scope = scope,
                    startForeground = {
                        startForegroundWith(SleepTimerNotification.FOREGROUND_ID, it)
                    },
                    stopForeground = {
                        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    },
                )
            }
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

        normalizer?.release()
        normalizer = null
        recovery?.release()
        recovery = null
        audioEffects?.release()
        audioEffects = null
        sleepTimer?.release()
        sleepTimer = null
        presence?.release()
        presence = null
        // Before the player is released, it saves where the song is
        persistentQueue?.release()
        persistentQueue = null
        queueExtender?.release()
        queueExtender = null
        scope?.cancel()
        scope = null
        session.player.release()
        session.release()
        playbackLifecycle.playerReleased()

        // No more writes are started, the job ends with the last one
        return writes?.also { it.complete() }.also { writes = null }
    }

    /**
     * The song as the player queues it: with the address of its song ([withSongUri]) and its
     * cover read through the app ([withServedArtwork]), `null` when it doesn't say where it comes
     * from.
     */
    private fun MediaItem.queued(): MediaItem? =
        withSongUri()?.withServedArtwork(this@PlaybackService)

    /**
     * The song with its cover inside and no cover address: the system's media controls can't
     * read [ArtworkProvider]'s after the device restarted. Without a cover when it can't be
     * loaded, like before there is a network.
     */
    private suspend fun MediaItem.withArtworkData(): MediaItem {
        val data = mediaMetadata.artworkUri
            ?.coverSource()
            ?.let { withTimeoutOrNull(COVER_WAIT) { smallCoverJpeg(it) } }
        return buildUpon()
            .setMediaMetadata(
                mediaMetadata.buildUpon()
                    .setArtworkUri(null)
                    .setArtworkData(data, data?.let { MediaMetadata.PICTURE_TYPE_FRONT_COVER })
                    .build()
            )
            .build()
    }

    /**
     * What a voice request plays, as the player queues it. With [query], the songs [VoiceSearch]
     * finds for it; with nothing asked, what played last (the player's queue, else the saved
     * one, see [PersistentQueue.saved]) from where it stopped, else [VoiceSearch.anything].
     *
     * @param extras what the Assistant understood of [query], see [VoiceSearch.queue]
     * @return `null` when there is nothing to play
     */
    private suspend fun voiceQueue(query: String, extras: Bundle?): MediaItemsWithStartPosition? {
        fun fromStart(items: List<MediaItem>?) = items?.mapNotNull { it.queued() }
            ?.takeIf { it.isNotEmpty() }
            ?.let { MediaItemsWithStartPosition(it, 0, C.TIME_UNSET) }

        val search = get<VoiceSearch>()
        if (query.isNotBlank()) return fromStart(search.queue(query, extras))

        val player = player
        if (player != null && player.mediaItemCount > 0)
            return MediaItemsWithStartPosition(
                List(player.mediaItemCount, player::getMediaItemAt),
                player.currentMediaItemIndex,
                player.currentPosition,
            )
        persistentQueue?.saved()?.let {
            return MediaItemsWithStartPosition(it.items, it.start, it.position)
        }
        return fromStart(search.anything())
    }

    /** Why a voice request for [query] plays nothing, for the user. */
    private fun voiceFailure(query: String): String =
        if (query.isBlank()) {
            getString(R.string.error_nothing_to_play)
        } else {
            getString(
                R.string.error_voice_search_no_match,
                getString(R.string.quoted, query.trim())
            )
        }

    /**
     * Plays what a voice request the app was sent asks for, see [voiceQueue]. The queue is
     * changed through [PlaybackController], like the app does, the service connects to itself.
     */
    private fun playVoiceRequest(query: String, extras: Bundle?) =
        get<CoroutineScope>().launch(Dispatchers.Main) {
            // A service just started puts the saved queue back first
            persistentQueue?.awaitRestored()
            val found = voiceQueue(query, extras)
            if (found == null) {
                get<Notifier>().post(voiceFailure(query), AppChannel.PLAYBACK)
                leaveResumeForeground()
                return@launch
            }
            get<PlaybackController>().restore(
                found.mediaItems,
                found.startIndex,
                found.startPositionMs,
                play = true,
            )
            // The media notification takes the foreground over as music plays
            withTimeoutOrNull(HANDOVER_WAIT) {
                while (!isPlaybackOngoing) delay(HANDOVER_CHECK)
            }
            leaveResumeForeground()
        }

    /**
     * Takes the service out of the foreground [onPlaybackResumption][SessionCallback] put it in,
     * unless the media notification took it over.
     */
    private fun leaveResumeForeground() {
        if (!isPlaybackOngoing)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    /**
     * Gives the items added to the queue the address of their song and of their cover, see
     * [queued]. Items that don't say where they come from can't be played, adding them fails,
     * except what Android Auto taps: [AutoLibrary] gives the songs to play for it.
     *
     * Play with nothing queued plays the saved queue again, see [onPlaybackResumption].
     *
     * The app's own controllers may also set the sleep timer, see [SleepTimerCommands].
     *
     * @param scope the player's, Auto's requests are answered in it
     * @param player the session's, songs queued next go through it, see [PlayNextCommand]
     */
    private inner class SessionCallback(
        private val scope: CoroutineScope,
        private val player: KreatePlayer,
    ) : MediaLibrarySession.Callback {

        private val library: AutoLibrary = get()

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            if (controller.packageName != packageName) return super.onConnect(session, controller)

            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                .buildUpon()
                .apply {
                    SleepTimerCommands.all.forEach(::add)
                    add(PlayNextCommand.COMMAND)
                    add(SetContinuationCommand.COMMAND)
                }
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
        ): ListenableFuture<SessionResult> {
            if (customCommand == PlayNextCommand.COMMAND) return playNext(args)
            if (customCommand == SetContinuationCommand.COMMAND) {
                get<QueueContinuationState>().set(
                    SetContinuationCommand.continuationOf(args),
                    SetContinuationCommand.readyAtOf(args),
                )
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }

            val timer = sleepTimer
            val action = SleepTimerCommands.actionOf(customCommand.customAction)
            when {
                timer == null -> Unit
                customCommand == SleepTimerCommands.START ->
                    timer.start(SleepTimerCommands.durationOf(args))

                action != null -> timer.change(action)
                else -> return super.onCustomCommand(session, controller, customCommand, args)
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        /** Adds the songs [args] carries after the current one, see [PlayNextCommand]. */
        private fun playNext(args: Bundle): ListenableFuture<SessionResult> {
            val items = PlayNextCommand.itemsOf(args)?.map {
                it.queued() ?: return Futures.immediateFuture(
                    SessionResult(SessionError.ERROR_BAD_VALUE)
                )
            } ?: return Futures.immediateFuture(SessionResult(SessionError.ERROR_BAD_VALUE))
            player.playNext(items)
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> {
            Logger.d(tag = TAG) { "${controller.packageName} adds ${mediaItems.size} songs" }
            val queued = mediaItems.map {
                it.queued() ?: return Futures.immediateFailedFuture(
                    IllegalArgumentException("${it.mediaId} has no origin")
                )
            }
            return Futures.immediateFuture(queued)
        }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaItemsWithStartPosition> {
            // A voice request ("play … on Kreate") carries what was said instead of an item
            val request = mediaItems.singleOrNull()?.requestMetadata
            val query = request?.searchQuery
            if (query != null) return scope.future {
                voiceQueue(query, request.extras) ?: run {
                    mediaSession.sendError(
                        controller,
                        SessionError(SessionError.ERROR_BAD_VALUE, voiceFailure(query)),
                    )
                    error("Nothing to play for \"$query\"")
                }
            }

            // The app's items say their origin, what Auto taps carries only the id of its node
            val tapped = mediaItems.singleOrNull()?.takeIf { it.origin == null }?.mediaId
            if (tapped == null || AutoNode.parse(tapped) == null)
                return super.onSetMediaItems(
                    mediaSession,
                    controller,
                    mediaItems,
                    startIndex,
                    startPositionMs
                )

            return scope.future {
                val queue = library.queue(tapped)?.mapNotNull { it.queued() }
                require(!queue.isNullOrEmpty()) { "Nothing to play for $tapped" }
                MediaItemsWithStartPosition(queue, 0, C.TIME_UNSET)
            }
        }

        /**
         * Plays the saved queue again ([PersistentQueue.saved]) when play is asked with nothing
         * queued, from headphones or the system's media controls. They may start the service for
         * it, through the `MediaButtonReceiver` of the manifest.
         *
         * Without [isForPlayback], the system only wants the song it would play, to show in its
         * media controls after the device restarted: it gets that song, with its cover inside.
         */
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaItemsWithStartPosition> {
            Logger.i(tag = TAG) {
                "${controller.packageName} asks to resume, ${if (isForPlayback) "to play" else "to show"}"
            }
            if (!isForPlayback) return scope.future {
                val saved = persistentQueue?.saved(currentOnly = true)
                    ?: error("Nothing saved to resume")
                MediaItemsWithStartPosition(
                    saved.items.map { it.withArtworkData() },
                    saved.start,
                    saved.position,
                )
            }

            // A service started by a media button has to go in the foreground in time. And
            // Android 16 gives audio focus to an app in the background only while its service is
            // in the foreground, which the media notification makes it only once playing.
            startForegroundWith(
                RESUME_FOREGROUND_ID,
                notificationBuilder(AppChannel.OTHER)
                    .setContentTitle(getString(R.string.notification_other_title_resuming))
                    .setSilent(true)
                    .build(),
            )
            return scope.future {
                val saved = try {
                    persistentQueue?.saved() ?: error("Nothing saved to resume")
                } catch (e: Exception) {
                    leaveResumeForeground()
                    throw e
                }
                // Played once this returns, the media notification takes the foreground over
                scope.launch {
                    withTimeoutOrNull(HANDOVER_WAIT) {
                        while (!isPlaybackOngoing) delay(HANDOVER_CHECK)
                    }
                    leaveResumeForeground()
                }
                MediaItemsWithStartPosition(saved.items, saved.start, saved.position)
            }
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            // Other apps aren't offered recent songs. The system's media controls are, Media3
            // answers them from onPlaybackResumption before this is called.
            if (params?.isRecent == true)
                return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_NOT_SUPPORTED))

            grantArtwork(browser.packageName)
            return Futures.immediateFuture(LibraryResult.ofItem(library.root(), params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(
            library.item(mediaId)?.let { LibraryResult.ofItem(it, null) }
                ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
        )

        /**
         * Accepts every node that holds items. The default asks [onGetItem], which knows only
         * the root and the tabs, so albums couldn't be opened.
         */
        override fun onSubscribe(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            val node = AutoNode.parse(parentId)
            if (node == null || node is AutoNode.Song)
                return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))

            // Legacy browsers, like Auto, are sent the children by the platform already
            if (browser.controllerVersion != MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION)
                session.notifyChildrenChanged(browser, parentId, Int.MAX_VALUE, params)
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
            grantArtwork(browser.packageName)
            val children = try {
                library.children(parentId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't list $parentId" }
                return@future LibraryResult.ofError(SessionError.ERROR_IO)
            }
            if (children == null) return@future LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)

            // Auto usually asks for everything at once, the session cuts what doesn't fit
            val from = page.toLong() * pageSize
            val shown = if (from >= children.size) {
                emptyList()
            } else {
                children.subList(
                    from.toInt(),
                    minOf(children.size.toLong(), from + pageSize).toInt()
                )
            }
            LibraryResult.ofItemList(shown, params)
        }
    }

    /**
     * The sleep timer's notification buttons come here, see [SleepTimerNotification], also the
     * Restart of a timer that finished, which may start the service again.
     */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Only the action: a voice request's extras are what the user said
        Logger.d(tag = TAG) { "Start command ${intent?.action}, flags $flags" }
        DownloadedSongAction.of(intent?.action)?.let { action ->
            val id = intent?.dataString ?: return START_NOT_STICKY
            // Android 16 gives audio focus to an app in the background only while its service
            // is in the foreground, which the media notification makes it only once playing
            if (action == DownloadedSongAction.PLAY)
                startForegroundWith(
                    RESUME_FOREGROUND_ID,
                    notificationBuilder(AppChannel.OTHER)
                        .setContentTitle(getString(R.string.notification_other_title_starting))
                        .setSilent(true)
                        .build(),
                )
            playDownloaded(action, id)
            return START_NOT_STICKY
        }
        if (intent?.action == VOICE_SEARCH_ACTION) {
            // Android 16 gives audio focus to an app in the background only while its service
            // is in the foreground, which the media notification makes it only once playing
            startForegroundWith(
                RESUME_FOREGROUND_ID,
                notificationBuilder(AppChannel.OTHER)
                    .setContentTitle(getString(R.string.notification_other_title_starting))
                    .setSilent(true)
                    .build(),
            )
            playVoiceRequest(intent.getStringExtra(SearchManager.QUERY).orEmpty(), intent.extras)
            return START_NOT_STICKY
        }
        if (intent?.action == SleepTimerCommands.RESTART) {
            val extras = intent.extras ?: Bundle.EMPTY
            sleepTimer?.restart(
                duration = SleepTimerCommands.durationOf(extras),
                endedSong = SleepTimerCommands.endedSongOf(extras),
            ) ?: SleepTimerNotification(this).cancel()
            return START_NOT_STICKY
        }
        val action = SleepTimerCommands.actionOf(intent?.action)
            ?: return super.onStartCommand(intent, flags, startId)
        // Without a session, there is no timer either, its notification was left behind
        sleepTimer?.change(action) ?: SleepTimerNotification(this).cancel()
        return START_NOT_STICKY
    }

    /**
     * Does [action] with the song downloaded as [id], from a button of its notification. The
     * queue is changed through [PlaybackController], like the app does, the service connects to
     * itself.
     */
    private fun playDownloaded(action: DownloadedSongAction, id: String) =
        get<CoroutineScope>().launch(Dispatchers.Main) {
            // A service just started puts the saved queue back first, or it would replace the song
            persistentQueue?.awaitRestored()
            val item = get<SongDownloads>().item(id)
            if (item == null) {
                leaveResumeForeground()
                return@launch
            }
            val playback = get<PlaybackController>()
            when (action) {
                DownloadedSongAction.PLAY -> playback.play(listOf(item))
                DownloadedSongAction.PLAY_NEXT ->
                    playback.add(listOf(item), playback.state.value.index + 1)

                DownloadedSongAction.ENQUEUE ->
                    playback.add(listOf(item), playback.queue.value.size)
            }
            if (action != DownloadedSongAction.PLAY) return@launch
            // The media notification takes the foreground over as music plays
            withTimeoutOrNull(HANDOVER_WAIT) {
                while (!isPlaybackOngoing) delay(HANDOVER_CHECK)
            }
            leaveResumeForeground()
        }

    /**
     * Puts the service in the foreground with [notification] as [id], until the media
     * notification takes over once music plays: the system then takes [notification] away, so
     * [id] mustn't be one that has to stay, see [SleepTimerNotification.FOREGROUND_ID]. Allowed
     * for a while after a notification's button was tapped or a media button pressed; when it
     * isn't, playing is tried all the same.
     */
    private fun startForegroundWith(id: Int, notification: Notification) {
        try {
            ServiceCompat.startForeground(
                this,
                id,
                notification,
                if (IS_ANDROID_10_AND_UP)
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                else
                    0,
            )
        } catch (e: IllegalStateException) {
            // ForegroundServiceStartNotAllowedException, from Android 12 on
            Logger.w(e, TAG) { "Couldn't go in the foreground" }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession ?: if (playbackLifecycle.isStopped) null else createSession()

    /**
     * Swiping the app away stops the service unless it is playing, so music goes on and a paused
     * player doesn't leave a notification behind.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        Logger.i(tag = TAG) { "The app was swiped away from the recents" }
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0)
            stopSelf()
    }

    override fun onDestroy() {
        Logger.i(tag = TAG) { "The playback service ends" }
        releaseSession()
        playbackLifecycle.detach(this)
        super.onDestroy()
    }

    companion object {

        /**
         * Starts the service to play what a voice request asks for, with its
         * [SearchManager.QUERY] and the Assistant's `MediaStore.EXTRA_MEDIA_*` as extras.
         */
        const val VOICE_SEARCH_ACTION = "me.knighthat.kreate3.action.VOICE_SEARCH"

        private const val TAG = "PlaybackService"

        /**
         * The service goes in the foreground with this to play the saved queue again. Clear of
         * Media3's media notification, 1001, the messages' 2000s, the scans' 3000s and the sleep
         * timer's 4000s.
         */
        private const val RESUME_FOREGROUND_ID = 5000

        /** How long the media notification has to take the foreground over. */
        private val HANDOVER_WAIT = 5.seconds

        private val HANDOVER_CHECK = 100.milliseconds

        /** How long the cover of the song to resume may load, the system waits for it. */
        private val COVER_WAIT = 3.seconds
    }
}
