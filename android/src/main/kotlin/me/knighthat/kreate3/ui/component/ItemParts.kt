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

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.eygraber.uri.Uri
import com.eygraber.uri.toKmpUri
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.semantic_disliked
import me.knighthat.kreate3.composeapp.resources.semantic_explicit
import me.knighthat.kreate3.composeapp.resources.semantic_from_youtube
import me.knighthat.kreate3.composeapp.resources.semantic_on_this_device
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.composeapp.resources.source_opensubsonic
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.Providers
import me.knighthat.kreate3.source.youtube.SONG_ARTWORK
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.math.max

internal val BADGE_SIZE = 12.dp
internal val ROW_THUMBNAIL_SIZE = 48.dp

/**
 * The corners of a thumbnail that is [roundness] percent round, from a square (`0`) to a circle
 * (`100`).
 */
internal fun thumbnailShape(roundness: Int): RoundedCornerShape =
    RoundedCornerShape(percent = roundness.coerceIn(0, 100) / 2)

/** The corners of a thumbnail in percents of its shorter side, for [rememberSharedPicture]. */
internal fun thumbnailCorners(roundness: Int): Int = roundness.coerceIn(0, 100) / 2

/** The roundness the user picked for the thumbnails of [mediaType]'s items, songs for any other. */
@Composable
internal fun rememberThumbnailRoundness(mediaType: Int?): Int {
    val preference = when (mediaType) {
        MediaMetadata.MEDIA_TYPE_ALBUM -> Preferences.ALBUM_THUMBNAIL_ROUNDNESS
        MediaMetadata.MEDIA_TYPE_ARTIST -> Preferences.ARTIST_THUMBNAIL_ROUNDNESS
        MediaMetadata.MEDIA_TYPE_PLAYLIST -> Preferences.PLAYLIST_THUMBNAIL_ROUNDNESS
        else -> Preferences.SONG_THUMBNAIL_ROUNDNESS
    }
    val roundness by preference.collectAsStateWithLifecycle()
    return roundness
}

/**
 * The shape of the cover on the details page of an album or a playlist, by [mediaType]: the one
 * of their thumbnails unless the user picked another for the page.
 */
@Composable
internal fun rememberDetailsShape(mediaType: Int): Shape {
    val album = mediaType == MediaMetadata.MEDIA_TYPE_ALBUM
    val apply by (if (album)
        Preferences.ALBUM_DETAILS_APPLY_ROUNDNESS
    else
        Preferences.PLAYLIST_DETAILS_APPLY_ROUNDNESS).collectAsStateWithLifecycle()
    val own by (if (album)
        Preferences.ALBUM_DETAILS_ROUNDNESS
    else
        Preferences.PLAYLIST_DETAILS_ROUNDNESS).collectAsStateWithLifecycle()
    val thumbnails = rememberThumbnailRoundness(mediaType)
    val roundness = if (apply) thumbnails else own
    return remember(roundness) { thumbnailShape(roundness) }
}

/** The shape the user picked for the thumbnail of [item], by its kind. */
@Composable
internal fun rememberThumbnailShape(item: MediaItem): Shape {
    val roundness = rememberThumbnailRoundness(item.mediaMetadata.mediaType)
    return remember(roundness) { thumbnailShape(roundness) }
}

/**
 * The origins of the playlists a song from this origin can go in: the app's own, and its source's.
 * A source can't hold a song of another one, and a song of the device is only in the app's.
 */
internal val Origin.playlistOrigins: Set<Origin>
    get() = setOf(Origin.LOCAL, this)

/** The icon of the origin, on item badges and origin chips. */
@get:DrawableRes
internal val Origin.icon: Int
    get() = when (this) {
        Origin.LOCAL -> R.drawable.mobile
        Origin.YOUTUBE -> R.drawable.youtube_music
        Origin.OPEN_SUBSONIC -> R.drawable.open_subsonic
        Origin.JELLYFIN -> R.drawable.jellyfin
    }

/**
 * [songThumbnailModels] of [item], none for no item.
 *
 * @param size edge in pixels the picture shows at, for sources that have several sizes
 */
@Composable
fun rememberSongThumbnails(item: MediaItem?, size: Int = SONG_ARTWORK): List<Any> {
    val providers = koinInject<Providers>()
    return remember(item, providers, size) {
        item?.let { songThumbnailModels(it, providers, size) }.orEmpty()
    }
}

