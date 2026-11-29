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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.knighthat.kreate3.R
import me.knighthat.kreate3.database.model.Requirement

/**
 * The options of a screen in a sheet: [actions] as a row of buttons, an icon
 * over its label ([LabeledIconButton]), then [filters], [entries] and [lastEntries] under a
 * divider, then [options] under another one, below every row, `null` for none.
 *
 * @param actions at most 4 buttons, more go in [entries]; gets `close`, which slides the sheet away
 * and then runs what it is given; an action calls it, an option applies at once and leaves the sheet
 * open
 * @param options what applies at once ([ConfigToggle]s, filters), last in the sheet; gets `close`
 * for what a row does besides, like a long press
 * @param filters filter chips, which apply at once and come before the rows, e.g. the Songs tab's
 * sources; `null` while there's nothing to show
 * @param entries actions less used as rows ([ConfigEntry]), which get `close` like [actions]
 * @param lastEntries rows like [entries] after them, above [options] (Delete all)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigSheet(
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.(close: (then: () -> Unit) -> Unit) -> Unit)?,
    options: (@Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit)? = null,
    entries: (@Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit)? = null,
    lastEntries: (@Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit)? = null,
    filters: (@Composable ColumnScope.() -> Unit)? = null,
) {
    // A sheet taller than half the screen opens on its top half, the rest is a drag up
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    val scope = rememberCoroutineScope()

    fun close(then: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            then()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        ConfigSheetContent(
            actions = actions?.let { { it(::close) } },
            options = options?.let { { it(::close) } },
            entries = entries?.let { { it(::close) } },
            lastEntries = lastEntries?.let { { it(::close) } },
            filters = filters,
        )
    }
}

@Composable
private fun ConfigSheetContent(
    actions: (@Composable RowScope.() -> Unit)?,
    options: (@Composable ColumnScope.() -> Unit)?,
    entries: (@Composable ColumnScope.() -> Unit)? = null,
    lastEntries: (@Composable ColumnScope.() -> Unit)? = null,
    filters: (@Composable ColumnScope.() -> Unit)? = null,
) = Column(
    Modifier
        .verticalScroll(rememberScrollState())
        .padding(bottom = 16.dp)
) {
    if (actions != null) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            modifier = Modifier.fillMaxWidth(),
        ) { actions() }
        // A sheet of options alone starts on them, the divider only parts them from the buttons
        if (filters != null || entries != null || options != null || lastEntries != null)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
    }
    // The filters lead into the rows, no divider between them
    filters?.invoke(this)
    entries?.invoke(this)
    lastEntries?.invoke(this)
    // The options apply at once, under every row that acts
    if (options != null) {
        if (entries != null || lastEntries != null)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
        options()
    }
}

/**
 * An action of a [ConfigSheet] as a row, for the ones used less than its buttons. Unless
 * [enabled], the row is grayed out and can't be tapped.
 *
 * @param summary a line under the label, e.g. why the action can't be used
 * @param loading a spinner in place of the icon, while the action is under way
 * @param onLongClick what a long press does, nothing when `null`
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConfigEntry(
    @DrawableRes icon: Int,
    label: String,
    enabled: Boolean = true,
    summary: String? = null,
    loading: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) = ListItem(
    content = { Text(label) },
    supportingContent = summary?.let { { Text(it) } },
    leadingContent = {
        if (loading)
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        else
            Icon(painterResource(icon), contentDescription = null)
    },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier
        .combinedClickable(enabled = enabled, onLongClick = onLongClick, onClick = onClick)
        // The look of a disabled button
        .alpha(if (enabled) 1f else 0.38f),
)

/**
 * An option of a [ConfigSheet] that is on or off, a tap on the row turns it around. Unless
 * [enabled], the row is grayed out and can't be tapped.
 *
 * @param loading a spinner in place of the icon, while what a tap asked for is under way
 * @param onLongClick what a long press does, nothing when `null`
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ConfigToggle(
    @DrawableRes icon: Int,
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    loading: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onToggle: () -> Unit,
) = ListItem(
    content = { Text(label) },
    leadingContent = {
        if (loading)
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        else
            Icon(painterResource(icon), contentDescription = null)
    },
    // The row takes the tap, the switch only shows it
    trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier
        .then(
            if (onLongClick == null) {
                Modifier.toggleable(
                    value = checked,
                    enabled = enabled,
                    role = Role.Switch,
                    onValueChange = { onToggle() },
                )
            } else {
                // toggleable takes no long press, the switch's state is said by hand
                Modifier
                    .combinedClickable(
                        enabled = enabled,
                        role = Role.Switch,
                        onLongClick = onLongClick,
                        onClick = onToggle,
                    )
                    .semantics { toggleableState = ToggleableState(checked) }
            }
        )
        // The look of a disabled button
        .alpha(if (enabled) 1f else 0.38f),
)

//<editor-fold defaultstate="collapsed" desc="Previews">
/** What the sheet shows, without the sheet: a preview can't open one. */
@OptIn(ExperimentalMaterial3Api::class)
@ComponentPreviews
@Composable
private fun ConfigSheetPreview() = PreviewTheme {
    Surface(color = BottomSheetDefaults.ContainerColor) {
        Column(modifier = Modifier.width(360.dp)) {
            BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
            ConfigSheetContent(
                actions = {
                    LabeledIconButton(R.drawable.play_arrow, "Play") {}
                    LabeledIconButton(R.drawable.shuffle, "Shuffle") {}
                    LabeledIconButton(R.drawable.casino, "Random", enabled = false) {}
                },
                filters = {
                    FilterChips {
                        RequirementChip(
                            R.drawable.thumb_down,
                            "Disliked",
                            Requirement.MUST_NOT_HAVE,
                            {},
                        )
                        RequirementChip(R.drawable.cloud_done, "Cached", Requirement.NEUTRAL, {})
                    }
                },
                options = {
                    ConfigToggle(R.drawable.search, "Search bar", checked = true) {}
                    ConfigToggle(R.drawable.download, "Download", checked = false) {}
                    ConfigToggle(R.drawable.lock, "Loading", checked = false, loading = true) {}
                    ConfigToggle(R.drawable.date_range, "Off", checked = false, enabled = false) {}
                },
            )
        }
    }
}

