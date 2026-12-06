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

package me.knighthat.kreate3.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.action_cancel
import me.knighthat.kreate3.composeapp.resources.action_no
import me.knighthat.kreate3.composeapp.resources.action_yes
import me.knighthat.kreate3.composeapp.resources.dialog_body_skip_duplicates
import me.knighthat.kreate3.composeapp.resources.dialog_body_skip_duplicates_1
import me.knighthat.kreate3.composeapp.resources.dialog_title_skip_duplicates
import me.knighthat.kreate3.composeapp.resources.menu_title_add_to_playlist
import me.knighthat.kreate3.composeapp.resources.snackbar_this_album
import me.knighthat.kreate3.composeapp.resources.snackbar_this_artist
import me.knighthat.kreate3.composeapp.resources.snackbar_this_playlist
import me.knighthat.kreate3.composeapp.resources.source_local
import me.knighthat.kreate3.composeapp.resources.status_couldnt_load_playlists
import me.knighthat.kreate3.composeapp.resources.status_no_playlists_to_add_to
import me.knighthat.kreate3.composeapp.resources.status_no_playlists_yet
import me.knighthat.kreate3.database.model.UserPlaylist
import me.knighthat.kreate3.database.repository.PlaylistRepository
import me.knighthat.kreate3.database.repository.RemoteSong
import me.knighthat.kreate3.database.repository.UserSongRepository
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.playback.isMetered
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.youtube.YouTubeProvider
import me.knighthat.kreate3.source.SongStore
import me.knighthat.kreate3.ui.screen.detail.itemName
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val TAG = "AddCollectionToPlaylist"

/**
 * An album, an artist or a playlist whose songs go in a playlist, wherever it is kept.
 *
 * @property id the album's or artist's id, the playlist's database id for the device's, the id the
 * source knows the playlist by for the others
 */
internal class CollectionSource(val kind: CollectionKind, val origin: Origin, val id: String)

/** The songs of a [CollectionSource], by how they get in the playlist. */
private class ListedSongs(val ids: List<String>, val remote: List<RemoteSong>)

/**
 * The songs of [source], as the source listed them: a remote song needs no second request to be
 * stored, what the list gave is all it keeps ([SongStore.storeListed]). The disliked ones are left
 * out.
 *
 * @return `null` when the source is off or doesn't have it
 * @throws Exception when the source can't be asked
 */
private suspend fun listedSongs(
    source: CollectionSource,
    library: UserSongRepository,
    youTube: YouTubeProvider,
    openSubsonic: OpenSubsonicProvider,
): ListedSongs? {
    val remote = when (source.origin) {
        Origin.YOUTUBE -> when (source.kind) {
            CollectionKind.ALBUM -> youTube.albumPage(source.id)?.songs
            CollectionKind.ARTIST -> youTube.artistPage(source.id)?.topSongs
            CollectionKind.PLAYLIST -> youTube.allPlaylistSongs(source.id)
        } ?: return null

        Origin.OPEN_SUBSONIC -> when (source.kind) {
            CollectionKind.ALBUM -> openSubsonic.albumWithSongs(source.id)?.second
            CollectionKind.ARTIST -> openSubsonic.artistWithSongs(source.id)?.songs
            CollectionKind.PLAYLIST -> openSubsonic.playlistWithSongs(source.id)?.songs
        } ?: return null

        else -> {
            val ids = when (source.kind) {
                CollectionKind.ALBUM -> library.listOfAlbum(source.id)
                CollectionKind.ARTIST -> library.listOfArtist(source.id)
                CollectionKind.PLAYLIST -> library.listOfPlaylist(source.id.toLong())
            }.map { it.songId }.distinct()
            return ListedSongs(ids - library.listDislikedIds(), emptyList())
        }
    }
    val disliked = library.listDislikedIds()
    val songs = remote.distinctBy { it.song.id }.filter { it.song.id !in disliked }
    return ListedSongs(songs.map { it.song.id }, songs)
}

/**
 * The playlists the songs of [source] can be put in: the ones made in the app, and the user's own
 * playlists of the source when it is YouTube Music (for a playlist, which YouTube copies as it is)
 * or the OpenSubsonic server. The sheet stays until they are in, a long playlist can take a while.
 *
 * Both remote targets ask first whether to leave out the songs the target has
 * ([SkipDuplicatesDialog]). A playlist of YouTube Music is added as a whole with one request that
 * carries the answer as a flag; the server's songs are added after the target is read, when
 * skipping, which costs data.
 */
