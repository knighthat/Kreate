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

package me.knighthat.kreate3.ui.screen.home

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.paging.cachedIn
import androidx.paging.map
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.database.repository.PlaylistRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.model.PlaylistListSort
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.playback.isOnline
import me.knighthat.kreate3.playlist.CreatedPlaylist
import me.knighthat.kreate3.playlist.CreatedPlaylists
import me.knighthat.kreate3.playlist.ImportStep
import me.knighthat.kreate3.playlist.ImportTask
import me.knighthat.kreate3.playlist.ImportingPlaylist
import me.knighthat.kreate3.playlist.PlaylistImporter
import me.knighthat.kreate3.playlist.PlaylistToImport
import me.knighthat.kreate3.playlist.importFailedMessage
import me.knighthat.kreate3.playlist.importMessage
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.provider.jellyfin.JellyfinProvider
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.CollectionSongs
import me.knighthat.kreate3.source.livePlaylists
import me.knighthat.kreate3.source.playlistsSynced
import me.knighthat.kreate3.ui.component.toMediaItem
import me.knighthat.kreate3.ui.navigation.Tab
import me.knighthat.kreate3.ui.screen.ItemSearch
import me.knighthat.kreate3.ui.screen.SearchText
import me.knighthat.kreate3.ui.screen.account.WHILE_SHOWN

