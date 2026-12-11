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

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.constant_contrast_level_high
import me.knighthat.kreate3.composeapp.resources.constant_contrast_level_medium
import me.knighthat.kreate3.composeapp.resources.constant_contrast_level_normal
import me.knighthat.kreate3.composeapp.resources.constant_default_repeat_all
import me.knighthat.kreate3.composeapp.resources.constant_default_repeat_off
import me.knighthat.kreate3.composeapp.resources.constant_default_repeat_one
import me.knighthat.kreate3.composeapp.resources.constant_lyrics_sync_line
import me.knighthat.kreate3.composeapp.resources.constant_lyrics_sync_none
import me.knighthat.kreate3.composeapp.resources.constant_lyrics_sync_word
import me.knighthat.kreate3.composeapp.resources.constant_playback_failure_action_retry_then_skip
import me.knighthat.kreate3.composeapp.resources.constant_playback_failure_action_retry_then_stop
import me.knighthat.kreate3.composeapp.resources.constant_playback_failure_action_skip
import me.knighthat.kreate3.composeapp.resources.constant_playback_failure_action_stop
import me.knighthat.kreate3.composeapp.resources.constant_stream_quality_high
import me.knighthat.kreate3.composeapp.resources.constant_stream_quality_low
import me.knighthat.kreate3.composeapp.resources.constant_stream_quality_medium
import me.knighthat.kreate3.composeapp.resources.constant_stream_quality_original
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_automatic
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_dark
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_light
import me.knighthat.kreate3.composeapp.resources.constant_theme_mode_pitch_black
import me.knighthat.kreate3.composeapp.resources.screen_title_general
import me.knighthat.kreate3.composeapp.resources.screen_title_network
import me.knighthat.kreate3.composeapp.resources.screen_title_player
import me.knighthat.kreate3.composeapp.resources.screen_title_ui
import me.knighthat.kreate3.composeapp.resources.semantic_settings
import me.knighthat.kreate3.composeapp.resources.setting_description_allow_change_in_player_off
import me.knighthat.kreate3.composeapp.resources.setting_description_allow_change_in_player_on
import me.knighthat.kreate3.composeapp.resources.setting_description_always_fetch_lyrics_off
import me.knighthat.kreate3.composeapp.resources.setting_description_always_fetch_lyrics_on
import me.knighthat.kreate3.composeapp.resources.setting_description_default_shuffle
import me.knighthat.kreate3.composeapp.resources.setting_description_even_out_loudness
import me.knighthat.kreate3.composeapp.resources.setting_description_pause_history_off
import me.knighthat.kreate3.composeapp.resources.setting_description_pause_history_on
import me.knighthat.kreate3.composeapp.resources.setting_description_report_plays_off
import me.knighthat.kreate3.composeapp.resources.setting_description_report_plays_on
import me.knighthat.kreate3.composeapp.resources.setting_header_lyrics
import me.knighthat.kreate3.composeapp.resources.setting_title_allow_change_in_player
import me.knighthat.kreate3.composeapp.resources.setting_title_always_fetch_lyrics
import me.knighthat.kreate3.composeapp.resources.setting_title_contrast
import me.knighthat.kreate3.composeapp.resources.setting_title_default_repeat
import me.knighthat.kreate3.composeapp.resources.setting_title_default_shuffle
import me.knighthat.kreate3.composeapp.resources.setting_title_even_out_loudness
import me.knighthat.kreate3.composeapp.resources.setting_title_lyrics_source
import me.knighthat.kreate3.composeapp.resources.setting_title_pause_history
import me.knighthat.kreate3.composeapp.resources.setting_title_preferred_timing
import me.knighthat.kreate3.composeapp.resources.setting_title_radio_from_search
import me.knighthat.kreate3.composeapp.resources.setting_title_radio_from_songs
import me.knighthat.kreate3.composeapp.resources.setting_title_report_plays
import me.knighthat.kreate3.composeapp.resources.setting_title_theme
import me.knighthat.kreate3.composeapp.resources.setting_title_when_a_song_fails
import me.knighthat.kreate3.composeapp.resources.source_jellyfin
import me.knighthat.kreate3.composeapp.resources.source_ytm
import me.knighthat.kreate3.composeapp.resources.status_not_signed_in
import me.knighthat.kreate3.composeapp.resources.status_signed_in
import me.knighthat.kreate3.constant.ContrastLevel
import me.knighthat.kreate3.constant.DefaultRepeat
import me.knighthat.kreate3.constant.OpenSubsonicAuth
import me.knighthat.kreate3.constant.PlaybackFailureAction
import me.knighthat.kreate3.constant.StreamQuality
import me.knighthat.kreate3.constant.ThemeMode
import me.knighthat.kreate3.lyrics.LyricsFinder
import me.knighthat.kreate3.model.LyricsSync
import me.knighthat.kreate3.playback.DefaultModes
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.Secrets
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.provider.youtube.YouTubeAccountState
import me.knighthat.kreate3.provider.youtube.isYouTubeSession
import me.knighthat.kreate3.tv.R
import me.knighthat.kreate3.tv.ui.component.EdgeClearBringIntoViewSpec
import me.knighthat.kreate3.tv.ui.component.FADING_EDGE_LENGTH
import me.knighthat.kreate3.tv.ui.component.SettingsChoice
import me.knighthat.kreate3.tv.ui.component.SettingsEntry
import me.knighthat.kreate3.tv.ui.component.SettingsSwitch
import me.knighthat.kreate3.tv.ui.component.UNSELECTED_ALPHA
import me.knighthat.kreate3.tv.ui.component.YouTubeAccountModal
import me.knighthat.kreate3.tv.ui.component.verticalFadingEdges
import me.knighthat.kreate3.tv.ui.component.verticalPageSlide
import me.knighthat.kreate3.tv.ui.navigation.JellyfinSignIn
import me.knighthat.kreate3.tv.ui.navigation.OpenSubsonicSignIn
import me.knighthat.kreate3.tv.ui.navigation.Route
import me.knighthat.kreate3.tv.ui.navigation.YouTubeSignIn
import me.knighthat.kreate3.ui.component.asString
import me.knighthat.kreate3.ui.component.openSubsonicName
import me.knighthat.kreate3.ui.component.sourceRes
import me.knighthat.kreate3.ui.screen.settings.network.youtube.YouTubeAccountViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

