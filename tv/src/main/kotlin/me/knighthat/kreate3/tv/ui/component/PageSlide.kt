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

package me.knighthat.kreate3.tv.ui.component

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

/** How long switching between the pages of a tab takes. */
private const val PAGE_SLIDE_MILLIS = 500

/** Slow at the start, quick in the middle, slow again near the end. */
private fun slide(): FiniteAnimationSpec<IntOffset> =
    tween(durationMillis = PAGE_SLIDE_MILLIS, easing = EaseInOutCubic)

/**
 * The page of a later tab of a column (like the library's navigation) comes up from the bottom
 * while the shown one leaves at the top, [forward]; an earlier one comes down from the top.
 */
fun verticalPageSlide(forward: Boolean): ContentTransform {
    val sign = if (forward) 1 else -1
    return slideInVertically(slide()) { sign * it } togetherWith
            slideOutVertically(slide()) { -sign * it }
}

/**
 * The page of a later tab of a row (like the top bar's) comes in from the end while the shown one
 * leaves at the start, [forward]; an earlier one comes in from the start.
 */
fun horizontalPageSlide(forward: Boolean): ContentTransform {
    val sign = if (forward) 1 else -1
    return slideInHorizontally(slide()) { sign * it } togetherWith
            slideOutHorizontally(slide()) { -sign * it }
}
