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

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import me.knighthat.kreate3.R
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.ui.screen.SongFilters
import me.knighthat.kreate3.ui.screen.SongTrait

/**
 * The chips of what a list of songs is filtered by besides its sources, one per [SongTrait], for
 * a row of [FilterChips].
 *
 * @param onPick the chip of a trait was tapped, see [SongFilters.next]
 * @param enabled whether the chips can be tapped
 * @param dislikedEnabled whether the Disliked chip can be tapped too
 * @param locked draws the chips as off though they take taps, see [RequirementChip]
 * @param loading the chip that shows a spinner, `null` for none
 */
@Composable
internal fun SongFilterChips(
    filters: SongFilters,
    onPick: (SongTrait) -> Unit,
    enabled: Boolean = true,
    dislikedEnabled: Boolean = true,
    locked: Boolean = false,
    loading: SongTrait? = null,
) = SongTrait.entries.forEach {
    RequirementChip(
        icon = when (it) {
            SongTrait.DISLIKED -> R.drawable.thumb_down
            SongTrait.CACHED -> R.drawable.cloud_done
            SongTrait.DOWNLOADED -> R.drawable.downloaded
        },
        label = stringResource(
            when (it) {
                SongTrait.DISLIKED -> R.string.menu_disliked
                SongTrait.CACHED -> R.string.menu_cached
                SongTrait.DOWNLOADED -> R.string.menu_downloaded
            }
        ),
        requirement = when (it) {
            SongTrait.DISLIKED -> filters.disliked
            SongTrait.CACHED -> filters.cached
            SongTrait.DOWNLOADED -> filters.downloaded
        },
        enabled = enabled && (dislikedEnabled || it != SongTrait.DISLIKED),
        locked = locked,
        loading = loading == it,
        onClick = { onPick(it) },
    )
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun SongFilterChipsPreview() = PreviewTheme {
    Surface {
        FilterChips {
            SongFilterChips(SongFilters(cached = Requirement.MUST_HAVE), {})
        }
    }
}

/** On a playlist not loaded whole, then while it loads for the Cached chip. */
@ComponentPreviews
@Composable
private fun SongFilterChipsLockedPreview() = PreviewTheme {
    Surface {
        FilterChips {
            SongFilterChips(SongFilters(), {}, locked = true)
            SongFilterChips(SongFilters(), {}, enabled = false, loading = SongTrait.CACHED)
        }
    }
}
//</editor-fold>