/**
 * Cover or picture of an item. The size comes from [modifier]. While it loads, a light band sweeps
 * across a plain background; when there is no picture or it can't be loaded, a picture of a broken frame shows.
 *
 * @param localSongId id in the media index when this is the cover of a song on this device. The
 * picture inside the song's file is shown unless [uri] is something other than an album cover,
 * like a picture the user picked, which always wins.
 */
@Composable
fun Thumbnail(
    uri: Uri?,
    shape: Shape,
    modifier: Modifier = Modifier,
    localSongId: Long? = null,
) = Thumbnail(listOfNotNull(thumbnailModel(uri, localSongId)), shape, modifier)

/** The order [Thumbnail] tries its pictures in, and one in memory to show while they load. */
private class ThumbnailOrder(val models: List<Any>, val standIn: MemoryCache.Key?)

/**
 * Like the other [Thumbnail], with several pictures to try. One that Coil has in memory shows
 * first, wherever it is in [models], so nothing is loaded for it. The others are loaded in the
 * order of [models], the next one when one fails.
 *
 * @param placeholder drawn instead of the broken frame when [models] is empty; a picture that
 * can't be loaded still shows the broken frame
 * @param minCachedSize longer side a picture in memory needs to show first. A smaller one, like
 * a list's cover in the player, only stands in while the pictures load in order, without the
 * sweeping band, and the one that loads fades in over it
 */
@Composable
fun Thumbnail(
    models: List<Any>,
    shape: Shape,
    modifier: Modifier = Modifier,
    placeholder: (@Composable BoxScope.() -> Unit)? = null,
    minCachedSize: Dp = 0.dp,
) {
    val context = LocalContext.current
    val minCachedPx = with(LocalDensity.current) { minCachedSize.roundToPx() }
    val order = remember(models, minCachedPx) {
        val memory = SingletonImageLoader.get(context).memoryCache
        var standIn: MemoryCache.Key? = null
        val cached = models.firstOrNull { model ->
            val key = memoryCacheKey(model)?.let(MemoryCache::Key) ?: return@firstOrNull false
            val image = memory?.get(key)?.image ?: return@firstOrNull false
            val sharp = max(image.width, image.height) >= minCachedPx
            if (!sharp && standIn == null) standIn = key
            sharp
        }
        if (cached == null)
            ThumbnailOrder(models, standIn)
        else
            ThumbnailOrder(listOf(cached) + (models - cached), null)
    }
    var failed by remember(order) { mutableIntStateOf(0) }
    val model = order.models.getOrNull(failed)
    val request = remember(model, order.standIn) {
        if (model == null || order.standIn == null) {
            model
        } else {
            ImageRequest.Builder(context)
                .data(model)
                .placeholderMemoryCacheKey(order.standIn)
                // The sharper picture fades in over the one standing in
                .crossfade(true)
                .build()
        }
    }
    var loaded by remember(model) { mutableStateOf(false) }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (model == null && placeholder != null && order.models.isEmpty()) {
            placeholder()
        } else if (model == null) {
            Image(
                painter = painterResource(R.drawable.image_not_available),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.matchParentSize(),
            )
        } else {
            // A picture standing in shows that it loads already
            if (!loaded && order.standIn == null) LoadingShimmer(Modifier.matchParentSize())
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                onError = { failed++ },
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/**
 * Light band that sweeps diagonally across a [Thumbnail] while its picture loads.
 */
@Composable
internal fun LoadingShimmer(modifier: Modifier = Modifier) {
    val highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val progress by rememberInfiniteTransition(label = "thumbnail loading").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing)),
        label = "thumbnail shimmer progress",
    )
    Box(
        modifier.drawBehind {
            // How far the band moves sideways to go from fully before the box to fully past it
            val travel = (size.width * size.width + size.height * size.height) / size.width
            val x = -travel + progress * 2 * travel
            drawRect(
                Brush.linearGradient(
                    colors = listOf(Color.Transparent, highlight, Color.Transparent),
                    start = Offset(x, 0f),
                    end = Offset(x + size.width, size.height),
                ),
            )
        },
    )
}

/**
 * Small icon that tells something about an item, shown above its title.
 */
@Composable
fun ItemBadge(
    @DrawableRes icon: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: Dp = BADGE_SIZE,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}

