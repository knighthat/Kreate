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

package me.knighthat.kreate3.ui.screen.account

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.section_header_date_range
import me.knighthat.kreate3.composeapp.resources.section_header_source
import me.knighthat.kreate3.database.model.Requirement
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.ui.component.FilterChips
import me.knighthat.kreate3.ui.component.RequirementChip
import me.knighthat.kreate3.ui.component.icon
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.screen.home.OriginChoice
import org.jetbrains.compose.resources.stringResource
import java.util.Calendar
import java.util.TimeZone

/** A ready-made choice of a [DateRangeFilter]: its label and its days, `null` for every day. */
@Immutable
data class RangePreset(@StringRes val label: Int, val range: HistoryRange?)

/** Height of the calendar in a [DateRangeFilter], a few weeks of a month and its headline. */
private val DATE_PICKER_HEIGHT = 480.dp

/** Room under a sheet's chips, which sets them apart from what follows. */
private val SPACE_BELOW_CHIPS = 8.dp

/** Names a part of a filter sheet, e.g. History's or Statistics'. */
@Composable
internal fun SheetHeader(title: String) =
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
    )

/**
 * A chip per origin of [choices] ([RequirementChip]), selected for those [choice] shows and in
 * red for those it excludes. A tap moves a chip to its next state, see [OriginChoice.next].
 */
@Composable
private fun OriginChips(
    choices: List<Origin>,
    choice: OriginChoice,
    onToggle: (Origin) -> Unit,
    enabled: Boolean = true,
) {
    choices.forEach {
        RequirementChip(
            icon = it.icon,
            label = stringResource(it.sourceRes),
            requirement = when (it) {
                in choice.shown -> Requirement.MUST_HAVE
                in choice.excluded -> Requirement.MUST_NOT_HAVE
                else -> Requirement.NEUTRAL
            },
            onClick = { onToggle(it) },
            enabled = enabled,
        )
    }
}

/**
 * The Source part of a filter sheet with other parts: a header over the [OriginChips]. Nothing
 * while there are no [choices].
 */
@Composable
internal fun OriginFilter(
    choices: List<Origin>,
    choice: OriginChoice,
    onToggle: (Origin) -> Unit,
) {
    if (choices.isEmpty()) return

    SheetHeader(stringResource(Res.string.section_header_source))
    FilterChips { OriginChips(choices, choice, onToggle) }
}

/**
 * The chips of a [me.knighthat.kreate3.ui.component.ConfigSheet]'s `filters`, without headers:
 * the [OriginChips], then [others] right after them, with a space below them all. `null` while
 * there is neither, so the sheet leaves no room for them.
 *
 * @param originsEnabled whether the source chips can be tapped
 * @param others the chips narrowing the list by something else than its items' origin
 */
internal fun sheetFilters(
    choices: List<Origin>,
    choice: OriginChoice,
    onToggle: (Origin) -> Unit,
    originsEnabled: Boolean = true,
    others: (@Composable FlowRowScope.() -> Unit)? = null,
): (@Composable ColumnScope.() -> Unit)? =
    if (choices.isEmpty() && others == null) null else {
        {
            FilterChips {
                OriginChips(choices, choice, onToggle, originsEnabled)
                others?.invoke(this)
            }
            Spacer(Modifier.height(SPACE_BELOW_CHIPS))
        }
    }

/**
 * The Date range part of a filter sheet: a chip per preset, then a calendar up to today. A preset
 * applies at once, a range on the calendar once its last day is picked.
 *
 * @param range the days shown, `null` for every day
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DateRangeFilter(
    range: HistoryRange?,
    presets: List<RangePreset>,
    onPick: (HistoryRange?) -> Unit,
) {
    val now = remember { System.currentTimeMillis() }
    val zone = remember { TimeZone.getDefault() }
    val today = remember(now, zone) { utcDay(now, zone) }
    val thisYear =
        remember(now, zone) {
            Calendar.getInstance(zone).apply { timeInMillis = now }[Calendar.YEAR]
        }
    val dates = rememberDateRangePickerState(
        initialSelectedStartDateMillis = range?.firstDay,
        initialSelectedEndDateMillis = range?.lastDay,
        selectableDates = remember(today, thisYear) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today
                override fun isSelectableYear(year: Int) = year <= thisYear
            }
        },
    )
    val currentRange by rememberUpdatedState(range)
    val currentPick by rememberUpdatedState(onPick)

    // A range picked on the calendar shows once it has both ends, a start alone waits for its end
    LaunchedEffect(dates.selectedStartDateMillis, dates.selectedEndDateMillis) {
        val start = dates.selectedStartDateMillis ?: return@LaunchedEffect
        val end = dates.selectedEndDateMillis ?: return@LaunchedEffect
        HistoryRange(start, end).takeIf { it != currentRange }?.let(currentPick)
    }

    SheetHeader(stringResource(Res.string.section_header_date_range))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        presets.forEach { preset ->
            val days = preset.range
            FilterChip(
                selected = days == range,
                onClick = {
                    dates.setSelection(days?.firstDay, days?.lastDay)
                    days?.let { dates.displayedMonthMillis = it.firstDay }
                    // Every day isn't a selection of the calendar, it's applied here
                    if (days == null) onPick(null)
                },
                label = { Text(stringResource(preset.label)) },
            )
        }
    }
    // The calendar scrolls by itself, inside the sheet it needs a height of its own
    DateRangePicker(
        state = dates,
        title = null,
        showModeToggle = false,
        // The sheet's color, the picker's own is for a dialog
        colors = DatePickerDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.height(DATE_PICKER_HEIGHT),
    )
}
