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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.lufs_symbol
import me.knighthat.kreate3.composeapp.resources.percent_sign
import me.knighthat.kreate3.composeapp.resources.pixel_symbol
import me.knighthat.kreate3.composeapp.resources.unit_minute
import me.knighthat.kreate3.composeapp.resources.unit_second
import me.knighthat.kreate3.composeapp.resources.unit_time
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** How faint a slider is while it's off. */
private const val DISABLED_ALPHA = 0.38f

/** Loudness [LufsSlider] goes between, in LUFS, quietest first, and the one in the middle. */
private const val LUFS_MIN = -18f
private const val LUFS_MAX = -10f
private const val LUFS_MIDDLE = -14f

/** What [LufsSlider] stops at, in LUFS. */
private const val LUFS_STEP = 0.5f

/** The thin track of the sliders here. */
private val THIN_TRACK_HEIGHT = 4.dp

/** The ball with the number in it, larger while held; a pill when the number is wider. */
private val BALL_SIZE = 26.dp
private val HELD_BALL_SIZE = 34.dp

/** Room the ball's number keeps from its round ends. */
private val BALL_PADDING = 6.dp

/** [LufsSlider]'s ball at rest, as wide whatever the number, so it doesn't change as it moves. */
private val LUFS_BALL_WIDTH = 44.dp

/**
 * Room the thumb takes, the widest ball at rest ([LufsSlider]'s); a ball grown while held spills
 * out of it. The slider keeps half of it from each end of the track, the same for every slider
 * here so their tracks line up.
 */
private val THUMB_WIDTH = LUFS_BALL_WIDTH

/** Space between the track and the icons at its ends. */
private val ICON_GAP = 4.dp

/** A small sign over the corner of an icon, like the "+" of [SecondSlider]'s hourglasses. */
private val ICON_BADGE_SIZE = 12.dp

/** [PinheadThumb] from side to side. */
private val PINHEAD_SIZE = 16.dp

/** The mark of [LufsSlider]'s middle, across the track. */
private val MIDDLE_MARK_WIDTH = 2.dp
private val MIDDLE_MARK_HEIGHT = 12.dp

/**
 * A slider for the loudness songs are evened out to, from [LUFS_MIN] (quieter) at the start to
 * [LUFS_MAX] (louder) at the end, stopping every [LUFS_STEP]. A thin track fills from the middle
 * ([LUFS_MIDDLE], marked) to a pill of one width with the value in it, which grows while held;
 * "LUFS" sits under the middle of the track. [leadingIcon] and
 * [trailingIcon] stand at the ends, a quieter and a louder speaker by default.
 */
@Composable
fun LufsSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = { SliderIcon(R.drawable.volume_down) },
    trailingIcon: (@Composable () -> Unit)? = { SliderIcon(R.drawable.volume_up) },
) = LufsSlider(
    value, onValueChange, null, modifier, enabled, onValueChangeFinished, leadingIcon, trailingIcon,
)

/** The [LufsSlider] held or not as [held] says, or as the finger does while it's `null`. */
@Composable
private fun LufsSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    held: Boolean?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = { SliderIcon(R.drawable.volume_down) },
    trailingIcon: (@Composable () -> Unit)? = { SliderIcon(R.drawable.volume_up) },
) = BallSlider(
    value = value,
    // On a stop exactly, the slider's own snapping leaves float error
    onValueChange = { onValueChange((it / LUFS_STEP).roundToInt() * LUFS_STEP) },
    valueRange = LUFS_MIN..LUFS_MAX,
    // The stops between the two ends
    steps = ((LUFS_MAX - LUFS_MIN) / LUFS_STEP).roundToInt() - 1,
    number = ::lufsNumber,
    unit = { stringResource(Res.string.lufs_symbol) },
    fillFrom = LUFS_MIDDLE,
    held = held,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
    ballWidth = LUFS_BALL_WIDTH,
)

/** [lufs] as a number, like "-14" or "-13.5", one decimal at most. */
private fun lufsNumber(lufs: Float): String {
    val tenths = (lufs * 10).roundToInt()
    return if (tenths % 10 == 0) (tenths / 10).toString() else "%.1f".format(tenths / 10f)
}

/**
 * A slider for a length in pixels from the start of [range] to its end, stopping every [step]
 * from the start: a thin track filled from [fillFrom] (marked) to a ball with the length in it,
 * which grows while held; "px" sits under the middle of the track.
 */
