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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KeepAtTopOnInsertTest {

    @get:Rule
    val rule = createComposeRule()

    private var items by mutableStateOf(listOf("d", "e", "f", "g", "h", "i", "j"))
    private lateinit var state: LazyGridState

    private fun show() = rule.setContent {
        state = rememberLazyGridState()
        // Read here, as a screen does: the grid's content only changes with the composition
        val shown = items
        KeepAtTopOnInsert(state, shown)
        // Three rows of 100 dp fit
        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            state = state,
            modifier = Modifier.height(300.dp),
        ) {
            items(shown, key = { it }) {
                Box(Modifier
                    .fillMaxWidth()
                    .height(100.dp)) { Text(it) }
            }
        }
    }

    @Test
    fun aGridAtTheTopStaysThereWhenItemsComeInAboveTheFirst() {
        show()
        rule.runOnIdle { assertEquals(0, state.firstVisibleItemIndex) }

        items = listOf("a", "b", "c") + items
        rule.waitForIdle()

        rule.runOnIdle {
            assertEquals(0, state.firstVisibleItemIndex)
            assertEquals(0, state.firstVisibleItemScrollOffset)
        }
    }

    @Test
    fun aGridScrolledDownKeepsShowingItsItemWhenItemsComeInAbove() {
        show()
        rule.runOnIdle { runBlockingScroll(2) }

        items = listOf("a", "b", "c") + items
        rule.waitForIdle()

        // "f" was the first shown, it is the sixth now
        rule.runOnIdle { assertEquals(5, state.firstVisibleItemIndex) }
    }

    private fun runBlockingScroll(index: Int) = kotlinx.coroutines.runBlocking {
        state.scrollToItem(index)
    }
}
