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

package me.knighthat.kreate3.tv.ui.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.tv.ui.component.LibraryRail
import me.knighthat.kreate3.tv.ui.component.LibraryTab

/**
 * The library: its navigation on the start side and, beside it, the page of the selected tab.
 */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableStateOf(LibraryTab.SONGS) }

    Row(modifier.fillMaxSize()) {
        LibraryRail(
            selected = selected,
            onTabClick = { selected = it },
            modifier = Modifier
                .padding(top = 16.dp, end = 16.dp)
                .align(Alignment.CenterVertically)
        )

        // The pages aren't built yet
        Box(Modifier
            .weight(1f)
            .fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(selected.title))
        }
    }
}

@Preview(widthDp = 960, heightDp = 540)
@Composable
private fun HomeScreenPreview() = HomeScreen()