/** Rows of actions under the buttons, like an artist's menu. */
@OptIn(ExperimentalMaterial3Api::class)
@ComponentPreviews
@Composable
private fun ConfigSheetEntriesPreview() = PreviewTheme {
    Surface(color = BottomSheetDefaults.ContainerColor) {
        Column(modifier = Modifier.width(360.dp)) {
            BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
            ConfigSheetContent(
                actions = {
                    LabeledIconButton(R.drawable.play_arrow, "Play") {}
                    LabeledIconToggle(
                        isSet = true,
                        enabled = true,
                        setIcon = R.drawable.how_to_reg,
                        unsetIcon = R.drawable.person_add,
                        label = "Follow",
                    ) {}
                    LabeledIconButton(R.drawable.share, "Share", enabled = false) {}
                },
                options = null,
                entries = {
                    ConfigEntry(R.drawable.shuffle, "Shuffle") {}
                    ConfigEntry(R.drawable.queue_play_next, "Play next") {}
                    ConfigEntry(R.drawable.info, "Details") {}
                },
            )
        }
    }
}

/** A row after the others, above the options, like Downloaded's Delete all. */
@OptIn(ExperimentalMaterial3Api::class)
@ComponentPreviews
@Composable
private fun ConfigSheetLastEntriesPreview() = PreviewTheme {
    Surface(color = BottomSheetDefaults.ContainerColor) {
        Column(modifier = Modifier.width(360.dp)) {
            BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
            ConfigSheetContent(
                actions = {
                    LabeledIconButton(R.drawable.play_arrow, "Play") {}
                    LabeledIconButton(R.drawable.shuffle, "Shuffle") {}
                    LabeledIconButton(R.drawable.queue_play_next, "Add next") {}
                    LabeledIconButton(R.drawable.playlist_add, "Add last") {}
                },
                options = {
                    ConfigToggle(R.drawable.download, "Download", checked = false) {}
                },
                lastEntries = { ConfigEntry(R.drawable.delete, "Delete all") {} },
            )
        }
    }
}

/** A sheet of actions alone has no divider. */
@OptIn(ExperimentalMaterial3Api::class)
@ComponentPreviews
@Composable
private fun ConfigSheetActionsPreview() = PreviewTheme {
    Surface(color = BottomSheetDefaults.ContainerColor) {
        Column(modifier = Modifier.width(360.dp)) {
            BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
            ConfigSheetContent(
                actions = { LabeledIconButton(R.drawable.casino, "Random") {} },
                options = null,
            )
        }
    }
}
//</editor-fold>