/**
 * The badges that apply to [item]: where it comes from, explicit content, a downloaded or cached
 * song, a liked or disliked song, a bookmarked album, a followed artist.
 *
 * @param reserveHeight keep the height of the badges when there are none, so items next to each
 * other in a grid keep their titles on the same line
 * @param horizontalArrangement where the badges sit in the width they are given
 * @param showReactions whether the user's like, bookmark or follow shows, `false` where buttons
 * show it already
 * @param showDisliked whether a disliked song is marked, `false` where every song is
 * @param size the edge of each badge, larger where the item is shown large like in the player
 */
@Composable
fun ItemBadges(
    item: MediaItem,
    modifier: Modifier = Modifier,
    reserveHeight: Boolean = false,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(4.dp),
    showReactions: Boolean = true,
    showDisliked: Boolean = true,
    size: Dp = BADGE_SIZE,
) {
    val hasBadges = if (showReactions) item.hasBadges else item.origin != null || item.isExplicit
    if (!hasBadges && !reserveHeight) return

    Row(
        horizontalArrangement = horizontalArrangement,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.heightIn(min = size),
    ) {
        item.origin?.let { OriginBadge(it, size) }
        if (item.isExplicit) ExplicitBadge(size)
        StorageBadge(item.storage, size)
        if (!showReactions) return@Row
        if (item.isLiked) ItemBadge(R.drawable.favorite, "Favorite", size = size)
        if (showDisliked && item.isDisliked)
            ItemBadge(
                R.drawable.thumb_down,
                stringResource(Res.string.semantic_disliked),
                size = size
            )
        if (item.isBookmarked) ItemBadge(R.drawable.bookmark, "Bookmarked", size = size)
        if (item.isFollowed) ItemBadge(R.drawable.notifications, "Following", size = size)
    }
}

/**
 * The [ItemBadge] of where an item comes from, [tint] like other badges unless it sits on a
 * picture.
 */
@Composable
fun OriginBadge(
    origin: Origin,
    size: Dp = BADGE_SIZE,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) = ItemBadge(
    icon = origin.icon,
    contentDescription = when (origin) {
        Origin.LOCAL -> stringResource(Res.string.semantic_on_this_device)
        Origin.YOUTUBE ->
            stringResource(Res.string.semantic_from_youtube, stringResource(Res.string.source_ytm))

        Origin.JELLYFIN ->
            stringResource(
                R.string.semantic_from_opensubsonic,
                stringResource(Res.string.source_jellyfin),
            )

        Origin.OPEN_SUBSONIC ->
            stringResource(
                R.string.semantic_from_opensubsonic,
                stringResource(Res.string.source_opensubsonic),
            )
    },
    tint = tint,
    size = size,
)

/**
 * The [ItemBadge] of explicit content.
 */
@Composable
fun ExplicitBadge(size: Dp = BADGE_SIZE) = ItemBadge(
    icon = R.drawable.explicit,
    contentDescription = stringResource(Res.string.semantic_explicit),
    tint = MaterialTheme.colorScheme.error,
    size = size,
)

/**
 * An item as a row: cover, then the title with its badges above and the subtitle below.
 * [overlineEnd] sits on the line of the badges, at its end. [trailing] sits at the end, level
 * with the bottom of the text. The cover is left out when [showThumbnail] is `false`, the text
 * then starts at the edge.
 *
 * @param thumbnails pictures to try for the cover, see [Thumbnail], the item's own by default
 * @param thumbnailOverlay drawn over the cover, in a box of its size; alone in that box when the
 * cover is left out
 * @param onLongClick what a long press does, nothing when `null`
 * @param showBadges whether the line above the title shows the item's badges
 * @param overlineColor the color of [overlineEnd], the muted one by default
 * @param showDisliked whether a disliked song's badge shows, see [ItemBadges]
 * @param ripple whether a tap ripples; off for albums, artists and playlists
 * @param thumbnailModifier for the box of the cover and [thumbnailOverlay], like a shared picture
 * @param outlineWidth the width in dp of the outline around the texts, none at `0`
 */
