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

import android.icu.text.NumberFormat
import android.os.Bundle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.eygraber.uri.toKmpUri
import com.materialkolor.hct.Hct
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.playlist.ImportStep
import me.knighthat.kreate3.playlist.SearchCount
import me.knighthat.kreate3.ui.navigation.playlistRoute
import org.jetbrains.compose.resources.stringResource

/** Colorfulness of the background behind a playlist's initial, in HCT chroma. */
private const val INITIAL_CHROMA = 36.0

/**
 * Whether a playlist with no picture and no song covers shows the first letter of its name
 * instead of an icon, see `Preferences.PLAYLIST_INITIAL`. Off unless provided, like in previews.
 */
val LocalPlaylistInitial = compositionLocalOf { false }

/**
 * What Coil loads for each cover of the playlist [this], see [EXTRA_COVERS], most played first.
 */
private val MediaItem.playlistCovers: List<Any>
    get() {
        val extras = mediaMetadata.extras ?: return emptyList()
        val covers = extras.getStringArray(EXTRA_COVERS) ?: return emptyList()
        val localIds = extras.getStringArray(EXTRA_COVER_LOCAL_IDS)
        return covers.mapIndexedNotNull { index, cover ->
            thumbnailModel(cover.toKmpUri(), localIds?.getOrNull(index)?.toLongOrNull())
        }
    }

/**
 * A playlist as a row: cover, name, and where it comes from under it.
 * An icon above the name tells a playlist that lives on this device.
 *
 * Without a picture of its own, the playlist shows the covers of its most played songs: four
 * of them in a 2 × 2 grid, or the most played one alone when there are fewer. With no covers
 * either, it shows a playlist icon, or the first letter of its name ([LocalPlaylistInitial]).
 */
@Composable
fun PlaylistItem(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Moves into the header of the playlist's page as it opens, it doesn't come back from there
    val shape = rememberThumbnailShape(item)
    val picture = rememberSharedPicture(
        remember(item) { playlistPictureKey(playlistRoute(item)) },
        shape,
        onlyAway = true,
        // The row's cover is small, the page's big: they fade into each other as it moves
        crossfade = true,
    )
    val hasCover = remember(item) {
        item.mediaMetadata.artworkUri != null || item.playlistCovers.isNotEmpty()
    }
    val menu = rememberCollectionAnchor(item, CollectionKind.PLAYLIST, slides = false) {
        PlaylistRow(item, onClick = {})
    }

    PlaylistRow(
        item = item,
        onClick = onClick,
        modifier = modifier.then(menu.modifier),
        onLongClick = menu.onLongClick,
        // A playlist without a cover has nothing to move to its page
        thumbnailModifier = if (hasCover) picture.modifier else Modifier,
    )
}

/** What [PlaylistItem] shows, also lifted above its menu. */
@Composable
private fun PlaylistRow(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    thumbnailModifier: Modifier = Modifier,
) {
    val covers = remember(item) { item.playlistCovers }
    val shape = rememberThumbnailShape(item)

    when {
        item.mediaMetadata.artworkUri != null ->
            ItemRow(
                item = item,
                onClick = onClick,
                modifier = modifier,
                onLongClick = onLongClick,
                ripple = false,
                thumbnailModifier = thumbnailModifier,
            )

        covers.size in 1 until GRID_COVERS ->
            ItemRow(
                item = item,
                onClick = onClick,
                modifier = modifier,
                thumbnails = covers.take(1),
                onLongClick = onLongClick,
                ripple = false,
                thumbnailModifier = thumbnailModifier,
            )

        // The grid or the empty cover takes the place of the cover, ItemRow draws the overlay
        // alone in its box
        else -> ItemRow(
            item = item,
            onClick = onClick,
            modifier = modifier,
            showThumbnail = false,
            onLongClick = onLongClick,
            ripple = false,
            thumbnailModifier = thumbnailModifier,
            thumbnailOverlay = {
                if (covers.isEmpty()) {
                    EmptyCover(
                        item.mediaMetadata.title?.toString().orEmpty(),
                        Modifier.matchParentSize(),
                        shape,
                    )
                } else {
                    CoverGrid(covers, Modifier.matchParentSize(), shape)
                }
            },
        )
    }
}

/**
 * A playlist called [name] that a file import hasn't made yet: its name over what the import is
 * doing ([step]), see [PendingPlaylistItem].
 *
 * @param searched while searching, how many songs are done of how many, shown in place of the
 * step's name
 */
@Composable
fun ImportingPlaylistItem(
    name: String,
    step: ImportStep,
    searched: SearchCount? = null,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val status = remember(step, searched, resources) {
        if (step == ImportStep.SEARCHING && searched != null) {
            val numbers = NumberFormat.getIntegerInstance(resources.configuration.locales[0])
            resources.getString(
                R.string.status_import_searched,
                numbers.format(searched.done),
                numbers.format(searched.total),
            )
        } else {
            resources.getString(step.labelRes)
        }
    }
    PendingPlaylistItem(name, status, modifier)
}