// How much of the screen the navigation takes, the page has the rest
private const val NAVIGATION_WIDTH = 0.3f

// Between a pane's contents and the edge it shares with the other one
private val PANE_GAP = 24.dp

private enum class SettingsPage {
    GENERAL,
    ACCOUNTS,
    UI,
    PLAYER,
    NETWORK,
}

private val SettingsPage.title: String
    @Composable get() = when (this) {
        SettingsPage.GENERAL -> stringResource(Res.string.screen_title_general)
        SettingsPage.ACCOUNTS -> androidx.compose.ui.res.stringResource(
            R.string.screen_title_accounts
        )

        SettingsPage.UI -> stringResource(Res.string.screen_title_ui)
        SettingsPage.PLAYER -> stringResource(Res.string.screen_title_player)
        SettingsPage.NETWORK -> stringResource(Res.string.screen_title_network)
    }

/** A row of the settings that opens a screen, and the [route] to it. */
private enum class SignInRow(val route: Route) {
    YOUTUBE(YouTubeSignIn),
    OPEN_SUBSONIC(OpenSubsonicSignIn),
    JELLYFIN(JellyfinSignIn),
}

/**
 * The settings in two panes: the pages' names at the start, and beside them the selected page. OK on
 * a name shows its page; Right moves into the page, on its first row, and Left or Back return to the
 * selected name. Back on the names leaves the screen. Coming back from a screen a row opened, the
 * cursor is on that row again.
 *
 * @param onOpen opens the screen a row leads to
 * @param safePadding the overscan, the panes run under it with their contents inside
 */
