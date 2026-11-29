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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.database.model.Requirement

/** Filter chips side by side, going on in the next line when they don't fit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterChips(content: @Composable FlowRowScope.() -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.padding(horizontal = 16.dp),
    content = content,
)

/**
 * A filter chip of three states with [label] in its [Tooltip], an icon button while
 * [LocalIconOnly]: unselected while [requirement] is neutral, selected while it must be had,
 * selected in red (the error color) while it must not (a chip's icon an X). Unless [enabled], it
 * is grayed out and can't be tapped.
 *
 * @param onClick asked to move on to [Requirement.next]
 */
@Composable
internal fun RequirementChip(
    @DrawableRes icon: Int,
    label: String,
    requirement: Requirement,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val left = requirement == Requirement.MUST_NOT_HAVE
    if (LocalIconOnly.current) {
        FilterIconButton(
            icon,
            label,
            selected = requirement == Requirement.MUST_HAVE,
            onToggle = onClick,
            excluded = left,
            enabled = enabled,
        )
        return
    }

    val excludedState = stringResource(R.string.semantic_excluded)
    Tooltip(label) {
        FilterChip(
            selected = requirement != Requirement.NEUTRAL,
            onClick = onClick,
            enabled = enabled,
            label = { Text(label) },
            leadingIcon = {
                // The label and the state say the same, nothing more for screen readers
                Icon(
                    painter = painterResource(if (left) R.drawable.close else icon),
                    contentDescription = null,
                    modifier = Modifier.size(FilterChipDefaults.IconSize),
                )
            },
            colors = if (left)
                FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.error,
                    selectedLabelColor = MaterialTheme.colorScheme.onError,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onError,
                )
            else
                FilterChipDefaults.filterChipColors(),
            modifier = if (left)
                Modifier.semantics { stateDescription = excludedState }
            else
                Modifier,
        )
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
/** Every state, then one that can't be tapped. */
@ComponentPreviews
@Composable
private fun RequirementChipPreview() = PreviewTheme {
    Surface {
        FilterChips {
            Requirement.entries.forEach {
                RequirementChip(R.drawable.bookmark_filled, "Bookmarked", it, {})
            }
            RequirementChip(
                R.drawable.date_range,
                "Monthly",
                Requirement.NEUTRAL,
                {},
                enabled = false,
            )
        }
    }
}

@ComponentPreviews
@Composable
private fun RequirementChipIconOnlyPreview() = PreviewTheme {
    CompositionLocalProvider(LocalIconOnly provides true) {
        Surface(modifier = Modifier.width(240.dp)) {
            FilterChips {
                Requirement.entries.forEach {
                    RequirementChip(R.drawable.bookmark_filled, "Bookmarked", it, {})
                }
            }
        }
    }
}
//</editor-fold>