@Composable
internal fun CollectionPlaylistPicker(
    source: CollectionSource,
    title: String?,
    onBack: () -> Unit,
    close: (then: () -> Unit) -> Unit,
) {
    val repository = koinInject<PlaylistRepository>()
    val store = koinInject<SongStore>()
    val library = koinInject<UserSongRepository>()
    val youTube = koinInject<YouTubeProvider>()
    val openSubsonic = koinInject<OpenSubsonicProvider>()
    val appScope = koinInject<CoroutineScope>()
    val notifier = LocalNotifier.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf<Any?>(null) }
    var asking by remember { mutableStateOf<UserPlaylist?>(null) }

    val name = itemName(
        title?.takeIf { it.isNotBlank() },
        when (source.kind) {
            CollectionKind.ALBUM -> Res.string.snackbar_this_album
            CollectionKind.ARTIST -> Res.string.snackbar_this_artist
            CollectionKind.PLAYLIST -> Res.string.snackbar_this_playlist
        }
    ).asString()

    val playlists by produceState<List<UserPlaylist>?>(null, repository) {
        value = repository.list(NEWEST_FIRST, setOf(Origin.LOCAL))
    }
    // The device's own playlist can't go in itself
    val local = playlists?.filterNot {
        source.kind == CollectionKind.PLAYLIST && source.origin == Origin.LOCAL &&
                it.id.toString() == source.id
    }
    val hasRemote = source.origin == Origin.OPEN_SUBSONIC ||
            (source.origin == Origin.YOUTUBE && source.kind == CollectionKind.PLAYLIST)
    val remote by produceState(
        if (hasRemote) RemotePlaylists.Loading else RemotePlaylists.None,
        source,
    ) {
        if (!hasRemote) return@produceState
        val own = source.kind == CollectionKind.PLAYLIST
        value = fetchRemote {
            when (source.origin) {
                Origin.YOUTUBE -> youTube.playlistPage(source.id)?.songs?.firstOrNull()
                    // The options are asked for a song, any one
                    ?.let { youTube.addablePlaylists(it.song.id) }
                    ?.filterNot { it.remoteId == source.id }

                else -> openSubsonic.addablePlaylists()
                    ?.filterNot { own && it.remoteId == source.id }
            }
        }
    }
    val sourceName = when (source.origin) {
        Origin.OPEN_SUBSONIC -> openSubsonicName()
        else -> stringResource(source.origin.sourceRes)
    }

    /** Runs [work] to the end even when the sheet is gone, then closes the sheet and tells. */
    fun finish(key: Any, work: suspend () -> Message) {
        if (waiting != null) return
        waiting = key
        val answer = appScope.async { work() }
        scope.launch {
            val message = answer.await()
            waiting = null
            close { appScope.launch { notifier.post(message) } }
        }
    }

    fun addedMessage(playlist: UserPlaylist, added: Int, failed: Boolean) = Message(
        resources.getString(
            when {
                added > 0 -> R.string.snackbar_added_to_playlist
                failed -> R.string.snackbar_couldnt_add_to_playlist
                else -> R.string.snackbar_already_in_playlist
            },
            playlist.name,
        )
    )

    fun couldntGet() = Message(resources.getString(R.string.error_collection_songs, name))

    fun addLocal(playlist: UserPlaylist) = finish(playlist.id) {
        val listed = try {
            listedSongs(source, library, youTube, openSubsonic)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't get the songs of ${source.id}" }
            null
        } ?: return@finish couldntGet()

        var added = 0
        var failed = false
        try {
            // What the list gave is stored, nothing is asked again
            store.storeListed(listed.remote)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.w(e, TAG) { "Couldn't store the songs of ${source.id}" }
            failed = true
        }
        if (!failed) for (id in listed.ids) {
            try {
                if (repository.addSong(playlist.id, id)) added++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't add $id to ${playlist.name}" }
                failed = true
            }
        }
        addedMessage(playlist, added, failed)
    }

    fun addToYouTube(target: UserPlaylist, skipExisting: Boolean) =
        finish(target.remoteId ?: target.name) {
            try {
                val id = checkNotNull(target.remoteId)
                youTube.addPlaylistToPlaylist(id, source.id, skipExisting)
                // YouTube doesn't say how many it left out
                addedMessage(target, 1, failed = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't add ${source.id} to ${target.name}" }
                addedMessage(target, 0, failed = true)
            }
        }

    fun addToServer(target: UserPlaylist, skipExisting: Boolean) =
        finish(target.remoteId ?: target.name) {
            val ids = try {
                listedSongs(source, library, youTube, openSubsonic)?.ids
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't get the songs of ${source.id}" }
                null
            } ?: return@finish couldntGet()

            try {
                val sent = openSubsonic.addSongsToPlaylist(
                    checkNotNull(target.remoteId),
                    ids,
                    skipExisting,
                )
                addedMessage(target, sent ?: 0, failed = sent == null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Logger.w(e, TAG) { "Couldn't add ${source.id} to ${target.name}" }
                addedMessage(target, 0, failed = true)
            }
        }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 4.dp),
    ) {
        BackButton(onBack)
        Text(
            text = stringResource(Res.string.menu_title_add_to_playlist),
            style = MaterialTheme.typography.titleMedium,
        )
    }

    if (hasRemote) PickerHeader(stringResource(Res.string.source_local))
    if (local?.isEmpty() == true)
        PickerStatus(stringResource(Res.string.status_no_playlists_yet))
    local?.forEach { playlist ->
        MenuRow(
            icon = R.drawable.queue_music,
            label = playlist.name,
            loading = waiting == playlist.id,
            enabled = waiting == null,
        ) { addLocal(playlist) }
    }

    when (val loaded = remote) {
        RemotePlaylists.None -> Unit

        else -> {
            PickerHeader(sourceName)
            when (loaded) {
                RemotePlaylists.Loading -> Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                ) { CircularProgressIndicator(Modifier.size(28.dp)) }

                RemotePlaylists.Failed ->
                    PickerStatus(stringResource(Res.string.status_couldnt_load_playlists))

                is RemotePlaylists.Loaded -> {
                    if (loaded.playlists.isEmpty())
                        PickerStatus(stringResource(Res.string.status_no_playlists_to_add_to))
                    loaded.playlists.forEach { playlist ->
                        MenuRow(
                            icon = R.drawable.queue_music,
                            label = playlist.name,
                            loading = waiting == (playlist.remoteId ?: playlist.name),
                            enabled = waiting == null,
                        ) {
                            asking = playlist
                        }
                    }
                }

                RemotePlaylists.None -> Unit
            }
        }
    }

    asking?.let { target ->
        SkipDuplicatesDialog(
            // Only the server's way of skipping costs data
            warnsOfData = source.origin == Origin.OPEN_SUBSONIC,
            onAnswer = { skip ->
                asking = null
                if (source.origin == Origin.YOUTUBE)
                    addToYouTube(target, skip)
                else
                    addToServer(target, skip)
            },
            onDismiss = { asking = null },
        )
    }
}