@Composable
fun ItemRow(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showThumbnail: Boolean = true,
    thumbnails: List<Any>? = null,
    overlineEnd: String? = null,
    thumbnailOverlay: (@Composable BoxScope.() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    showBadges: Boolean = true,
    overlineColor: Color = Color.Unspecified,
    showDisliked: Boolean = true,
    ripple: Boolean = true,
    thumbnailModifier: Modifier = Modifier,
    outlineWidth: Int = 0,
) {
    val metadata = item.mediaMetadata
    val subtitle = metadata.subtitle ?: metadata.artist
    val thumbnailShape = rememberThumbnailShape(item)

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .combinedClickable(
                interactionSource = null,
                indication = if (ripple) LocalIndication.current else null,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        if (showThumbnail) {
            Box(modifier = Modifier
                .size(ROW_THUMBNAIL_SIZE)
                .then(thumbnailModifier)) {
                Thumbnail(
                    models = thumbnails
                        ?: listOfNotNull(
                            thumbnailModel(
                                metadata.artworkUri?.toKmpUri(),
                                item.localSongId
                            )
                        ),
                    shape = thumbnailShape,
                    modifier = Modifier.matchParentSize(),
                )
                thumbnailOverlay?.invoke(this)
            }
        } else if (thumbnailOverlay != null) {
            Box(
                modifier = Modifier
                    .size(ROW_THUMBNAIL_SIZE)
                    .then(thumbnailModifier),
                content = thumbnailOverlay,
            )
        }
        // The line above the title spans the width of the trailing content too, so what sits
        // at its end lines up with it
        Column(modifier = Modifier.weight(1f)) {
            if ((showBadges && item.hasBadges) || overlineEnd != null)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Keeps the line as tall as with badges when there is only the text
                    if (showBadges)
                        ItemBadges(item, reserveHeight = true, showDisliked = showDisliked)
                    if (overlineEnd != null)
                        PlayerText(
                            text = overlineEnd,
                            outlineWidth = outlineWidth,
                            style = MaterialTheme.typography.labelSmall,
                            color = overlineColor.takeOrElse {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            // Without badges it starts the line
                            textAlign = if (showBadges) TextAlign.End else TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                            textModifier = Modifier.fillMaxWidth(),
                        )
                }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    PlayerText(
                        text = metadata.title?.toString().orEmpty(),
                        outlineWidth = outlineWidth,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null)
                        PlayerText(
                            text = subtitle.toString(),
                            outlineWidth = outlineWidth,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                }
                trailing?.invoke()
            }
        }
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun ThumbnailPreview() = PreviewTheme {
    val shape = MaterialTheme.shapes.small

    Surface {
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            // No picture
            Thumbnail(uri = null, shape = shape, modifier = Modifier.size(64.dp))
            Thumbnail(
                models = emptyList(),
                shape = shape,
                modifier = Modifier.size(64.dp),
                placeholder = {
                    Icon(painterResource(R.drawable.queue_music), contentDescription = null)
                },
            )
            // While it loads
            Box(
                Modifier
                    .size(64.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                LoadingShimmer(Modifier.matchParentSize())
            }
        }
    }
}

@ComponentPreviews
@Composable
private fun ItemBadgesPreview() = PreviewTheme {
    val items = Origin.entries.map { previewItem(it.name, "", origin = it) } + listOf(
        previewItem("Explicit", "", explicit = true),
        previewItem("Liked", "", mediaType = MediaMetadata.MEDIA_TYPE_MUSIC, rated = true),
        previewItem("Disliked", "", mediaType = MediaMetadata.MEDIA_TYPE_MUSIC, disliked = true),
        previewItem("Bookmarked", "", mediaType = MediaMetadata.MEDIA_TYPE_ALBUM, rated = true),
        previewItem("Followed", "", mediaType = MediaMetadata.MEDIA_TYPE_ARTIST, rated = true),
        previewItem(
            "Everything",
            "",
            origin = Origin.YOUTUBE,
            explicit = true,
            mediaType = MediaMetadata.MEDIA_TYPE_MUSIC,
            rated = true,
        ),
    )

    Surface {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            items.forEach { ItemBadges(it) }
            // As large as in the player
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Origin.entries.forEach { OriginBadge(it, size = 24.dp) }
                ExplicitBadge(size = 24.dp)
            }
        }
    }
}

@ComponentPreviews
@Composable
private fun ItemRowPreview() = PreviewTheme {
    val item = previewItem("Title", "Subtitle")

    Surface {
        Column(modifier = Modifier.width(360.dp)) {
            ItemRow(item, onClick = {})
            ItemRow(
                item,
                onClick = {},
                overlineEnd = "At the end of the badges' line",
                trailing = { Text("Trailing", style = MaterialTheme.typography.labelSmall) },
            )
            ItemRow(item, onClick = {}, showThumbnail = false)
        }
    }
}
//</editor-fold>