@Composable
fun PixelSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int,
    fillFrom: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) = BallSlider(
    value = value.toFloat(),
    // On a stop exactly, the slider's own snapping leaves float error
    onValueChange = { onValueChange(range.first + ((it - range.first) / step).roundToInt() * step) },
    valueRange = range.first.toFloat()..range.last.toFloat(),
    // The stops between the two ends
    steps = (range.last - range.first) / step - 1,
    number = { it.roundToInt().toString() },
    unit = { stringResource(Res.string.pixel_symbol) },
    fillFrom = fillFrom.toFloat(),
    held = null,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    leadingIcon = null,
    trailingIcon = null,
)

/**
 * A slider for a number of seconds from the start of [range] to its end, stopping every [step]
 * seconds from the start (every second by default): a thin track filled from the start to a ball with [number] of the seconds in it (the
 * seconds themselves by default), which grows while held; "seconds" sits under the middle of the
 * track. [leadingIcon] and [trailingIcon] stand at the ends, an hourglass with "-" and one with
 * "+" by default.
 */
@Composable
fun SecondSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    number: (Int) -> String = Int::toString,
    leadingIcon: (@Composable () -> Unit)? = {
        SliderIcon(R.drawable.hourglass_empty, R.drawable.remove)
    },
    trailingIcon: (@Composable () -> Unit)? = {
        SliderIcon(R.drawable.hourglass_empty, R.drawable.add)
    },
    step: Int = 1,
) = SecondSlider(
    value, onValueChange, range, null, modifier, enabled, onValueChangeFinished, number,
    leadingIcon, trailingIcon, step,
)

/** The [SecondSlider] held or not as [held] says, or as the finger does while it's `null`. */
@Composable
private fun SecondSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    held: Boolean?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    number: (Int) -> String = Int::toString,
    leadingIcon: (@Composable () -> Unit)? = {
        SliderIcon(R.drawable.hourglass_empty, R.drawable.remove)
    },
    trailingIcon: (@Composable () -> Unit)? = {
        SliderIcon(R.drawable.hourglass_empty, R.drawable.add)
    },
    step: Int = 1,
) = WholeSlider(
    // The slider counts the stops, the seconds are the stop times the step
    value = (value - range.first) / step,
    onValueChange = { onValueChange(range.first + it * step) },
    range = 0..(range.last - range.first) / step,
    number = { number(range.first + it * step) },
    unit = { pluralStringResource(Res.plurals.unit_second, range.first + it * step) },
    held = held,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
)

/**
 * A slider for minutes from the start of [range] to its end, stopping at every [step] minutes
 * from the start, laid out like [SecondSlider]: the minutes in the ball, "minutes" under the middle
 * of the track, an hourglass with "-" and one with "+" at the ends by default.
 */
@Composable
fun MinuteSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    step: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = {
        SliderIcon(R.drawable.hourglass_empty, R.drawable.remove)
    },
    trailingIcon: (@Composable () -> Unit)? = {
        SliderIcon(R.drawable.hourglass_empty, R.drawable.add)
    },
) = WholeSlider(
    // The slider counts the stops, the minutes are the stop times the step
    value = (value - range.first) / step,
    onValueChange = { onValueChange(range.first + it * step) },
    range = 0..(range.last - range.first) / step,
    number = { (range.first + it * step).toString() },
    unit = { pluralStringResource(Res.plurals.unit_minute, range.first + it * step) },
    held = null,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
)

/**
 * A slider for a percentage from the start of [range] to its end, stopping at every whole
 * percent, laid out like [SecondSlider]: the percentage in the ball, "%" under the middle of the
 * track, [leadingIcon] and [trailingIcon] at the ends (none by default).
 */
@Composable
fun PercentSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) = PercentSlider(
    value, onValueChange, range, null, modifier, enabled, onValueChangeFinished, leadingIcon,
    trailingIcon,
)

/** The [PercentSlider] held or not as [held] says, or as the finger does while it's `null`. */
@Composable
private fun PercentSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    held: Boolean?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) = WholeSlider(
    value = value,
    onValueChange = onValueChange,
    range = range,
    number = Int::toString,
    unit = { stringResource(Res.string.percent_sign) },
    held = held,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
)

/**
 * A slider for a count from the start of [range] to its end, stopping at every whole number, laid
 * out like [SecondSlider]: the count in the ball, [unit] of it under the middle of the track,
 * [leadingIcon] and [trailingIcon] at the ends (none by default).
 */
