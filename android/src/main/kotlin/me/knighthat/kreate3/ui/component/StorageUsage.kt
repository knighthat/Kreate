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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.statistics_storage_all_users
import me.knighthat.kreate3.composeapp.resources.statistics_storage_this_user
import org.jetbrains.compose.resources.stringResource

/**
 * How much of its limit [storage] takes: this user's and every user's when other users take more,
 * this user's alone otherwise, over a bar of the two.
 */
@Composable
fun StorageUsage(storage: StorageUse, modifier: Modifier = Modifier) = Column(modifier) {
    val resources = LocalResources.current
    val ofLimit = { used: String ->
        if (storage.limited)
            resources.getString(R.string.statistics_storage_of_limit, used, storage.limit)
        else
            "$used · ${storage.limit}"
    }
    // One thing out of a limit: other users' part is a fainter step of this user's color
    val userColor = MaterialTheme.colorScheme.primary
    val othersColor = userColor.copy(alpha = .4f)

    if (storage.shared) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${stringResource(Res.string.statistics_storage_this_user)} ${storage.user}",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${stringResource(Res.string.statistics_storage_all_users)} ${ofLimit(storage.all)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else {
        Text(ofLimit(storage.user), style = MaterialTheme.typography.labelLarge)
    }

    Spacer(Modifier.height(8.dp))

    // This user's part over every user's, both out of the scale
    val scale = storage.scaleBytes.coerceAtLeast(1).toFloat()
    val all = (storage.allBytes / scale).coerceIn(0f, 1f)
    val user = (storage.userBytes / scale).coerceIn(0f, all)
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        Box(
            Modifier
                .fillMaxWidth(all)
                .fillMaxHeight()
                .background(othersColor)
        )
        Box(
            Modifier
                .fillMaxWidth(user)
                .fillMaxHeight()
                .background(userColor)
        )
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun StorageUsageShared() = PreviewTheme {
    Surface {
        StorageUsage(
            StorageUse(
                1_400_000_000, 2_900_000_000, 4_000_000_000, 4_000_000_000,
                "1.4 GB", "2.9 GB", "4.0 GB",
            ),
            Modifier.padding(16.dp),
        )
    }
}

@ComponentPreviews
@Composable
private fun StorageUsageAlone() = PreviewTheme {
    Surface {
        StorageUsage(
            StorageUse(
                90_000_000, 90_000_000, 134_000_000, 134_000_000, "90 MB", "90 MB", "134 MB",
            ),
            Modifier.padding(16.dp),
        )
    }
}

@ComponentPreviews
@Composable
private fun StorageUsageUnlimited() = PreviewTheme {
    Surface {
        StorageUsage(
            StorageUse(
                6_200_000_000, 6_200_000_000, Long.MAX_VALUE, 40_000_000_000,
                "6.2 GB", "6.2 GB", "Unlimited",
            ),
            Modifier.padding(16.dp),
        )
    }
}
//</editor-fold>