@Composable
fun SettingsScreen(
    onOpen: (Route) -> Unit,
    safePadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var selected by rememberSaveable { mutableStateOf(SettingsPage.GENERAL) }
    var isInPage by remember { mutableStateOf(false) }
    val nameFocus = remember { SettingsPage.entries.associateWith { FocusRequester() } }
    // The first row of each page: one each, two pages are composed while one slides over the other
    val pageFocus = remember { SettingsPage.entries.associateWith { FocusRequester() } }
    // The row whose screen is on top of this one
    var openedRow by rememberSaveable { mutableStateOf<SignInRow?>(null) }
    val openedRowFocus = remember { FocusRequester() }

    val layoutDirection = LocalLayoutDirection.current
    val start = safePadding.calculateStartPadding(layoutDirection)
    val end = safePadding.calculateEndPadding(layoutDirection)
    val top = safePadding.calculateTopPadding()
    val bottom = safePadding.calculateBottomPadding()

    // Runs again once a screen a row opened closes
    LaunchedEffect(Unit) {
        if (openedRow == null) {
            nameFocus.getValue(selected).requestFocus()
        } else {
            withFrameNanos {}
            openedRowFocus.requestFocus()
            openedRow = null
        }
    }
    BackHandler(enabled = isInPage) { nameFocus.getValue(selected).requestFocus() }

    Row(modifier.fillMaxSize()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth(NAVIGATION_WIDTH)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(start = start, top = top, end = PANE_GAP, bottom = bottom)
                .focusProperties {
                    onEnter = { nameFocus.getValue(selected).requestFocus() }
                    // Only Left and Right change panes
                    onExit = { if (requestedFocusDirection.isVertical) cancelFocusChange() }
                }
                .focusGroup()
        ) {
            Text(
                text = stringResource(Res.string.semantic_settings),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(start = 16.dp, bottom = 16.dp)
            )
            SettingsPage.entries.forEach {
                PageName(
                    title = it.title,
                    isSelected = it == selected,
                    onClick = { selected = it },
                    modifier = Modifier.focusRequester(nameFocus.getValue(it))
                )
            }
        }

        AnimatedContent(
            targetState = selected,
            // A later page comes up from the bottom, an earlier one down from the top
            transitionSpec = { verticalPageSlide(forward = targetState > initialState) },
            label = "settings page",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .onFocusChanged { isInPage = it.hasFocus }
                .focusProperties {
                    // Not when the cursor is put back on a row further down
                    onEnter = {
                        if (requestedFocusDirection == FocusDirection.Right)
                            pageFocus.getValue(selected).requestFocus()
                    }
                    onExit = { if (requestedFocusDirection.isVertical) cancelFocusChange() }
                }
                .focusGroup()
        ) { page ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = PANE_GAP, top = top, end = end)
            ) {
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineMedium,
                    // The first row level with the first name
                    modifier = Modifier.padding(start = 16.dp, bottom = 24.dp)
                )

                val scroll = rememberScrollState()
                // A row scrolled to stays clear of the fades
                val margin = with(LocalDensity.current) { FADING_EDGE_LENGTH.toPx() }
                CompositionLocalProvider(
                    LocalBringIntoViewSpec provides remember(margin) {
                        EdgeClearBringIntoViewSpec(margin)
                    }
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalFadingEdges(scroll)
                            .verticalScroll(scroll)
                            .padding(bottom = bottom)
                    ) {
                        val firstRow = Modifier.focusRequester(pageFocus.getValue(page))
                        when (page) {
                            SettingsPage.GENERAL -> GeneralPage(firstRow)
                            SettingsPage.ACCOUNTS -> AccountsPage(
                                onOpen = {
                                    openedRow = it
                                    onOpen(it.route)
                                },
                                rowModifier = {
                                    if (it == openedRow)
                                        Modifier.focusRequester(openedRowFocus)
                                    else
                                        Modifier
                                },
                                firstRow = firstRow
                            )

                            SettingsPage.UI -> UiPage(firstRow)
                            SettingsPage.PLAYER -> PlayerPage(firstRow)
                            SettingsPage.NETWORK -> NetworkPage(firstRow)
                        }
                    }
                }
            }
        }
    }
}

private val FocusDirection.isVertical: Boolean
    get() = this == FocusDirection.Up || this == FocusDirection.Down

/**
 * A page's name in the navigation: undimmed while its page is the one shown, dimmed otherwise,
 * outlined while it has the cursor.
 */