/**
 * The playlists of the active user, then their playlists on the external sources. Pages are kept while the screen lives.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HomePlaylistsViewModel(
    private val playlistRepository: PlaylistRepository,
    private val library: CollectionSongs,
    openSubsonic: OpenSubsonicProvider,
    jellyfin: JellyfinProvider,
    youTube: YouTubeProvider,
    private val context: Context,
    private val importer: PlaylistImporter,
    private val notifier: Notifier,
    private val scope: CoroutineScope,
    createdPlaylists: CreatedPlaylists,
) : ViewModel() {

    private val remote = LiveItems(viewModelScope, ::playlistsSynced) {
        livePlaylists(openSubsonic, youTube, jellyfin)
    }

    val filter = OriginFilter(
        viewModelScope,
        Preferences.HOME_PLAYLISTS_ORIGINS,
        Preferences.HOME_PLAYLISTS_EXCLUDED_ORIGINS,
        stored = playlistRepository.origins(),
        liveItems = remote.items,
    )

    private val _monthly = MutableStateFlow(Requirement.NEUTRAL)

    /**
     * Whether playlists can be picked by being monthly ones: those are the app's own, only while
     * the user has some of its own and the origin filter shows them.
     */
    val offersMonthly: StateFlow<Boolean> =
        combine(playlistRepository.origins(), filter.choice) { stored, picked ->
            Origin.LOCAL in stored && picked.keeps(Origin.LOCAL)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /**
     * Whether the tab's playlists show by being monthly ones, neutral at first. It lives with the
     * view model, as long as the tab is in the back stack; it is kept while [offersMonthly] is off,
     * and applies again once it is on.
     */
    val monthly: StateFlow<Requirement> = _monthly.asStateFlow()

    // The filter as it applies
    private val appliedMonthly =
        combine(_monthly, offersMonthly) { picked, offered ->
            if (offered) picked else Requirement.NEUTRAL
        }.stateIn(viewModelScope, SharingStarted.Eagerly, Requirement.NEUTRAL)

    /**
     * What the search bar holds: the tab shows only the playlists whose name contains it, every
     * one while blank. The playlists still being imported show whatever it holds.
     */
    val search = SearchText()

    private val searcher = ItemSearch.forItems()

    private val createdSearcher =
        ItemSearch<CreatedPlaylist>(listOf { it.name }) { playlist, query ->
            playlist.name.contains(query, ignoreCase = true)
        }

    /**
     * What the tab is sorted by, the first before the second and so on, then by name; see
     * [Preferences.HOME_PLAYLISTS_SORT]. The playlists of the external sources come after the
     * stored ones in the order they were fetched, and a fuzzy search lists its playlists best
     * match first.
     */
    val sort = Preferences.HOME_PLAYLISTS_SORT.state

    /**
     * Whether the tab runs from the end of its order, see [Preferences.HOME_PLAYLISTS_REVERSED].
     */
    val reversed = Preferences.HOME_PLAYLISTS_REVERSED.state

    val playlists = combine(
        combine(
            filter.choice,
            appliedMonthly,
            search.request.map { if (it.fuzzy) "" else it.query }.distinctUntilChanged(),
            ::Triple
        ),
        sort,
        reversed,
        ::Triple,
    )
        .flatMapLatest { (pick, sorted, reversed) ->
            val (picked, only, query) = pick
            playlistRepository.all(
                sortedBy = sorted,
                reversed = reversed,
                origins = picked.shown,
                monthly = only,
                excluded = picked.excluded,
                query = query,
            )
        }
        .map { page -> page.map { it.toMediaItem() } }
        .cachedIn(viewModelScope)

    /**
     * What the tab shows: the stored playlists and the live ones of the sources as one list in the
     * order of [sort] and [reversed] (see [mergeLive]), narrowed by the search; a fuzzy search
     * lists them best match first instead. The phone's tab shows it, [playlists] and [live] are what
     * the TV's page reads.
     */
    val shown: StateFlow<SortedItems> = combine(
        combine(filter.choice, appliedMonthly, ::Pair),
        sort,
        reversed,
        ::Triple,
    )
        .flatMapLatest { (pick, sorted, reversed) ->
            val (picked, only) = pick
            combine(
                playlistRepository.observeList(
                    sortedBy = sorted,
                    reversed = reversed,
                    origins = picked.shown,
                    monthly = only,
                    excluded = picked.excluded,
                ),
                filter.live,
            ) { stored, live ->
                val items = mergeLive(
                    stored = stored.map { it.toMediaItem() },
                    live = if (only.keeps(false)) live else emptyList(),
                    sortedBy = sorted,
                    reversed = reversed,
                    keys = PlaylistListSort::liveKey,
                    name = PlaylistListSort.NAME,
                    first = stored.filter { it.isPinned }.mapTo(HashSet()) { it.id.toString() },
                )
                SortedItems(items, "$sorted/$reversed")
            }
        }
        .onStart { remote.awaitFirstFetch() }
        .combine(search.request) { list, request ->
            list.copy(items = searcher.narrow(list.items, request))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            WHILE_SHOWN,
            SortedItems(emptyList(), "${sort.value}/${reversed.value}"),
        )

    /** The playlists of the server and of YouTube, fetched live and never stored. */
    val live: StateFlow<List<MediaItem>> =
        // None of them is monthly
        combine(filter.live, appliedMonthly, search.request) { list, only, request ->
            if (only.keeps(false)) searcher.narrow(list, request) else emptyList()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, filter.live.value)

    /**
     * The playlists of files being imported that aren't made yet, shown above the others whatever
     * the filter.
     */
    val importing: StateFlow<List<ImportingPlaylist>> = importer.importing

    /**
     * The playlists just made on YouTube that its library doesn't list yet, shown above the
     * others while the filter shows YouTube's playlists.
     */
    val created: StateFlow<List<CreatedPlaylist>> =
        combine(
            createdPlaylists.waiting,
            filter.choice,
            appliedMonthly,
            search.request,
        ) { list, picked, only, request ->
            if (!only.keeps(false) || !picked.keeps(Origin.YOUTUBE))
                emptyList()
            else
                createdSearcher.narrow(list, request)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // A playlist made on YouTube is listed now, or won't be soon, or one was deleted from a
        // menu: show the list as it is
        viewModelScope.launch { createdPlaylists.settled.collect { remote.reload() } }
    }

    /** Whether the user's pull to refresh is waiting for the items of the external sources. */
    val pulling: StateFlow<Boolean> = remote.pulling

    // Files read while another waited for its answer wait behind it
    private val pendingImports = MutableStateFlow<List<PendingImport>>(emptyList())

    /**
     * A read playlist file waiting for the user to say whether to look its YouTube songs up, the
     * first of those read.
     */
    val pendingImport: StateFlow<PendingImport?> = pendingImports
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Fetches the playlists of the server and of YouTube again, call it when the tab shows. Each
     * adds nothing while it isn't set up.
     */
    fun refresh() = remote.refresh()

    /** Fetches them again because the user pulled the list down. */
    fun pull() = remote.pull()

    /** Moves [monthly]'s chip to its next state, see [Requirement.next]. */
    fun toggleMonthly() = _monthly.update { it.next() }

    /** One playlist of the list at random, `null` when the list is empty. */
    suspend fun random(): MediaItem? {
        val picked = filter.choice.value
        val only = appliedMonthly.value
        val request = search.currentRequest
        // A fuzzy search is what shown holds
        if (request.fuzzy)
            return shown.value.items.randomOrNull()
        val query = request.query
        val stored = playlistRepository.count(picked.shown, only, picked.excluded, query)
        return pickRandom(stored, live.value) {
            playlistRepository.random(picked.shown, only, picked.excluded, query)?.toMediaItem()
        }
    }

    /**
     * The songs of one playlist of the list at random, as tapping it plays them; empty when the
     * list is, or the playlist's source can't give them.
     */
    suspend fun randomSongs(): List<MediaItem> {
        val playlist = random() ?: return emptyList()
        return try {
            library.songsOf(Tab.PLAYLISTS, playlist)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't get the songs of ${playlist.mediaId}" }
            emptyList()
        }
    }

    /**
     * Reads the playlist file at [uri]. When it has YouTube songs and the device is online, or
     * tracks of another service to search for, it waits in [pendingImport] for [answerLookUp],
     * otherwise its local playlists are made right away, from the file's values. It runs on the app's scope, leaving the tab doesn't stop it; it shows
     * in [importing] meanwhile, and the user is told how it went.
     */
    fun importFile(uri: Uri) {
        scope.launch {
            // The file picker just closed: the screen may not show messages again yet, and a
            // quick answer (a wrong file, a small import) would go to the system or be dropped
            val task = importer.startImport(uri)
            notifier.awaitScreen()
            val playlists = try {
                importer.readCsv(uri)
            } catch (e: CancellationException) {
                task.close()
                throw e
            } catch (e: Exception) {
                task.close()
                Logger.w(e, TAG) { "Couldn't read the playlist file" }
                notifier.post(importFailedMessage(context.resources, e))
                return@launch
            }
            val youTubeSongs = playlists.asSequence()
                .flatMap { it.songs }
                .filter { it.origin == Origin.YOUTUBE && it.id.isNotEmpty() }
                .distinctBy { it.id }
                .count()
            // Tracks of another service go in only once searched for, offline too it's asked
            val tracks = importer.tracksToMatch(playlists)
            // Offline there's nothing to look up with, the file goes in as it is
            if (tracks > 0 || youTubeSongs > 0 && context.isOnline()) {
                task.playlists(playlists.map { it.name })
                task.step(ImportStep.WAITING)
                pendingImports.update { it + PendingImport(playlists, youTubeSongs, tracks, task) }
            } else {
                import(playlists, lookUp = false, task)
            }
        }
    }

    /**
     * The answer to [pendingImport]: `true` looks its YouTube songs up again first, `false`
     * imports them as the file has them, `null` drops the import.
     */
    fun answerLookUp(lookUp: Boolean?) {
        val pending = pendingImports.value.firstOrNull() ?: return
        pendingImports.update { it - pending }
        if (lookUp == null)
            pending.task.close()
        else
            scope.launch { import(pending.playlists, lookUp, pending.task) }
    }

    /**
     * The answer to [pendingImport] when it has tracks to search for ([PendingImport.tracks]):
     * `null` drops the import, a name searches for them into a playlist of that name (ends
     * trimmed). The tracks of an Exportify file are one playlist; a file of several keeps their
     * names.
     */
    fun answerSearch(name: String?) {
        val pending = pendingImports.value.firstOrNull() ?: return
        pendingImports.update { it - pending }
        if (name == null) {
            pending.task.close()
            return
        }
        val playlists = pending.playlists.singleOrNull()
            ?.let { listOf(it.copy(name = name.trim())) }
            ?: pending.playlists
        pending.task.playlists(playlists.map { it.name })
        scope.launch { import(playlists, lookUp = false, pending.task) }
    }

    private suspend fun import(
        playlists: List<PlaylistToImport>,
        lookUp: Boolean,
        task: ImportTask,
    ) {
        val message = try {
            importMessage(context.resources, importer.importPlaylists(playlists, lookUp, task))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't import playlists" }
            importFailedMessage(context.resources, e)
        }
        notifier.post(message)
    }

    // Files still waiting for their answer are dropped with the tab: take their placeholders away
    override fun onCleared() {
        pendingImports.getAndUpdate { emptyList() }.forEach { it.task.close() }
    }

    private companion object {
        const val TAG = "HomePlaylists"
    }
}

/**
 * A playlist file read but not imported yet.
 *
 * @property playlists what the file holds
 * @property youTubeSongs how many different YouTube songs it has
 * @property tracks how many tracks of another service it has to search for, see
 * [PlaylistImporter.tracksToMatch]; asked about instead of the YouTube songs when there are some
 * @property task its placeholders, closed when the import is dropped
 */
class PendingImport(
    val playlists: List<PlaylistToImport>,
    val youTubeSongs: Int,
    val tracks: Int,
    val task: ImportTask,
)
