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

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import co.touchlab.kermit.Logger
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.time.Duration

/**
 * [PlaybackController] that talks to [PlaybackService] with a [MediaController]. Connecting also
 * starts the service, so nothing else has to.
 *
 * A controller must be used on the thread that made it, so all work runs on [scope], which has
 * to run on the main thread. Calls return before the work is done, and a failure is logged.
 */
class PlaybackControllerImpl(
    private val context: Context,
    private val serviceClass: Class<out MediaSessionService>,
    private val scope: CoroutineScope,
    private val radio: Radio,
    private val continuationState: QueueContinuationState,
) : PlaybackController {

    override val continuation: StateFlow<QueueContinuation?> = continuationState.current
    override val isLoadingMore: StateFlow<Boolean> = continuationState.loading

    override fun loadMore() = continuationState.requestMore()

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _queue = MutableStateFlow<List<MediaItem>>(emptyList())
    override val queue: StateFlow<List<MediaItem>> = _queue.asStateFlow()

    private val _shuffledOrder = MutableStateFlow<List<Int>?>(null)
    override val shuffledOrder: StateFlow<List<Int>?> = _shuffledOrder.asStateFlow()

    private val _sound = MutableStateFlow(PlayerSound())
    override val sound: StateFlow<PlayerSound> = _sound.asStateFlow()

    private val _audio = MutableStateFlow<PlayingAudio?>(null)
    override val audio: StateFlow<PlayingAudio?> = _audio.asStateFlow()

    private val _sleepTimer = MutableStateFlow<SleepTimer?>(null)
    override val sleepTimer: StateFlow<SleepTimer?> = _sleepTimer.asStateFlow()

    private var connection: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var radioSearch: Job? = null

    /** Held by an action of [run], so one that waits doesn't let the next start meanwhile. */
    private val running = Mutex()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val positionSmoother = PositionSmoother()

    init {
        // Connects early so the state is known before anything is played
        connect()
    }

    override fun progress(): Float {
        val controller = controller ?: return 0f
        val duration = controller.duration
        if (duration == C.TIME_UNSET || duration <= 0) return 0f
        return (controller.currentPosition.toFloat() / duration).coerceIn(0f, 1f)
    }

    override fun togglePlay() = run("toggle play") { controller ->
        if (controller.isPlaying) return@run controller.pause()
        // A failure leaves the player idle, playing needs it prepared again
        if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
        controller.play()
    }

    override fun position(): Long =
        positionSmoother.smooth(controller?.currentPosition?.coerceAtLeast(0) ?: 0)

    override fun duration(): Long? =
        controller?.duration?.takeIf { it != C.TIME_UNSET && it > 0 }

    override fun clipStart(): Long =
        controller?.currentMediaItem?.clippingConfiguration?.startPositionMs ?: 0

    override suspend fun buffered(): Long = withContext(Dispatchers.Main.immediate) {
        val answer = controller?.sendCustomCommand(BufferedCommand.COMMAND, Bundle.EMPTY)?.await()
        answer?.let { BufferedCommand.bufferedOf(it.extras) } ?: 0
    }

    override fun setSpeed(speed: Float) = run("set the speed to $speed") {
        it.setPlaybackSpeed(speed.coerceIn(MIN_SPEED_PITCH, MAX_SPEED_PITCH))
    }

    override fun setPitch(pitch: Float) = run("set the pitch to $pitch") {
        it.playbackParameters =
            PlaybackParameters(
                it.playbackParameters.speed,
                pitch.coerceIn(MIN_SPEED_PITCH, MAX_SPEED_PITCH)
            )
    }

    override fun setVolume(volume: Float) = run("set the volume to $volume") {
        it.volume = volume.coerceIn(0f, 1f)
    }

    override fun next() = run("skip to next") { it.seekToNext() }

    override fun remove(items: List<MediaItem>) =
        run("remove ${items.size} songs") { controller ->
            val ids = items.mapTo(HashSet(), MediaItem::mediaId)
            controller.removeAll((0 until controller.mediaItemCount).filter {
                controller.getMediaItemAt(it).mediaId in ids
            })
        }

    override fun remove(index: Int) = run("remove item $index") { it.removeAt(index) }

    override fun remove(start: Int, end: Int) = run("remove items $start to $end") { controller ->
        controller.removeAll(start.coerceAtLeast(0) until end.coerceAtMost(controller.mediaItemCount))
    }

    override fun clear() {
        // A radio still looking would queue its songs again
        radioSearch?.cancel()
        continuationState.clear()
        run("clear the queue") { controller ->
            val index = controller.currentMediaItemIndex
            val count = controller.mediaItemCount
            if (index !in 0 until count) return@run
            // The ones after it first, the current one keeps its index for the rest
            controller.removeMediaItems(index + 1, count)
            controller.removeMediaItems(0, index)
        }
    }

    override fun move(from: Int, to: Int) = run("move item $from to $to") { controller ->
        val count = controller.mediaItemCount
        if (from !in 0 until count || to !in 0 until count || from == to) return@run
        controller.moveMediaItem(from, to)
    }

    override fun jumpTo(index: Int) = run("jump to item $index") { controller ->
        if (index !in 0 until controller.mediaItemCount) return@run
        controller.seekToDefaultPosition(index)
        if (controller.playbackState == Player.STATE_IDLE) controller.prepare()
        controller.play()
    }

    override fun previous() = run("skip to previous") { it.seekToPrevious() }

    override fun seekTo(positionMs: Long) = run("seek to $positionMs") {
        positionSmoother.reset()
        it.seekTo(positionMs)
    }

    // The player keeps repeating one and shuffling apart, see KreatePlayer
    override fun toggleShuffle() = run("toggle shuffle") {
        it.shuffleModeEnabled = !it.shuffleModeEnabled
    }

    override fun cycleRepeat() = run("change the repeat mode") {
        it.repeatMode = it.repeatMode.toRepeatMode().next.toPlayerMode()
    }

    override fun resetModes() = run("reset shuffle and repeat") {
        it.sendCustomCommand(ResetModesCommand.COMMAND, Bundle.EMPTY)
    }

    override fun stop() {
        // A radio still looking would queue its songs again
        radioSearch?.cancel()
        run("stop") { controller ->
            controller.stop()
            controller.clearMediaItems()
        }
    }

    override fun startSleepTimer(duration: Duration?) = run("start a sleep timer") {
        it.sendCustomCommand(SleepTimerCommands.START, SleepTimerCommands.startArgs(duration))
    }

    override fun changeSleepTimer(action: SleepTimerAction) = run("$action the sleep timer") {
        it.sendCustomCommand(SleepTimerCommands.of(action), Bundle.EMPTY)
    }

    @OptIn(UnstableApi::class)
    override fun audioSessionId(): Int? = controller?.sessionExtras
        ?.getInt(EXTRA_AUDIO_SESSION_ID, C.AUDIO_SESSION_ID_UNSET)
        ?.takeIf { it != C.AUDIO_SESSION_ID_UNSET }

    override fun play(items: List<MediaItem>, index: Int, continuation: QueueContinuation?) =
        run("play ${items.size} items") { controller ->
            if (items.isEmpty()) return@run
            controller.setMediaItems(items, index.coerceIn(0, items.lastIndex), C.TIME_UNSET)
            // The service dropped the old one with the queue, this reaches it after
            continuation?.let { controller.continueWith(it, items.size) }
            controller.prepare()
            controller.play()
        }

    /**
     * Gives the queue [continuation], see [SetContinuationCommand]. The service waits for the
     * queue to be [count] songs long before it judges how many are left.
     */
    private fun MediaController.continueWith(continuation: QueueContinuation, count: Int) {
        sendCustomCommand(
            SetContinuationCommand.COMMAND,
            SetContinuationCommand.args(continuation, count),
        )
    }

    override fun radio(seed: MediaItem, append: Boolean) {
        radioSearch?.cancel()
        if (!append) play(listOf(seed))
        radioSearch = scope.launch {
            val similar = try {
                radio.start(seed, RADIO_SIZE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't find songs like ${seed.mediaId}" }
                return@launch
            }
            run("queue ${similar.items.size} songs like ${seed.mediaId}") { controller ->
                if (append) {
                    val queued = (0 until controller.mediaItemCount)
                        .mapTo(HashSet()) { controller.getMediaItemAt(it).mediaId }
                    val added = similar.items.filter { it.mediaId !in queued }
                    val wasEmpty = controller.mediaItemCount == 0
                    val count = controller.mediaItemCount + added.size
                    controller.addMediaItems(added)
                    // The radio goes on once the queue runs low, unless something else does
                    similar.next
                        ?.takeIf { continuationState.current.value == null }
                        ?.let { controller.continueWith(it, count) }
                    // Ready to play, the user starts it
                    if (wasEmpty && added.isNotEmpty()) controller.prepare()
                    return@run
                }
                // The user started something else meanwhile
                if (controller.mediaItemCount == 0 ||
                    controller.getMediaItemAt(0).mediaId != seed.mediaId
                ) return@run
                val count = controller.mediaItemCount + similar.items.size
                controller.addMediaItems(similar.items)
                similar.next?.let { controller.continueWith(it, count) }
            }
        }
    }

    override fun follow(seed: MediaItem, items: List<MediaItem>) =
        run("queue ${items.size} items after ${seed.mediaId}") { controller ->
            // The user started something else meanwhile
            if (controller.mediaItemCount == 0 ||
                controller.getMediaItemAt(0).mediaId != seed.mediaId
            ) return@run
            controller.addMediaItems(items)
        }

    override fun dropContinuation(continuation: QueueContinuation) =
        run("drop a continuation") { continuationState.drop(continuation) }

    override fun add(
        items: List<MediaItem>,
        index: Int,
        continuation: QueueContinuation?,
        onContinued: () -> Unit,
    ) =
        run("add ${items.size} items at $index") { controller ->
            if (items.isEmpty()) return@run
            val count = controller.mediaItemCount
            val at = index.coerceIn(0, count)
            if (count > 0 && at == controller.currentMediaItemIndex + 1) {
                // The service adds them, it knows where they go in the shuffled order
                val result = controller
                    .sendCustomCommand(PlayNextCommand.COMMAND, PlayNextCommand.args(items))
                    .await()
                if (result.resultCode != SessionResult.RESULT_SUCCESS)
                    Logger.w(tag = TAG) { "The service refused to add items next: ${result.resultCode}" }
            } else {
                controller.addMediaItems(at, items)
            }
            // The queue didn't have a continuation yet, or this is its first songs
            if (continuation != null && continuationState.current.value == null) {
                controller.continueWith(continuation, count + items.size)
                onContinued()
            }
            // Ready to play, the user starts it
            if (count == 0) controller.prepare()
        }

    override fun restore(items: List<MediaItem>, index: Int, positionMs: Long, play: Boolean) =
        run("restore ${items.size} items") { controller ->
            if (items.isEmpty()) return@run
            controller.setMediaItems(items, index.coerceIn(0, items.lastIndex), positionMs)
            controller.prepare()
            if (play) controller.play()
        }

    /**
     * Runs [action] with the connected controller. It waits for the connection, the actions of
     * calls made meanwhile run in the order of the calls.
     */
    private fun run(what: String, action: suspend (MediaController) -> Unit) {
        scope.launch {
            try {
                running.withLock { action(connect().await()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e(e, TAG) { "Couldn't $what" }
            }
        }
    }

    /**
     * Lets go of the service, so it can end. Nothing plays until the next call, which connects
     * again, or [connect].
     */
    fun disconnect() {
        radioSearch?.cancel()
        connection?.let(MediaController::releaseFuture)
        connection = null
        controller = null
        _state.value = PlaybackState()
        _queue.value = emptyList()
        _shuffledOrder.value = null
        _sleepTimer.value = null
        _audio.value = null
        _sound.value = PlayerSound()
    }

    /**
     * The connection that is running or being made, a new one when there is none or the service
     * went away since, for example after the user swiped the app away.
     */
    fun connect(): ListenableFuture<MediaController> {
        connection?.takeIf { !it.isDone || it.isUsable() }?.let { return it }

        val token = SessionToken(context, ComponentName(context, serviceClass))
        val future = MediaController.Builder(context, token)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(disconnected: MediaController) {
                    if (controller !== disconnected) return
                    controller = null
                    _state.value = PlaybackState()
                    _queue.value = emptyList()
                    _shuffledOrder.value = null
                    _sleepTimer.value = null
                    _audio.value = null
                    _sound.value = PlayerSound()
                }

                // The service keeps the sleep timer, see SleepTimerRunner
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
                    if (controller === this@PlaybackControllerImpl.controller)
                        _sleepTimer.value = extras.sleepTimer()
                }
            })
            .buildAsync()
        connection = future

        scope.launch {
            try {
                val connected = future.await()
                // Let go of meanwhile, see disconnect
                if (connection !== future) return@launch
                controller = connected
                connected.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) {
                        if (events.contains(Player.EVENT_TIMELINE_CHANGED))
                            publishQueue(connected)
                        else if (events.contains(Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED))
                            publishShuffledOrder(connected)
                        publish(
                            connected,
                            jumped = events.contains(Player.EVENT_POSITION_DISCONTINUITY),
                        )
                        publishSound(connected)
                        publishAudio(connected)
                    }
                })
                publishQueue(connected)
                publish(connected)
                publishSound(connected)
                publishAudio(connected)
                _sleepTimer.value = connected.sessionExtras.sleepTimer()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.e(e, TAG) { "Couldn't connect" }
            }
        }
        return future
    }

    private fun publish(controller: MediaController, jumped: Boolean = false) {
        _state.value = PlaybackState(
            current = controller.currentMediaItem,
            index = if (controller.mediaItemCount > 0) controller.currentMediaItemIndex else -1,
            isPlaying = controller.isPlaying,
            isEnded = controller.playbackState == Player.STATE_ENDED,
            repeatMode = controller.repeatMode.toRepeatMode(),
            isShuffled = controller.shuffleModeEnabled,
            jumps = _state.value.jumps + if (jumped) 1 else 0,
        )
    }

    private fun publishSound(controller: MediaController) {
        _sound.value = PlayerSound(
            speed = controller.playbackParameters.speed,
            pitch = controller.playbackParameters.pitch,
            volume = controller.volume,
        )
    }

    private fun publishAudio(controller: MediaController) {
        val format = controller.currentTracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
            ?.let { group ->
                (0 until group.length).firstOrNull(group::isTrackSelected)
                    ?.let(group::getTrackFormat)
            }
        _audio.value = format?.let {
            PlayingAudio(
                mimeType = it.sampleMimeType,
                codecs = it.codecs,
                bitrate = it.bitrate.takeIf { value -> value > 0 },
                sampleRate = it.sampleRate.takeIf { value -> value > 0 },
                channels = it.channelCount.takeIf { value -> value > 0 },
            )
        }
    }

    private fun publishQueue(controller: MediaController) {
        _queue.value = List(controller.mediaItemCount, controller::getMediaItemAt)
        publishShuffledOrder(controller)
    }

    private fun publishShuffledOrder(controller: MediaController) {
        _shuffledOrder.value =
            if (controller.shuffleModeEnabled) controller.currentTimeline.shuffledOrder() else null
    }

    /**
     * Takes the items at [indexes] out of the queue. The current one, when it is among them, goes
     * last: the others first, so moving on never lands on one of them, then it stops the player
     * when nothing else comes next, since removing it would end the queue on the item before it.
     */
    private suspend fun MediaController.removeAll(indexes: Iterable<Int>) {
        val removesCurrent = currentMediaItemIndex in indexes.toSet()
        for (index in indexes.sortedDescending()) {
            if (index == currentMediaItemIndex || index !in 0 until mediaItemCount) continue
            removeMediaItem(index)
        }
        if (!removesCurrent) return

        val next = nextMediaItemIndex
        if (next == C.INDEX_UNSET || next == currentMediaItemIndex) stop()
        removeAt(currentMediaItemIndex)
    }

    /** Takes the item at [index] out of the queue, moving on first when it is the current one. */
    private suspend fun MediaController.removeAt(index: Int) {
        if (index !in 0 until mediaItemCount) return
        if (index == currentMediaItemIndex) {
            // Counts repeating one as not repeating, and wraps around when repeating all
            val next = nextMediaItemIndex
            // Moving on first, removing the current item while repeating one would end the queue
            // even with items after it: the player looks for what follows it by repeating it
            if (next != C.INDEX_UNSET && next != index) {
                seekToNextMediaItem()
                // The player's analytics hand out the events of a main thread turn together, by
                // kind rather than time: with the removal among them, the seek's older events
                // end the song's play before it began, a crash in PlaybackStatsListener
                awaitMainTurn()
            }
        }
        // With nothing else to play, removing it ends the queue
        removeMediaItem(index)
    }

    /** Suspends until what the main thread has queued so far has run. */
    private suspend fun awaitMainTurn() = suspendCancellableCoroutine { continuation ->
        val resume = Runnable { continuation.resume(Unit) }
        mainHandler.post(resume)
        continuation.invokeOnCancellation { mainHandler.removeCallbacks(resume) }
    }

    private fun ListenableFuture<MediaController>.isUsable(): Boolean =
        !isCancelled && runCatching { get().isConnected }.getOrDefault(false)

    private companion object {

        const val TAG = "PlaybackController"
    }
}

private fun @Player.RepeatMode Int.toRepeatMode(): RepeatMode = when (this) {
    Player.REPEAT_MODE_ONE -> RepeatMode.ONE
    Player.REPEAT_MODE_ALL -> RepeatMode.ALL
    else -> RepeatMode.OFF
}

private fun RepeatMode.toPlayerMode(): @Player.RepeatMode Int = when (this) {
    RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    RepeatMode.ALL -> Player.REPEAT_MODE_ALL
}

/**
 * Positions of the timeline's items in the order they play while shuffled, from the first. A
 * controller's timeline carries the player's shuffled order.
 */
fun Timeline.shuffledOrder(): List<Int> {
    if (isEmpty) return emptyList()
    val order = ArrayList<Int>(windowCount)
    var index = getFirstWindowIndex(true)
    while (index != C.INDEX_UNSET) {
        order += index
        // Without repeating, or the walk would go around for ever
        index = getNextWindowIndex(index, Player.REPEAT_MODE_OFF, true)
    }
    return order
}