@Composable
private fun PageName(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val colors = MaterialTheme.colorScheme
    val content by animateColorAsState(
        if (isSelected) colors.onSurface else colors.onSurface.copy(alpha = UNSELECTED_ALPHA)
    )
    val outline by animateColorAsState(if (isFocused) colors.onSurface else Color.Transparent)
    val shape = RoundedCornerShape(12.dp)

    Text(
        text = title,
        color = content,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(2.dp, outline, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun GeneralPage(firstRow: Modifier) {
    val backgroundPlayback by Preferences.TV_BACKGROUND_PLAYBACK.collectAsStateWithLifecycle()

    SettingsSwitch(
        title = androidx.compose.ui.res.stringResource(
            R.string.setting_title_background_playback
        ),
        summary = androidx.compose.ui.res.stringResource(
            if (backgroundPlayback)
                R.string.setting_description_background_playback_on
            else
                R.string.setting_description_background_playback_off
        ),
        checked = backgroundPlayback,
        onCheckedChange = Preferences.TV_BACKGROUND_PLAYBACK::update,
        modifier = firstRow
    )
}

@Composable
private fun AccountsPage(
    onOpen: (SignInRow) -> Unit,
    rowModifier: (SignInRow) -> Modifier,
    firstRow: Modifier,
    viewModel: YouTubeAccountViewModel = koinViewModel(),
) {
    val cookies by Secrets.YOUTUBE_COOKIES.collectAsStateWithLifecycle()
    val youTubeEnabled by Preferences.YOUTUBE_ACCOUNT_ENABLED.collectAsStateWithLifecycle()
    val serverEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    val auth by Preferences.OPEN_SUBSONIC_AUTH.collectAsStateWithLifecycle()
    val username by Secrets.OPEN_SUBSONIC_USERNAME.collectAsStateWithLifecycle()
    val password by Secrets.OPEN_SUBSONIC_PASSWORD.collectAsStateWithLifecycle()
    val apiKey by Secrets.OPEN_SUBSONIC_API_KEY.collectAsStateWithLifecycle()
    val reportPlays by Preferences.OPEN_SUBSONIC_REPORT_PLAYS.collectAsStateWithLifecycle()
    val jellyfinEnabled by Preferences.JELLYFIN_ENABLED.collectAsStateWithLifecycle()
    val jellyfinToken by Secrets.JELLYFIN_TOKEN.collectAsStateWithLifecycle()
    val jellyfinReports by Preferences.JELLYFIN_REPORT_PLAYS.collectAsStateWithLifecycle()
    val account by viewModel.account.collectFlowAsState()
    val channels by viewModel.channels.collectFlowAsState()
    val pageId by viewModel.pageId.collectFlowAsState()
    var isAccountOpen by rememberSaveable { mutableStateOf(false) }

    // Signed in = the source is in use with a session or every credential of the way chosen. A
    // session YouTube ended needs signing in again
    val youTubeSignedIn = youTubeEnabled && isYouTubeSession(cookies) &&
            account != YouTubeAccountState.Ended
    val serverSignedIn = serverEnabled && when (auth) {
        OpenSubsonicAuth.PASSWORD -> username.isNotEmpty() && password.isNotEmpty()
        OpenSubsonicAuth.API_KEY -> apiKey.isNotEmpty()
    }

    // Signed in, the row shows whose account it is and opens its channels and Sign out
    SettingsEntry(
        title = stringResource(Res.string.source_ytm),
        summary = (account as? YouTubeAccountState.SignedIn)?.account?.name
            ?.takeIf { youTubeSignedIn }
            ?: signInStatus(youTubeSignedIn),
        onClick = {
            if (youTubeSignedIn) isAccountOpen = true else onOpen(SignInRow.YOUTUBE)
        },
        modifier = firstRow.then(rowModifier(SignInRow.YOUTUBE))
    )
    if (isAccountOpen && youTubeSignedIn)
        YouTubeAccountModal(
            channels = channels,
            pageId = pageId,
            onPick = viewModel::switchTo,
            onSignOut = viewModel::signOut,
            onDismiss = { isAccountOpen = false }
        )
    SettingsEntry(
        title = openSubsonicName().asString(),
        summary = signInStatus(serverSignedIn),
        onClick = { onOpen(SignInRow.OPEN_SUBSONIC) },
        modifier = rowModifier(SignInRow.OPEN_SUBSONIC)
    )
    // Means nothing while the server isn't used
    if (serverEnabled) SettingsSwitch(
        title = stringResource(Res.string.setting_title_report_plays),
        summary = stringResource(
            if (reportPlays)
                Res.string.setting_description_report_plays_on
            else
                Res.string.setting_description_report_plays_off,
            openSubsonicName().asString()
        ),
        checked = reportPlays,
        onCheckedChange = Preferences.OPEN_SUBSONIC_REPORT_PLAYS::update
    )
    SettingsEntry(
        title = stringResource(Res.string.source_jellyfin),
        summary = signInStatus(jellyfinEnabled && jellyfinToken.isNotEmpty()),
        onClick = { onOpen(SignInRow.JELLYFIN) },
        modifier = rowModifier(SignInRow.JELLYFIN)
    )
    if (jellyfinEnabled) SettingsSwitch(
        title = stringResource(Res.string.setting_title_report_plays),
        summary = stringResource(
            if (jellyfinReports)
                Res.string.setting_description_report_plays_on
            else
                Res.string.setting_description_report_plays_off,
            stringResource(Res.string.source_jellyfin)
        ),
        checked = jellyfinReports,
        onCheckedChange = Preferences.JELLYFIN_REPORT_PLAYS::update
    )
}

@Composable
private fun signInStatus(signedIn: Boolean): String =
    stringResource(if (signedIn) Res.string.status_signed_in else Res.string.status_not_signed_in)

@Composable
private fun UiPage(firstRow: Modifier) {
    val themeMode by Preferences.THEME_MODE.collectAsStateWithLifecycle()
    val contrastLevel by Preferences.CONTRAST_LEVEL.collectAsStateWithLifecycle()

    SettingsChoice(
        title = stringResource(Res.string.setting_title_theme),
        selected = themeMode.onTv,
        options = TV_THEME_MODES,
        label = { stringResource(it.labelRes) },
        onSelect = Preferences.THEME_MODE::update,
        modifier = firstRow
    )
    SettingsChoice(
        title = stringResource(Res.string.setting_title_contrast),
        selected = contrastLevel,
        options = ContrastLevel.entries,
        label = { stringResource(it.labelRes) },
        onSelect = Preferences.CONTRAST_LEVEL::update
    )
}

@Composable
private fun PlayerPage(firstRow: Modifier, finder: LyricsFinder = koinInject()) {
    val homeTapRadio by Preferences.HOME_SONGS_TAP_RADIO.collectAsStateWithLifecycle()
    val searchTapRadio by Preferences.SEARCH_SONGS_TAP_RADIO.collectAsStateWithLifecycle()
    val failureAction by Preferences.PLAYBACK_FAILURE_ACTION.collectAsStateWithLifecycle()
    val defaultRepeat by Preferences.PLAYBACK_DEFAULT_REPEAT.collectAsStateWithLifecycle()
    val defaultShuffle by Preferences.PLAYBACK_DEFAULT_SHUFFLE.collectAsStateWithLifecycle()
    val rememberModes by Preferences.PLAYBACK_REMEMBER_MODES.collectAsStateWithLifecycle()
    val loudness by Preferences.LOUDNESS_NORMALIZATION.collectAsStateWithLifecycle()
    val historyPaused by Preferences.PLAYBACK_HISTORY_PAUSED.collectAsStateWithLifecycle()
    val lyricsSource by Preferences.LYRICS_SOURCE.collectAsStateWithLifecycle()
    val lyricsSync by Preferences.LYRICS_SYNC.collectAsStateWithLifecycle()
    val lyricsAlwaysLive by Preferences.LYRICS_ALWAYS_LIVE.collectAsStateWithLifecycle()

    SettingsSwitch(
        title = stringResource(Res.string.setting_title_radio_from_songs),
        summary = radioSummary(homeTapRadio),
        checked = homeTapRadio,
        onCheckedChange = Preferences.HOME_SONGS_TAP_RADIO::update,
        modifier = firstRow
    )
    SettingsSwitch(
        title = stringResource(Res.string.setting_title_radio_from_search),
        summary = radioSummary(searchTapRadio),
        checked = searchTapRadio,
        onCheckedChange = Preferences.SEARCH_SONGS_TAP_RADIO::update
    )
    SettingsChoice(
        title = stringResource(Res.string.setting_title_when_a_song_fails),
        selected = failureAction,
        options = PlaybackFailureAction.entries,
        label = { stringResource(it.labelRes) },
        onSelect = Preferences.PLAYBACK_FAILURE_ACTION::update
    )
    SettingsChoice(
        title = stringResource(Res.string.setting_title_default_repeat),
        selected = defaultRepeat,
        options = DefaultRepeat.entries,
        label = { stringResource(it.labelRes) },
        onSelect = DefaultModes::setRepeat
    )
    SettingsSwitch(
        title = stringResource(Res.string.setting_title_default_shuffle),
        summary = stringResource(Res.string.setting_description_default_shuffle),
        checked = defaultShuffle,
        onCheckedChange = DefaultModes::setShuffle
    )
    SettingsSwitch(
        title = stringResource(Res.string.setting_title_allow_change_in_player),
        summary = stringResource(
            if (rememberModes)
                Res.string.setting_description_allow_change_in_player_on
            else
                Res.string.setting_description_allow_change_in_player_off
        ),
        checked = rememberModes,
        onCheckedChange = Preferences.PLAYBACK_REMEMBER_MODES::update
    )
    SettingsSwitch(
        title = stringResource(Res.string.setting_title_even_out_loudness),
        summary = stringResource(Res.string.setting_description_even_out_loudness),
        checked = loudness,
        onCheckedChange = Preferences.LOUDNESS_NORMALIZATION::update
    )
    SettingsSwitch(
        title = stringResource(Res.string.setting_title_pause_history),
        summary = stringResource(
            if (historyPaused)
                Res.string.setting_description_pause_history_on
            else
                Res.string.setting_description_pause_history_off
        ),
        checked = historyPaused,
        onCheckedChange = Preferences.PLAYBACK_HISTORY_PAUSED::update
    )

    SectionHeader(stringResource(Res.string.setting_header_lyrics))
    SettingsChoice(
        title = stringResource(Res.string.setting_title_lyrics_source),
        // The one asked while the stored one has no source here
        selected = (finder.source(lyricsSource) ?: finder.sources.first()).provider,
        options = finder.sources.map { it.provider },
        label = { stringResource(it.sourceRes) },
        onSelect = Preferences.LYRICS_SOURCE::update
    )
    SettingsChoice(
        title = stringResource(Res.string.setting_title_preferred_timing),
        selected = lyricsSync,
        options = LyricsSync.entries.reversed(),
        label = { stringResource(it.labelRes) },
        onSelect = Preferences.LYRICS_SYNC::update
    )
    SettingsSwitch(
        title = stringResource(Res.string.setting_title_always_fetch_lyrics),
        summary = stringResource(
            if (lyricsAlwaysLive)
                Res.string.setting_description_always_fetch_lyrics_on
            else
                Res.string.setting_description_always_fetch_lyrics_off
        ),
        checked = lyricsAlwaysLive,
        onCheckedChange = Preferences.LYRICS_ALWAYS_LIVE::update
    )
}

/**
 * The quality each source streams in on a network that isn't metered, what a TV is on. The
 * qualities of metered networks keep their values.
 */
@Composable
private fun NetworkPage(firstRow: Modifier) {
    val cookies by Secrets.YOUTUBE_COOKIES.collectAsStateWithLifecycle()
    val youTubeEnabled by Preferences.YOUTUBE_ACCOUNT_ENABLED.collectAsStateWithLifecycle()
    val serverEnabled by Preferences.OPEN_SUBSONIC_ENABLED.collectAsStateWithLifecycle()
    // YouTube keeps one for signed in and one for signed out
    val isSignedIn = youTubeEnabled && isYouTubeSession(cookies)
    val youTube = if (isSignedIn)
        Preferences.YOUTUBE_QUALITY_WIFI_PREMIUM
    else
        Preferences.YOUTUBE_QUALITY_WIFI
    val youTubeQuality by youTube.collectAsStateWithLifecycle()
    val serverQuality by Preferences.OPEN_SUBSONIC_QUALITY_WIFI.collectAsStateWithLifecycle()

    SectionHeader(
        androidx.compose.ui.res.stringResource(R.string.setting_header_streaming_quality)
    )
    SettingsChoice(
        title = stringResource(Res.string.source_ytm),
        selected = youTubeQuality,
        // Original is only asked for in the session
        options = if (isSignedIn)
            StreamQuality.entries
        else
            StreamQuality.entries - StreamQuality.ORIGINAL,
        label = { stringResource(it.labelRes) },
        onSelect = { youTube.update(it) },
        modifier = firstRow
    )
    // Means nothing while the server isn't used
    if (serverEnabled) SettingsChoice(
        title = openSubsonicName().asString(),
        selected = serverQuality,
        options = StreamQuality.entries,
        label = { stringResource(it.labelRes) },
        onSelect = Preferences.OPEN_SUBSONIC_QUALITY_WIFI::update
    )
}

@Composable
private fun radioSummary(radio: Boolean): String = androidx.compose.ui.res.stringResource(
    if (radio)
        R.string.setting_description_radio_from_selection_on
    else
        R.string.setting_description_radio_from_selection_off
)

/** The name over the rows of a page that belong together. The cursor skips it. */
@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp)
    )
}

