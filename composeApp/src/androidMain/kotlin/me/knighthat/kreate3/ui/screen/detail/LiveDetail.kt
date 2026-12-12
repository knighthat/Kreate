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

@file:JvmName("SharedLiveDetail")

package me.knighthat.kreate3.ui.screen.detail

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_server_certificate_changed
import me.knighthat.kreate3.composeapp.resources.error_server_certificate_untrusted
import me.knighthat.kreate3.composeapp.resources.error_server_code
import me.knighthat.kreate3.composeapp.resources.error_server_load
import me.knighthat.kreate3.composeapp.resources.error_server_not_configured
import me.knighthat.kreate3.composeapp.resources.error_server_off
import me.knighthat.kreate3.composeapp.resources.error_server_unexpected
import me.knighthat.kreate3.composeapp.resources.error_server_unreachable
import me.knighthat.kreate3.composeapp.resources.error_source_refused
import me.knighthat.kreate3.composeapp.resources.error_unreachable
import me.knighthat.kreate3.composeapp.resources.screen_title_network
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.provider.jellyfin.JellyfinException
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import me.knighthat.kreate3.provider.youtube.YouTubeBrowse
import me.knighthat.kreate3.provider.youtube.YouTubeException
import me.knighthat.kreate3.source.withoutDislikedSongs
import me.knighthat.kreate3.ui.component.UiText
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.sourceName
import me.knighthat.kreate3.ui.navigation.Tab
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/**
 * Where fetching an item of an online catalog or the OpenSubsonic server stands. What it fetched is only kept by the screen,
 * never stored.
 */
sealed interface LiveState<out T> {

    data object Loading : LiveState<Nothing>

    data class Ready<T>(val value: T) : LiveState<T>

    data class Failed(val reason: String) : LiveState<Nothing>
}

/**
 * Fetches an item of an online catalog when its screen opens, see [LiveDetailScreen]. Subclasses
 * call [load] once from their `init`, after their own properties are set.
 *
 * @param context for the texts of what went wrong
 * @param dislikedIds see [me.knighthat.kreate3.database.repository.UserSongRepository.dislikedIds]
 * @param background where [fetch] runs, never the main thread
 */
abstract class LiveDetailViewModel<T : Any>(
    protected val context: Context,
    dislikedIds: Flow<Set<String>>,
    private val background: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private val _state = MutableStateFlow<LiveState<T>>(LiveState.Loading)
    private val _pulling = MutableStateFlow(false)
    private var job: Job? = null

    /** Whether the user's pull to refresh is waiting for the item, see [pull]. */
    val pulling: StateFlow<Boolean> = _pulling.asStateFlow()

    /** Ids of the songs the user disliked, they're never shown. */
    protected val disliked: StateFlow<Set<String>> =
        dislikedIds.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** What [fetch] gave as it is, the songs the user disliked too: for a list that shows them. */
    protected val unfiltered: StateFlow<LiveState<T>> = _state.asStateFlow()

    /** What [fetch] gave, without the songs the user disliked, also the ones disliked meanwhile. */
    val state: StateFlow<LiveState<T>> = combine(_state, disliked) { state, ids ->
        if (state is LiveState.Ready && ids.isNotEmpty())
            LiveState.Ready(state.value.withoutSongs(ids))
        else
            state
    }
        .flowOn(background)
        .stateIn(viewModelScope, SharingStarted.Eagerly, LiveState.Loading)

    /** What [load] says when [fetch] finds nothing, like "YouTube doesn't have this album". */
    protected abstract suspend fun notFound(): String

    /** @return `null` when the catalog doesn't have the item */
    protected abstract suspend fun fetch(): T?

    /** The item without the songs whose id is in [disliked], the rest as it is. */
    protected abstract fun T.withoutSongs(disliked: Set<String>): T

    /** Changes what [fetch] gave in place, nothing happens before it arrived. */
    protected fun amend(change: T.() -> T) {
        _state.update { if (it is LiveState.Ready) LiveState.Ready(it.value.change()) else it }
    }

    /** Starts over, also after a failure. */
    fun load() {
        job?.cancel()
        job = viewModelScope.launch {
            _state.value = LiveState.Loading
            _state.value = fetchState()
        }
    }

    /**
     * Fetches the item again because the user pulled the screen down, [pulling] meanwhile. What
     * the screen shows stays until the new one is there; when it can't be fetched the screen keeps
     * it and [onFailed] gets what to tell the user, on the main thread. Does nothing before the
     * first fetch is done, [load] retries those.
     */
    fun pull(onFailed: (String) -> Unit) {
        if (_pulling.value || _state.value !is LiveState.Ready) return
        _pulling.value = true
        job = viewModelScope.launch {
            try {
                when (val fetched = fetchState()) {
                    is LiveState.Ready -> _state.value = fetched
                    is LiveState.Failed -> onFailed(fetched.reason)
                    LiveState.Loading -> Unit
                }
            } finally {
                _pulling.value = false
            }
        }
    }

    /** What [fetch] gives, or why it can't. */
    private suspend fun fetchState(): LiveState<T> =
        try {
            // Turning the answer into the page takes long, never on the main thread
            withContext(background) { fetch() }?.let { LiveState.Ready(it) }
                ?: LiveState.Failed(notFound())
        } catch (e: CancellationException) {
            throw e
        } catch (e: YouTubeException) {
            LiveState.Failed(e.reason())
        } catch (e: ServerException) {
            LiveState.Failed(e.reason())
        } catch (e: JellyfinException) {
            LiveState.Failed(e.reason())
        }
}