@Composable
fun CountSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    unit: @Composable (Int) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) = CountSlider(
    value, onValueChange, range, unit, null, modifier, enabled, onValueChangeFinished, leadingIcon,
    trailingIcon,
)

/** The [CountSlider] held or not as [held] says, or as the finger does while it's `null`. */
@Composable
private fun CountSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    unit: @Composable (Int) -> String,
    held: Boolean?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) = WholeSlider(
    value = value,
    onValueChange = onValueChange,
    range = range,
    number = Int::toString,
    unit = unit,
    held = held,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
)

/**
 * A slider through [stops] stops in order, [value] being the one it's on (from `0`), laid out like
 * [SecondSlider] with an empty ball and nothing under the track: for values that have no number,
 * like a quality. [leadingIcon] and [trailingIcon] stand at the ends (none by default).
 */
@Composable
fun StopSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    stops: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) = StopSlider(
    value, onValueChange, stops, null, modifier, enabled, onValueChangeFinished, leadingIcon,
    trailingIcon,
)

/** The [StopSlider] held or not as [held] says, or as the finger does while it's `null`. */
@Composable
private fun StopSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    stops: Int,
    held: Boolean?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) = WholeSlider(
    value = value,
    onValueChange = onValueChange,
    // One stop alone still needs a range to slide over
    range = 0..(stops - 1).coerceAtLeast(1),
    number = null,
    unit = null,
    held = held,
    modifier = modifier,
    enabled = enabled && stops > 1,
    onValueChangeFinished = onValueChangeFinished,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
)

/**
 * A [BallSlider] of the whole numbers of [range], filled from the start, with [number] of the
 * value in the ball and [unit] of it under the track, each left out while `null`.
 */
@Composable
private fun WholeSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    number: ((Int) -> String)?,
    unit: (@Composable (Int) -> String)?,
    held: Boolean?,
    modifier: Modifier,
    enabled: Boolean,
    onValueChangeFinished: (() -> Unit)?,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?,
) = BallSlider(
    value = value.toFloat(),
    onValueChange = { onValueChange(it.roundToInt()) },
    valueRange = range.first.toFloat()..range.last.toFloat(),
    // The whole numbers between the two ends
    steps = (range.last - range.first - 1).coerceAtLeast(0),
    number = number?.let { { value: Float -> it(value.roundToInt()) } },
    unit = unit?.let { { value: Float -> it(value.roundToInt()) } },
    fillFrom = null,
    held = held,
    modifier = modifier,
    enabled = enabled,
    onValueChangeFinished = onValueChangeFinished,
    leadingIcon = leadingIcon,
    trailingIcon = trailingIcon,
)

/**
 * A slider for a part of [valueRange]: two [PinheadThumb]s on the thin track of the sliders here,
 * filled between them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThinRangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // Follows value, the caller keeps it
    val state = remember(valueRange) {
        RangeSliderState(value.start, value.endInclusive, trackRange = valueRange)
    }
    SideEffect {
        // Neither end can pass the other, the start goes out of the way first
        state.startValue = valueRange.start
        state.endValue = value.endInclusive
        state.startValue = value.start
    }

    RangeSlider(
        state = state,
        onValueChange = onValueChange,
        enabled = enabled,
        startThumb = { PinheadThumb() },
        endThumb = { PinheadThumb() },
        track = { ThinTrack(it.trackRange, it.startValue, it.endValue) },
        modifier = modifier.alpha(if (enabled) 1f else DISABLED_ALPHA),
    )
}

/** A small round handle, like the head of a pin: the player's seek bar's and [ThinRangeSlider]'s. */
@Composable
fun PinheadThumb() = Box(
    Modifier
        .size(PINHEAD_SIZE)
        .background(MaterialTheme.colorScheme.primary, CircleShape)
)

/**
 * An icon at an end of a slider, with [badge] small over its bottom corner when given, cut out of
 * the icon so whatever is behind shows around it.
 */
@Composable
fun SliderIcon(@DrawableRes icon: Int, @DrawableRes badge: Int? = null) = Box(
    // Own layer, so the cut-out clears the icon only and not what's behind it
    Modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
) {
    Icon(painterResource(icon), contentDescription = null)
    badge?.let {
        Icon(
            painter = painterResource(it),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
                .drawBehind { drawCircle(Color.Black, blendMode = BlendMode.Clear) }
                .size(ICON_BADGE_SIZE),
        )
    }
}

