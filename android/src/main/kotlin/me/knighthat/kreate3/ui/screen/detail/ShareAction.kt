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

package me.knighthat.kreate3.ui.screen.detail

import android.content.ClipData
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.provider.MediaStore
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.quoted
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.notification.MessageDuration
import me.knighthat.kreate3.provider.opensubsonic.OpenSubsonicProvider
import me.knighthat.kreate3.provider.opensubsonic.ServerCheck
import me.knighthat.kreate3.provider.opensubsonic.ServerException
import me.knighthat.kreate3.provider.opensubsonic.Shareable
import me.knighthat.kreate3.provider.youtube.YouTubeLinks
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.ShareButton
import me.knighthat.kreate3.ui.component.get
import me.knighthat.kreate3.ui.component.localSongId
import me.knighthat.kreate3.ui.component.origin
import me.knighthat.kreate3.ui.component.sourceName
import org.jetbrains.compose.resources.getString
import org.koin.compose.koinInject

/** Opens the system's share sheet with [link], titled [title]. */
internal fun Context.shareLink(title: String?, link: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, link)
        .apply { title?.let { putExtra(Intent.EXTRA_TITLE, it) } }
    startActivity(Intent.createChooser(send, null))
}

/** What a link shares: the texts for when no link could be made, with and without its title. */
enum class ShareKind(
    @param:StringRes val unsupported: Int,
    @param:StringRes val unsupportedUnnamed: Int,
    @param:StringRes val cantShare: Int,
    @param:StringRes val cantShareUnnamed: Int,
) {
    SONG(
        R.string.error_share_unsupported_song, R.string.error_share_unsupported_song_unnamed,
        R.string.error_cant_share_song, R.string.error_cant_share_song_unnamed
    ),
    ALBUM(
        R.string.error_share_unsupported_album, R.string.error_share_unsupported_album_unnamed,
        R.string.error_cant_share_album, R.string.error_cant_share_album_unnamed
    ),
    ARTIST(
        R.string.error_share_unsupported_artist, R.string.error_share_unsupported_artist_unnamed,
        R.string.error_cant_share_artist, R.string.error_cant_share_artist_unnamed
    ),
    PLAYLIST(
        R.string.error_share_unsupported_playlist,
        R.string.error_share_unsupported_playlist_unnamed,
        R.string.error_cant_share_playlist,
        R.string.error_cant_share_playlist_unnamed
    ),
}

/** [withName] filled with [args] and the quoted [name], [without] when the name isn't known. */
private suspend fun shareText(
    resources: Resources,
    name: String?,
    @StringRes withName: Int,
    @StringRes without: Int,
    vararg args: Any,
): String {
    val known = name?.takeIf { it.isNotBlank() } ?: return resources.getString(without, *args)
    return resources.getString(withName, *args, getString(Res.string.quoted, known))
}

/** What to tell the user when no link could be made for the [kind] item titled [title]. */
internal suspend fun Throwable.shareFailure(
    resources: Resources,
    title: String?,
    kind: ShareKind,
): String {
    val server = sourceName(Origin.OPEN_SUBSONIC).get()
    return when ((this as? ServerException)?.check) {
        // The button only shows to an account that may share, so the server doesn't share this
        is ServerCheck.Rejected ->
            shareText(resources, title, kind.unsupported, kind.unsupportedUnnamed, server)

        is ServerCheck.Unreachable,
        is ServerCheck.UntrustedCertificate,
        is ServerCheck.CertificateChanged -> resources.getString(
            R.string.error_share_unreachable,
            server
        )

        null -> message ?: shareText(resources, title, kind.cantShare, kind.cantShareUnnamed)
        else -> shareText(resources, title, kind.cantShare, kind.cantShareUnnamed)
    }
}

/**
 * The share button of a detail screen's top bar, see [rememberLinkShare].
 *
 * @param kind what is shared, for the failure message
 */
@Composable
fun ShareAction(title: String?, kind: ShareKind, link: suspend () -> Result<String>) {
    val share = rememberLinkShare(title, kind, link)
    ShareButton(enabled = share.enabled, loading = share.sharing, onClick = { share.share() })
}