// Thumbnail has no cover to take colors from on the TV, and the dynamic ones aren't offered
private val TV_THEME_MODES = listOf(
    ThemeMode.AUTOMATIC,
    ThemeMode.LIGHT,
    ThemeMode.DARK,
    ThemeMode.PITCH_BLACK,
)

/** The one of [TV_THEME_MODES] this looks like on the TV, [ThemeMode.THUMBNAIL] is the default. */
private val ThemeMode.onTv: ThemeMode
    get() = when (this) {
        ThemeMode.AUTOMATIC, ThemeMode.AUTOMATIC_DYNAMIC, ThemeMode.THUMBNAIL -> ThemeMode.AUTOMATIC
        ThemeMode.LIGHT, ThemeMode.LIGHT_DYNAMIC -> ThemeMode.LIGHT
        ThemeMode.DARK, ThemeMode.DARK_DYNAMIC -> ThemeMode.DARK
        ThemeMode.PITCH_BLACK -> ThemeMode.PITCH_BLACK
    }

private val ThemeMode.labelRes: StringResource
    get() = when (onTv) {
        ThemeMode.LIGHT -> Res.string.constant_theme_mode_light
        ThemeMode.DARK -> Res.string.constant_theme_mode_dark
        ThemeMode.PITCH_BLACK -> Res.string.constant_theme_mode_pitch_black
        else -> Res.string.constant_theme_mode_automatic
    }