/**
 * The slider the ones here are made of: a thin track filled to a ball from the start, or from the
 * value [fillFrom] (marked) when it's given, with [leadingIcon] and [trailingIcon] at the ends. The ball
 * has [number] of the value in it and grows while held; [unit] of the value sits under the middle
 * of the track. Without them the ball is empty and nothing is under the track.
 *
 * @param ballWidth the ball's width at rest, held it grows as much as it does in height; `null` for
 * a circle that widens into a pill for a wide number
 * @param held whether it's drawn held, `null` to follow the finger
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BallSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    number: ((Float) -> String)?,
    unit: (@Composable (Float) -> String)?,
    fillFrom: Float?,
    held: Boolean?,
    modifier: Modifier,
    enabled: Boolean,
    onValueChangeFinished: (() -> Unit)?,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)?,
    ballWidth: Dp? = null,
) = Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.alpha(if (enabled) 1f else DISABLED_ALPHA),
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val dragged by interactionSource.collectIsDraggedAsState()
    val ball by animateDpAsState(
        targetValue = if (held ?: (pressed || dragged)) HELD_BALL_SIZE else BALL_SIZE,
        label = "ball",
    )

    // Follows value, the caller keeps it; a drag moves the ball at once
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    SideEffect { state.value = value }

    // The icons beside the track, the unit under it all
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ICON_GAP),
    ) {
        leadingIcon?.invoke()
        Slider(
            state = state,
            onValueChange = {
                state.value = it
                onValueChange(it)
            },
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            interactionSource = interactionSource,
            thumb = { state ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(THUMB_WIDTH, HELD_BALL_SIZE),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .wrapContentWidth(unbounded = true)
                            .height(ball)
                            .then(
                                if (ballWidth == null)
                                    Modifier.widthIn(min = ball)
                                else
                                    Modifier.width(ballWidth + ball - BALL_SIZE)
                            )
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(horizontal = BALL_PADDING),
                    ) {
                        if (number != null)
                            Text(
                                text = number(state.value),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                            )
                    }
                }
            },
            track = { state -> ThinTrack(state, fillFrom) },
            modifier = Modifier.weight(1f),
        )
        trailingIcon?.invoke()
    }
    if (unit != null)
        Text(
            text = unit(value),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
}

/**
 * The thin track of [BallSlider], filled from its start to the thumb, or from the value
 * [fillFrom] when it's given, with that value marked across it then.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThinTrack(state: SliderState, fillFrom: Float?) = ThinTrack(
    range = state.trackRange,
    from = fillFrom ?: state.trackRange.start,
    to = state.value,
    isMarked = fillFrom != null,
)

/**
 * A thin track over [range], round at both ends, filled between [from] and [to], with [from]
 * marked across it while [isMarked]. The thumbs cover the track, so there's no gap around them.
 */
@Composable
private fun ThinTrack(
    range: ClosedFloatingPointRange<Float>,
    from: Float,
    to: Float,
    isMarked: Boolean = false,
) {
    val active = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.secondaryContainer
    val mark = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(MIDDLE_MARK_HEIGHT)
    ) {
        val span = range.endInclusive - range.start
        // The slider lays the track out from the thumb's middle at the start to it at the end
        fun x(value: Float) =
            if (span == 0f) 0f else ((value - range.start) / span).coerceIn(0f, 1f) * size.width

        val thumbX = x(to)
        val fromX = x(from)
        val height = THIN_TRACK_HEIGHT.toPx()
        val top = (size.height - height) / 2
        val corner = CornerRadius(height / 2)

        drawRoundRect(inactive, Offset(0f, top), Size(size.width, height), corner)
        drawRect(
            color = active,
            topLeft = Offset(min(fromX, thumbX), top),
            size = Size(abs(thumbX - fromX), height),
        )
        if (!isMarked) return@Canvas
        val markWidth = MIDDLE_MARK_WIDTH.toPx()
        drawRoundRect(
            color = mark,
            topLeft = Offset(fromX - markWidth / 2, 0f),
            size = Size(markWidth, size.height),
            cornerRadius = CornerRadius(markWidth / 2),
        )
    }
}

//<editor-fold defaultstate="collapsed" desc="Previews">
@ComponentPreviews
@Composable
private fun ThinRangeSliderPreview() = PreviewTheme {
    Surface {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ThinRangeSlider(value = 12f..225f, onValueChange = {}, valueRange = 0f..240f)
            ThinRangeSlider(
                value = 0f..240f, onValueChange = {}, valueRange = 0f..240f, enabled = false
            )
        }
    }
}