/** Sharing a link, see [rememberLinkShare]. */
@Stable
class LinkShare(
    /** Off while the link is on its way. */
    val enabled: Boolean,
    /** `true` while the link is on its way, for a spinner in place of the share icon. */
    val sharing: Boolean,
    private val start: (then: () -> Unit) -> Unit,
) {

    /** Gets the link and opens the share sheet, then runs [then], also when it failed. */
    fun share(then: () -> Unit = {}) = start(then)
}

/**
 * Sharing an item by a link: [LinkShare.share] gets the link from [link], which may ask the
 * server, then opens the share sheet titled [title]. A failure is posted to [LocalNotifier].
 *
 * @param kind what is shared, for the failure message
 */
@Composable
fun rememberLinkShare(
    title: String?,
    kind: ShareKind,
    link: suspend () -> Result<String>,
): LinkShare {
    val context = LocalContext.current
    val resources = LocalResources.current
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    val currentLink by rememberUpdatedState(link)
    val currentTitle by rememberUpdatedState(title)
    var sharing by remember { mutableStateOf(false) }

    return LinkShare(enabled = !sharing, sharing = sharing) { then ->
        sharing = true
        scope.launch {
            currentLink()
                .onSuccess { context.shareLink(currentTitle, it) }
                .onFailure {
                    notifier.post(
                        Message(
                            it.shareFailure(resources, currentTitle, kind),
                            MessageDuration.LONG
                        )
                    )
                }
            sharing = false
            then()
        }
    }
}

/** Sharing a song, see [rememberSongShare]. */
@Stable
class SongShare(
    /** `false` for an account of the server that may not share, and while a link is on its way. */
    val enabled: Boolean,
    /** `true` while a link is on its way, for a spinner in place of the share icon. */
    val sharing: Boolean,
    private val start: (then: () -> Unit) -> Unit,
) {

    /** Opens the share sheet, [then] runs once it opened or the link couldn't be made. */
    fun share(then: () -> Unit = {}) = start(then)
}

/**
 * Shares the song [item]: its link on YouTube Music, a share of the server for OpenSubsonic, which
 * may be asked for first, or the file itself for a song of the device. A failure is posted to
 * [LocalNotifier].
 */
@Composable
fun rememberSongShare(
    item: MediaItem,
    openSubsonic: OpenSubsonicProvider = koinInject(),
): SongShare {
    val context = LocalContext.current
    val resources = LocalResources.current
    val notifier = LocalNotifier.current
    val scope = rememberCoroutineScope()
    val origin = item.origin
    val serverShares by remember(openSubsonic) { openSubsonic.canShare(scope) }
        .collectAsStateWithLifecycle()
    var sharing by remember { mutableStateOf(false) }
    val title = item.mediaMetadata.title?.toString()

    val enabled = !sharing && when (origin) {
        Origin.OPEN_SUBSONIC -> serverShares
        Origin.JELLYFIN, null -> false
        else -> true
    }
    return SongShare(enabled, sharing) { then ->
        when (origin) {
            Origin.LOCAL -> {
                item.localSongId?.let { context.shareSongFile(title, it) }
                then()
            }

            Origin.YOUTUBE -> {
                context.shareLink(title, YouTubeLinks.song(item.mediaId))
                then()
            }

            Origin.JELLYFIN -> Unit

            Origin.OPEN_SUBSONIC -> {
                sharing = true
                scope.launch {
                    openSubsonic.shareLinkOf(Shareable.Song(item.mediaId), title)
                        .onSuccess { context.shareLink(title, it) }
                        .onFailure {
                            notifier.post(
                                Message(
                                    it.shareFailure(resources, title, ShareKind.SONG),
                                    MessageDuration.LONG
                                )
                            )
                        }
                    sharing = false
                    then()
                }
            }

            null -> then()
        }
    }
}

/**
 * Opens the system's share sheet with the file of the device's song [songId], titled [title].
 * The app it goes to may read it, only that file.
 */
private fun Context.shareSongFile(title: String?, songId: Long) {
    val file = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, songId)
    val send = Intent(Intent.ACTION_SEND)
        .setType("audio/*")
        .putExtra(Intent.EXTRA_STREAM, file)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .apply {
            // The share sheet passes the permission on with it
            clipData = ClipData.newRawUri(title, file)
            title?.let { putExtra(Intent.EXTRA_TITLE, it) }
        }
    startActivity(Intent.createChooser(send, null))
}