/**
 * Asks whether the songs a remote playlist has already are left out of an add.
 *
 * @param warnsOfData Yes reads the playlist first, which costs data: a warning shows while the
 * network is metered
 * @param onAnswer `true` to leave them out
 */
@Composable
internal fun SkipDuplicatesDialog(
    warnsOfData: Boolean,
    onAnswer: (skip: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val metered = remember(context) { warnsOfData && context.isMetered() }
    SkipDuplicatesDialogContent(metered, onAnswer, onDismiss)
}

@Composable
private fun SkipDuplicatesDialogContent(
    metered: Boolean,
    onAnswer: (skip: Boolean) -> Unit,
    onDismiss: () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(Res.string.dialog_title_skip_duplicates)) },
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.dialog_body_skip_duplicates))
            if (metered)
                Text(
                    text = stringResource(Res.string.dialog_body_skip_duplicates_1),
                    color = MaterialTheme.colorScheme.error,
                )
        }
    },
    // Three answers, stacked at the right
    confirmButton = {
        Column(horizontalAlignment = Alignment.End) {
            TextButton(onClick = { onAnswer(true) }) { Text(stringResource(Res.string.action_yes)) }
            TextButton(onClick = { onAnswer(false) }) { Text(stringResource(Res.string.action_no)) }
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) }
        }
    },
)

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun SkipDuplicatesDialogPreview() = PreviewTheme {
    SkipDuplicatesDialogContent(metered = false, onAnswer = {}, onDismiss = {})
}

@ComponentPreviews
@Composable
private fun SkipDuplicatesMeteredDialogPreview() = PreviewTheme {
    SkipDuplicatesDialogContent(metered = true, onAnswer = {}, onDismiss = {})
}
//</editor-fold>