@ComponentPreviews
@Composable
private fun LufsSliderPreview() = PreviewTheme {
    Surface {
        var value by remember { mutableFloatStateOf(-14f) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LufsSlider(value = value, onValueChange = { value = it })
            LufsSlider(value = -16.5f, onValueChange = {})
            // Held, the ball grown
            LufsSlider(value = -11.5f, onValueChange = {}, held = true)
            LufsSlider(value = -12f, onValueChange = {}, enabled = false)
        }
    }
}

@ComponentPreviews
@Composable
private fun MinuteSliderPreview() = PreviewTheme {
    Surface {
        var value by remember { mutableIntStateOf(30) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            MinuteSlider(value = value, onValueChange = { value = it }, range = 10..120, step = 10)
            MinuteSlider(
                value = 10, onValueChange = {}, range = 10..120, step = 10, enabled = false
            )
        }
    }
}

@ComponentPreviews
@Composable
private fun SecondSliderPreview() = PreviewTheme {
    Surface {
        var value by remember { mutableIntStateOf(5) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SecondSlider(value = value, onValueChange = { value = it }, range = 0..10)
            SecondSlider(value = 1, onValueChange = {}, range = 1..60)
            // Held, the ball grown
            SecondSlider(value = 30, onValueChange = {}, range = 1..60, held = true)
            SecondSlider(value = 3, onValueChange = {}, range = 0..5, enabled = false)
            SecondSlider(value = 50, onValueChange = {}, range = 30..300, step = 10)
        }
    }
}

@ComponentPreviews
@Composable
private fun PercentSliderPreview() = PreviewTheme {
    Surface {
        var value by remember { mutableIntStateOf(100) }
        val small = @Composable {
            Icon(painterResource(R.drawable.format_size), null, Modifier.size(18.dp))
        }
        val large = @Composable {
            Icon(painterResource(R.drawable.format_size), null, Modifier.size(28.dp))
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PercentSlider(
                value = value,
                onValueChange = { value = it },
                range = 80..200,
                leadingIcon = small,
                trailingIcon = large,
            )
            PercentSlider(value = 80, onValueChange = {}, range = 80..200)
            // Held, the ball grown
            PercentSlider(value = 150, onValueChange = {}, range = 80..200, held = true)
            PercentSlider(value = 120, onValueChange = {}, range = 80..200, enabled = false)
        }
    }
}

@ComponentPreviews
@Composable
private fun CountSliderPreview() = PreviewTheme {
    Surface {
        var value by remember { mutableIntStateOf(3) }
        val times = @Composable { it: Int -> pluralStringResource(Res.plurals.unit_time, it) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            CountSlider(value = value, onValueChange = { value = it }, range = 0..10, unit = times)
            CountSlider(value = 1, onValueChange = {}, range = 0..10, unit = times)
            // Held, the ball grown
            CountSlider(value = 5, onValueChange = {}, range = 0..10, unit = times, held = true)
            CountSlider(value = 2, onValueChange = {}, range = 0..10, unit = times, enabled = false)
        }
    }
}

@ComponentPreviews
@Composable
private fun StopSliderPreview() = PreviewTheme {
    Surface {
        var value by remember { mutableIntStateOf(2) }
        val sd = @Composable { Icon(painterResource(R.drawable.sd), null) }
        val hd = @Composable { Icon(painterResource(R.drawable.hd), null) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            StopSlider(
                value = value,
                onValueChange = { value = it },
                stops = 4,
                leadingIcon = sd,
                trailingIcon = hd,
            )
            StopSlider(value = 0, onValueChange = {}, stops = 8)
            // Held, the ball grown
            StopSlider(value = 1, onValueChange = {}, stops = 3, held = true)
            StopSlider(value = 1, onValueChange = {}, stops = 3, enabled = false)
        }
    }
}

@ComponentPreviews
@Composable
private fun PixelSliderPreview() = PreviewTheme {
    Surface {
        var value by remember { mutableIntStateOf(768) }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Filled back to the mark at 1024, then past it
            PixelSlider(
                value = value,
                onValueChange = { value = it },
                range = 256..1536,
                step = 256,
                fillFrom = 1024,
            )
            PixelSlider(
                value = 1536,
                onValueChange = {},
                range = 256..1536,
                step = 256,
                fillFrom = 1024
            )
            PixelSlider(
                value = 512,
                onValueChange = {},
                range = 256..1536,
                step = 256,
                fillFrom = 1024,
                enabled = false,
            )
        }
    }
}
//</editor-fold>