private val ContrastLevel.labelRes: StringResource
    get() = when (this) {
        ContrastLevel.NORMAL -> Res.string.constant_contrast_level_normal
        ContrastLevel.MEDIUM -> Res.string.constant_contrast_level_medium
        ContrastLevel.HIGH -> Res.string.constant_contrast_level_high
    }

private val DefaultRepeat.labelRes: StringResource
    get() = when (this) {
        DefaultRepeat.OFF -> Res.string.constant_default_repeat_off
        DefaultRepeat.ALL -> Res.string.constant_default_repeat_all
        DefaultRepeat.ONE -> Res.string.constant_default_repeat_one
    }

private val PlaybackFailureAction.labelRes: StringResource
    get() = when (this) {
        PlaybackFailureAction.SKIP -> Res.string.constant_playback_failure_action_skip
        PlaybackFailureAction.RETRY_THEN_SKIP ->
            Res.string.constant_playback_failure_action_retry_then_skip

        PlaybackFailureAction.RETRY_THEN_STOP ->
            Res.string.constant_playback_failure_action_retry_then_stop

        PlaybackFailureAction.STOP -> Res.string.constant_playback_failure_action_stop
    }

private val LyricsSync.labelRes: StringResource
    get() = when (this) {
        LyricsSync.WORD -> Res.string.constant_lyrics_sync_word
        LyricsSync.LINE -> Res.string.constant_lyrics_sync_line
        LyricsSync.NONE -> Res.string.constant_lyrics_sync_none
    }

private val StreamQuality.labelRes: StringResource
    get() = when (this) {
        StreamQuality.LOW -> Res.string.constant_stream_quality_low
        StreamQuality.MEDIUM -> Res.string.constant_stream_quality_medium
        StreamQuality.HIGH -> Res.string.constant_stream_quality_high
        StreamQuality.ORIGINAL -> Res.string.constant_stream_quality_original
    }