/**
 * What [block] asks the server, `null` when the server can't or won't answer. For what a screen
 * shows when there is some and does without otherwise, like an album's notes.
 */
suspend fun <T> askServerOrNull(block: suspend () -> T?): T? =
    try {
        block()
    } catch (_: ServerException) {
        null
    }

/** What a screen of the OpenSubsonic server says when the provider gives nothing. */
suspend fun serverOff(): String = getString(
    Res.string.error_server_off,
    sourceName(Origin.OPEN_SUBSONIC).get(),
    getString(Res.string.screen_title_network),
)

/**
 * What a screen of YouTube says when it doesn't have the item: [withName] says it with the item's
 * [name], [without] while the name isn't known.
 */
suspend fun youTubeNotFound(
    name: String?,
    withName: StringResource,
    without: StringResource,
): String = named(name, withName, without, UiText.Res(Res.string.source_ytm)).get()

/** What to tell the user when YouTube couldn't be reached or refused. */
suspend fun YouTubeException.reason(): String {
    val youTube = getString(Res.string.source_ytm)
    return if (status == null && !signedOut) {
        getString(Res.string.error_unreachable, youTube)
    } else {
        getString(Res.string.error_source_refused, youTube, message.orEmpty())
    }
}

/** What a screen of the Jellyfin server says when the provider gives nothing. */
suspend fun jellyfinOff(): String = getString(
    Res.string.error_server_off,
    sourceName(Origin.JELLYFIN).get(),
    getString(Res.string.screen_title_network),
)

/** What to tell the user when the Jellyfin server couldn't give an item. */
suspend fun JellyfinException.reason(): String {
    val server = sourceName(Origin.JELLYFIN).get()
    return when (this) {
        is JellyfinException.Unauthorized -> getString(
            Res.string.error_server_not_configured,
            server,
            getString(Res.string.screen_title_network),
        )

        is JellyfinException.Refused -> getString(
            Res.string.error_source_refused,
            server,
            getString(Res.string.error_server_code, status),
        )

        is JellyfinException.NotJellyfin -> getString(Res.string.error_server_unexpected, server)
        is JellyfinException.Unreachable -> getString(
            Res.string.error_server_unreachable,
            server,
            cause?.message.orEmpty(),
        )
    }
}

/** What to tell the user when the OpenSubsonic server couldn't give an item. */
suspend fun ServerException.reason(): String {
    val server = sourceName(Origin.OPEN_SUBSONIC).get()
    return when (val check = check) {
        is ServerCheck.Rejected -> getString(
            Res.string.error_source_refused,
            server,
            check.message.ifEmpty { getString(Res.string.error_server_code, check.code) },
        )

        is ServerCheck.Unreachable ->
            getString(Res.string.error_server_unreachable, server, check.reason)

        is ServerCheck.UntrustedCertificate ->
            getString(Res.string.error_server_certificate_untrusted, server)

        is ServerCheck.CertificateChanged -> getString(
            Res.string.error_server_certificate_changed,
            server,
            getString(Res.string.screen_title_network),
        )

        ServerCheck.NotSubsonic -> getString(Res.string.error_server_unexpected, server)
        ServerCheck.NotConfigured -> getString(
            Res.string.error_server_not_configured,
            server,
            getString(Res.string.screen_title_network),
        )

        else -> getString(Res.string.error_server_load, server)
    }
}

/**
 * A row of items fetched live, like "Singles & EPs" of an artist, each with the [Tab] of its kind.
 *
 * @property more the page with every item of the row, `null` when the row shows all of them
 */
data class LiveSection(
    val title: String?,
    val items: List<Pair<Tab, MediaItem>>,
    val more: YouTubeBrowse? = null,
)

/** The rows without the songs whose id is in [disliked], a row left with nothing goes too. */
@JvmName("sectionsWithoutDislikedSongs")
fun List<LiveSection>.withoutDislikedSongs(disliked: Set<String>): List<LiveSection> =
    mapNotNull { section ->
        section.copy(items = section.items.withoutDislikedSongs(disliked))
            .takeIf { it.items.isNotEmpty() }
    }