/**
 * A playlist called [name] that isn't there yet, being imported or made: its name over [status],
 * with a spinning ring for a cover. Tapping it does nothing.
 */
@Composable
fun PendingPlaylistItem(
    name: String,
    status: String,
    modifier: Modifier = Modifier,
) {
    val item = remember(name, status) {
        MediaItem.Builder()
            .setMediaId(name)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(name)
                    .setSubtitle(status)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                    .build()
            )
            .build()
    }

    val shape = rememberThumbnailShape(item)

    ItemRow(
        item = item,
        onClick = {},
        modifier = modifier,
        showThumbnail = false,
        ripple = false,
        thumbnailOverlay = {
            Thumbnail(
                models = emptyList(),
                shape = shape,
                modifier = Modifier.matchParentSize(),
                placeholder = {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp),
                    )
                },
            )
        },
    )
}

/**
 * The first four of [covers] in two rows of two, each with the fallback of [Thumbnail], clipped
 * to [shape]. Also a playlist page's cover.
 *
 * @param standIns for a cover, a smaller picture of it that a list may have in memory, shown
 * until it loads when it is smaller than [minCachedSize], see [Thumbnail]
 */
@Composable
internal fun CoverGrid(
    covers: List<Any>,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    standIns: Map<Any, Any> = emptyMap(),
    minCachedSize: Dp = 0.dp,
) {
    Column(modifier = modifier.clip(shape)) {
        covers.take(GRID_COVERS).chunked(2).forEach { row ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                row.forEach {
                    Thumbnail(
                        models = listOfNotNull(it, standIns[it]),
                        shape = RectangleShape,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        minCachedSize = minCachedSize,
                    )
                }
            }
        }
    }
}

/**
 * The cover of a playlist called [name] that has nothing to show: the first letter or digit of
 * [name] when [LocalPlaylistInitial] is on and it has one, a playlist icon otherwise.
 */
@Composable
private fun EmptyCover(
    name: String,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
) {
    val initial = name.firstOrNull { it.isLetterOrDigit() }
        ?.takeIf { LocalPlaylistInitial.current }
        ?.uppercase()
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    Thumbnail(
        models = emptyList(),
        shape = shape,
        modifier = modifier,
        placeholder = {
            if (initial == null) {
                Icon(
                    painter = painterResource(R.drawable.queue_music),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                val (background, content) = remember(name, dark) { initialColors(name, dark) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .matchParentSize()
                        .background(background),
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = content
                    )
                }
            }
        },
    )
}

/**
 * Background and text color for the initial of a playlist called [name]: a hue picked from the
 * name, so a playlist keeps its color, at tones that read well on a [dark] or light theme.
 */
private fun initialColors(name: String, dark: Boolean): Pair<Color, Color> {
    val hue = name.hashCode().mod(360).toDouble()
    val background = Hct.from(hue, INITIAL_CHROMA, if (dark) 30.0 else 90.0)
    val content = Hct.from(hue, INITIAL_CHROMA, if (dark) 90.0 else 10.0)
    return Color(background.toInt()) to Color(content.toInt())
}

//<editor-fold defaultstate="collapsed" desc="Previews">
/** [item] with [count] song covers, that don't load in a preview. */
private fun withCovers(item: MediaItem, count: Int): MediaItem = item.buildUpon()
    .setMediaMetadata(
        item.mediaMetadata.buildUpon()
            .setExtras(Bundle(item.mediaMetadata.extras).apply {
                putStringArray(EXTRA_COVERS, Array(count) { "preview://cover/$it" })
            })
            .build()
    )
    .build()

@ComponentPreviews
@Composable
private fun PlaylistItemPreview() = PreviewTheme {
    val (roadTrip, monthly, focus, gym) = previewPlaylists()

    Surface {
        Column(modifier = Modifier.width(360.dp)) {
            PlaylistItem(roadTrip, onClick = {})
            CompositionLocalProvider(LocalPlaylistInitial provides true) {
                PlaylistItem(monthly, onClick = {})
            }
            PlaylistItem(withCovers(focus, 1), onClick = {})
            PlaylistItem(withCovers(gym, GRID_COVERS), onClick = {})
            ImportingPlaylistItem("Road trip", ImportStep.READING)
            ImportingPlaylistItem("Drum & Bass", ImportStep.SEARCHING, SearchCount(120, 1722))
            PendingPlaylistItem(
                "Late night",
                stringResource(
                    R.string.status_waiting_for_source,
                    stringResource(Res.string.source_ytm),
                ),
            )
        }
    }
}
//</editor-fold>
