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

package me.knighthat.kreate3.ui.screen

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import me.knighthat.kreate3.BuildConfig
import me.knighthat.kreate3.R
import me.knighthat.kreate3.composeapp.resources.Res
import me.knighthat.kreate3.composeapp.resources.error_file_damaged
import me.knighthat.kreate3.composeapp.resources.error_file_unavailable
import me.knighthat.kreate3.composeapp.resources.error_unknown
import me.knighthat.kreate3.composeapp.resources.snackbar_couldnt_load_credentials
import me.knighthat.kreate3.composeapp.resources.snackbar_couldnt_load_global_settings
import me.knighthat.kreate3.composeapp.resources.snackbar_couldnt_load_settings
import me.knighthat.kreate3.composeapp.resources.snackbar_couldnt_save_credentials
import me.knighthat.kreate3.composeapp.resources.snackbar_couldnt_save_global_settings
import me.knighthat.kreate3.composeapp.resources.snackbar_couldnt_save_settings
import me.knighthat.kreate3.constant.PlaylistButton
import me.knighthat.kreate3.download.LegacyDownloads
import me.knighthat.kreate3.download.SongDownloads
import me.knighthat.kreate3.font.FontSlot
import me.knighthat.kreate3.model.Origin
import me.knighthat.kreate3.notification.Message
import me.knighthat.kreate3.notification.MessageDuration
import me.knighthat.kreate3.notification.Notifier
import me.knighthat.kreate3.playback.PlaybackController
import me.knighthat.kreate3.preferences.PreferenceFailure
import me.knighthat.kreate3.preferences.Preferences
import me.knighthat.kreate3.preferences.collectAsStateWithLifecycle
import me.knighthat.kreate3.ui.component.DeviceWarning
import me.knighthat.kreate3.ui.component.LocalIconOnly
import me.knighthat.kreate3.ui.component.LocalMessageHost
import me.knighthat.kreate3.ui.component.LocalNotifier
import me.knighthat.kreate3.ui.component.LocalPlaylistInitial
import me.knighthat.kreate3.ui.component.LocalSharedTransitionScope
import me.knighthat.kreate3.ui.component.LocalSongMenuHost
import me.knighthat.kreate3.ui.component.LocalSongStorage
import me.knighthat.kreate3.ui.component.MessageHost
import me.knighthat.kreate3.ui.component.MiniPlayer
import me.knighthat.kreate3.ui.component.PlaybackMiniPlayer
import me.knighthat.kreate3.ui.component.ShowMessages
import me.knighthat.kreate3.ui.component.SongMenuHost
import me.knighthat.kreate3.ui.component.SongMenuOverlay
import me.knighthat.kreate3.ui.component.TabNavigationItems
import me.knighthat.kreate3.ui.component.hasMiniPlayer
import me.knighthat.kreate3.ui.component.pictureFirst
import me.knighthat.kreate3.ui.component.rememberMiniPlayerSpace
import me.knighthat.kreate3.ui.component.screenTransform
import me.knighthat.kreate3.ui.component.tabNavigationColors
import me.knighthat.kreate3.ui.component.tabNavigationType
import me.knighthat.kreate3.ui.navigation.About
import me.knighthat.kreate3.ui.navigation.Account
import me.knighthat.kreate3.ui.navigation.AlbumDetails
import me.knighthat.kreate3.ui.navigation.AlbumStatistics
import me.knighthat.kreate3.ui.navigation.Albums
import me.knighthat.kreate3.ui.navigation.ArtistDetails
import me.knighthat.kreate3.ui.navigation.ArtistStatistics
import me.knighthat.kreate3.ui.navigation.Artists
import me.knighthat.kreate3.ui.navigation.BackupSettings
import me.knighthat.kreate3.ui.navigation.CreatePlaylist
import me.knighthat.kreate3.ui.navigation.DataSettings
import me.knighthat.kreate3.ui.navigation.DiscordSettings
import me.knighthat.kreate3.ui.navigation.Disliked
import me.knighthat.kreate3.ui.navigation.DownloadQueue
import me.knighthat.kreate3.ui.navigation.Downloaded
import me.knighthat.kreate3.ui.navigation.EditAlbum
import me.knighthat.kreate3.ui.navigation.EditArtist
import me.knighthat.kreate3.ui.navigation.EditOnlinePlaylist
import me.knighthat.kreate3.ui.navigation.EditPlaylist
import me.knighthat.kreate3.ui.navigation.EditSong
import me.knighthat.kreate3.ui.navigation.ExitConfirmation
import me.knighthat.kreate3.ui.navigation.FontPreview
import me.knighthat.kreate3.ui.navigation.GeneralSettings
import me.knighthat.kreate3.ui.navigation.History
import me.knighthat.kreate3.ui.navigation.JellyfinAlbum
import me.knighthat.kreate3.ui.navigation.JellyfinArtist
import me.knighthat.kreate3.ui.navigation.JellyfinSettings
import me.knighthat.kreate3.ui.navigation.JellyfinSignIn
import me.knighthat.kreate3.ui.navigation.LanguageSettings
import me.knighthat.kreate3.ui.navigation.LastFmSettings
import me.knighthat.kreate3.ui.navigation.LegacyDownloadsSelect
import me.knighthat.kreate3.ui.navigation.Liked
import me.knighthat.kreate3.ui.navigation.ListenBrainzSettings
import me.knighthat.kreate3.ui.navigation.LocalAlbum
import me.knighthat.kreate3.ui.navigation.LocalArtist
import me.knighthat.kreate3.ui.navigation.LocalNavigator
import me.knighthat.kreate3.ui.navigation.LocalPlaylist
import me.knighthat.kreate3.ui.navigation.Navigator
import me.knighthat.kreate3.ui.navigation.NetworkSettings
import me.knighthat.kreate3.ui.navigation.OpenSourceLicenses
import me.knighthat.kreate3.ui.navigation.OpenSubsonicAlbum
import me.knighthat.kreate3.ui.navigation.OpenSubsonicArtist
import me.knighthat.kreate3.ui.navigation.OpenSubsonicArtistSongs
import me.knighthat.kreate3.ui.navigation.JellyfinPlaylist
import me.knighthat.kreate3.ui.navigation.OpenSubsonicPlaylist
import me.knighthat.kreate3.ui.navigation.OpenSubsonicSettings
import me.knighthat.kreate3.ui.navigation.OpenSubsonicSignIn
import me.knighthat.kreate3.ui.navigation.PatreonSettings
import me.knighthat.kreate3.ui.navigation.PlatformEntries
import me.knighthat.kreate3.ui.navigation.PlayerSettings
import me.knighthat.kreate3.ui.navigation.Playlists
import me.knighthat.kreate3.ui.navigation.ProxyEditor
import me.knighthat.kreate3.ui.navigation.Route
import me.knighthat.kreate3.ui.navigation.Search
import me.knighthat.kreate3.ui.navigation.SearchResults
import me.knighthat.kreate3.ui.navigation.Settings
import me.knighthat.kreate3.ui.navigation.SongDetails
import me.knighthat.kreate3.ui.navigation.SongStatistics
import me.knighthat.kreate3.ui.navigation.Songs
import me.knighthat.kreate3.ui.navigation.Statistics
import me.knighthat.kreate3.ui.navigation.Tab
import me.knighthat.kreate3.ui.navigation.ThemePresets
import me.knighthat.kreate3.ui.navigation.ThemeSettings
import me.knighthat.kreate3.ui.navigation.UiSettings
import me.knighthat.kreate3.ui.navigation.VoiceSearchSettings
import me.knighthat.kreate3.ui.navigation.YouTubeAlbum
import me.knighthat.kreate3.ui.navigation.YouTubeArtist
import me.knighthat.kreate3.ui.navigation.YouTubeMore
import me.knighthat.kreate3.ui.navigation.YouTubePlaylist
import me.knighthat.kreate3.ui.navigation.YouTubeSettings
import me.knighthat.kreate3.ui.navigation.YouTubeSignIn
import me.knighthat.kreate3.ui.navigation.albumRoute
import me.knighthat.kreate3.ui.navigation.artistRoute
import me.knighthat.kreate3.ui.navigation.itemRoute
import me.knighthat.kreate3.ui.navigation.playlistRoute
import me.knighthat.kreate3.ui.navigation.rememberTopLevelBackStack
import me.knighthat.kreate3.ui.navigation.routeViewModel
import me.knighthat.kreate3.ui.navigation.youTubeMoreRoute
import me.knighthat.kreate3.ui.screen.account.AccountScreen
import me.knighthat.kreate3.ui.screen.account.DislikedScreen
import me.knighthat.kreate3.ui.screen.account.DownloadQueueScreen
import me.knighthat.kreate3.ui.screen.account.DownloadedScreen
import me.knighthat.kreate3.ui.screen.account.GroupStatisticsScreen
import me.knighthat.kreate3.ui.screen.account.HistoryScreen
import me.knighthat.kreate3.ui.screen.account.LegacyDownloadsDialog
import me.knighthat.kreate3.ui.screen.account.LegacyDownloadsScreen
import me.knighthat.kreate3.ui.screen.account.LikedScreen
import me.knighthat.kreate3.ui.screen.account.SongStatisticsScreen
import me.knighthat.kreate3.ui.screen.account.StatisticsScreen
import me.knighthat.kreate3.ui.screen.detail.EditAlbumScreen
import me.knighthat.kreate3.ui.screen.detail.EditArtistScreen
import me.knighthat.kreate3.ui.screen.detail.EditOnlinePlaylistScreen
import me.knighthat.kreate3.ui.screen.detail.EditPlaylistScreen
import me.knighthat.kreate3.ui.screen.detail.EditSongScreen
import me.knighthat.kreate3.ui.screen.detail.JellyfinAlbumDetailScreen
import me.knighthat.kreate3.ui.screen.detail.JellyfinArtistDetailScreen
import me.knighthat.kreate3.ui.screen.detail.LocalAlbumDetailScreen
import me.knighthat.kreate3.ui.screen.detail.LocalArtistDetailScreen
import me.knighthat.kreate3.ui.screen.detail.LocalPlaylistButtons
import me.knighthat.kreate3.ui.screen.detail.LocalPlaylistDetailScreen
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicAlbumDetailScreen
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicArtistDetailScreen
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicArtistSongsScreen
import me.knighthat.kreate3.ui.screen.detail.JellyfinPlaylistDetailScreen
import me.knighthat.kreate3.ui.screen.detail.OpenSubsonicPlaylistDetailScreen
import me.knighthat.kreate3.ui.screen.detail.YouTubeAlbumDetailScreen
import me.knighthat.kreate3.ui.screen.detail.YouTubeArtistDetailScreen
import me.knighthat.kreate3.ui.screen.detail.YouTubeMoreScreen
import me.knighthat.kreate3.ui.screen.detail.YouTubePlaylistDetailScreen
import me.knighthat.kreate3.ui.screen.details.AlbumDetailsScreen
import me.knighthat.kreate3.ui.screen.details.ArtistDetailsScreen
import me.knighthat.kreate3.ui.screen.details.SongDetailsScreen
import me.knighthat.kreate3.ui.screen.home.CreatePlaylistScreen
import me.knighthat.kreate3.ui.screen.home.HomeAlbumsScreen
import me.knighthat.kreate3.ui.screen.home.HomeArtistsScreen
import me.knighthat.kreate3.ui.screen.home.HomePlaylistsScreen
import me.knighthat.kreate3.ui.screen.home.HomeSongsScreen
import me.knighthat.kreate3.ui.screen.player.LocalPlayerSheet
import me.knighthat.kreate3.ui.screen.player.PictureInPictureView
import me.knighthat.kreate3.ui.screen.player.PlayerSheet
import me.knighthat.kreate3.ui.screen.player.PlayerSheetValue
import me.knighthat.kreate3.ui.screen.player.rememberPlayerSheetState
import me.knighthat.kreate3.ui.screen.recognition.ListenOverlay
import me.knighthat.kreate3.ui.screen.recognition.SongRecognitionDialog
import me.knighthat.kreate3.ui.screen.recognition.SongRecognitionViewModel
import me.knighthat.kreate3.ui.screen.recognition.rememberHoldToListen
import me.knighthat.kreate3.ui.screen.recognition.rememberListen
import me.knighthat.kreate3.ui.screen.search.SearchResultsScreen
import me.knighthat.kreate3.ui.screen.search.SearchScreen
import me.knighthat.kreate3.ui.screen.settings.ProxyEditorScreen
import me.knighthat.kreate3.ui.screen.settings.SettingsScreen
import me.knighthat.kreate3.ui.screen.settings.about.AboutScreen
import me.knighthat.kreate3.ui.screen.settings.about.OpenSourceLicensesScreen
import me.knighthat.kreate3.ui.screen.settings.backup.BackupSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.data.DataSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.general.GeneralSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.network.NetworkSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.network.discord.discordSettingsEntry
import me.knighthat.kreate3.ui.screen.settings.network.jellyfin.JellyfinSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.network.jellyfin.JellyfinSignInScreen
import me.knighthat.kreate3.ui.screen.settings.network.listenbrainz.ListenBrainzSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.OpenSubsonicSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.network.opensubsonic.OpenSubsonicSignInScreen
import me.knighthat.kreate3.ui.screen.settings.network.youtube.YouTubeSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.network.youtube.YouTubeSignInScreen
import me.knighthat.kreate3.ui.screen.settings.player.PlayerSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.player.VoiceSearchSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.ui.FontPreviewScreen
import me.knighthat.kreate3.ui.screen.settings.ui.LanguageSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.ui.ThemePresetsScreen
import me.knighthat.kreate3.ui.screen.settings.ui.ThemeSettingsScreen
import me.knighthat.kreate3.ui.screen.settings.ui.UiSettingsScreen
import me.knighthat.kreate3.ui.screen.update.UpdateDialogs
import me.knighthat.kreate3.ui.theme.KreateTheme
import me.knighthat.kreate3.ui.theme.LocalLyricsFont
import me.knighthat.kreate3.ui.theme.fontFamilyOf
import me.knighthat.kreate3.ui.theme.rememberInstalledFont
import me.knighthat.kreate3.ui.theme.rememberInterFontFamily
import me.knighthat.kreate3.ui.theme.rememberThumbnailSeed
import me.knighthat.kreate3.update.AppUpdater
import org.jetbrains.compose.resources.getString
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import androidx.lifecycle.compose.collectAsStateWithLifecycle as collectFlowAsState

/**
 * Whether the screen gets the [MiniPlayer] at the bottom of the window while something plays.
 * Settings pages don't, they aren't about the music, nor does Search, whose source chips are
 * where it would be. Search results and the new playlist screen place it above their own bars.
 */
private val Route.hasMiniPlayer: Boolean
    get() = when (this) {
        Settings, GeneralSettings, DataSettings, PlayerSettings, VoiceSearchSettings, UiSettings, ThemeSettings, ThemePresets,
        LanguageSettings, NetworkSettings, YouTubeSettings,
        OpenSubsonicSettings, OpenSubsonicSignIn, JellyfinSettings, JellyfinSignIn, DiscordSettings, ListenBrainzSettings,
        LastFmSettings, PatreonSettings, BackupSettings, About, OpenSourceLicenses, YouTubeSignIn,
        Search -> false

        is SearchResults, is ProxyEditor, is FontPreview, is CreatePlaylist -> false
        else -> true
    }

/**
 * Whether the app's scaffold shows the [Notifier]'s messages over the screen. Search, its
 * results, the new playlist screen and Backup (its tabs in the patreon build) show them above their
 * own bottom bar, see [MessageHost].
 */
private val Route.showsMessages: Boolean
    get() = this != Search && this !is SearchResults && this !is CreatePlaylist && this != BackupSettings

/**
 * @param openPlayer whether the full player was asked to open, like by a tap on the media
 * notification, unless [Preferences.NOTIFICATION_OPENS_PLAYER] is off; [onPlayerOpened] is called
 * once it is open or the request is dropped
 * @param openRoute a screen asked for from outside the app, like by a link; [onRouteOpened] is
 * called once it is on top
 */
@Composable
fun KreateApp(
    openPlayer: Boolean = false,
    onPlayerOpened: () -> Unit = {},
    openRoute: Route? = null,
    onRouteOpened: () -> Unit = {},
) {
    val themeMode by Preferences.THEME_MODE.collectAsStateWithLifecycle()
    val contrastLevel by Preferences.CONTRAST_LEVEL.collectAsStateWithLifecycle()
    val themePreset by Preferences.THEME_PRESET.collectAsStateWithLifecycle()
    val presetBrightness by Preferences.THEME_PRESET_BRIGHTNESS.collectAsStateWithLifecycle()
    val iconOnly by Preferences.ICON_ONLY.collectAsStateWithLifecycle()
    val playlistInitial by Preferences.PLAYLIST_INITIAL.collectAsStateWithLifecycle()
    val firstButton by Preferences.PLAYLIST_FIRST_BUTTON.collectAsStateWithLifecycle()
    val secondButton by Preferences.PLAYLIST_SECOND_BUTTON.collectAsStateWithLifecycle()
    val songStorage by koinInject<SongDownloads>().songs.collectFlowAsState()
    val appFont = rememberInstalledFont(FontSlot.APP)
    val lyricsFont = rememberInstalledFont(FontSlot.LYRICS)
    val interFontFamily = rememberInterFontFamily()
    val appFontFamily = remember(appFont, interFontFamily) {
        appFont?.let { fontFamilyOf(it.file) } ?: interFontFamily
    }
    val lyricsFontFamily = remember(lyricsFont) { lyricsFont?.let { fontFamilyOf(it.file) } }

    val topLevel = rememberTopLevelBackStack()
    val playback = koinInject<PlaybackController>()
    val playing by playback.state.collectFlowAsState()
    // The theme screen previews the thumbnail modes' colors, so it needs the seed in any mode
    val seed = rememberThumbnailSeed(
        item = playing.current,
        enabled = themeMode.isThumbnail || topLevel.backStack.lastOrNull() == ThemeSettings,
    )

    val notifier = koinInject<Notifier>()
    // Screens only this build has, see PlatformEntries
    val koin = getKoin()
    val platformEntries = remember(koin) { koin.getAll<PlatformEntries>() }
    val messages = remember { SnackbarHostState() }
    ShowMessages(notifier, messages)
    ShowPreferenceFailures(notifier)

    // Songs the old app had downloaded, offered once after importing it
    val legacyDownloads = koinInject<LegacyDownloads>()
    LaunchedEffect(legacyDownloads) { legacyDownloads.load() }
    val offered by legacyDownloads.pending.collectFlowAsState()

    // A build that updates itself checks each time the app comes on screen, see AppUpdater
    val updater = remember(koin) { koin.getOrNull<AppUpdater>() }
    if (updater != null)
        LifecycleStartEffect(updater) {
            updater.checkOnOpen()
            onStopOrDispose {}
        }

    val playerSheet = rememberPlayerSheetState()
    val miniPlayer = rememberMiniPlayerSpace()
    LaunchedEffect(openPlayer) {
        if (!openPlayer) return@LaunchedEffect
        Preferences.awaitLoaded()
        if (!Preferences.NOTIFICATION_OPENS_PLAYER.value) {
            onPlayerOpened()
            return@LaunchedEffect
        }
        // On a cold start the queue and the player's size come after the request
        snapshotFlow {
            val anchors = playerSheet.draggable.anchors
            playing.hasMiniPlayer && !anchors.positionOf(PlayerSheetValue.COLLAPSED).isNaN()
        }.first { it }
        playerSheet.expand()
        onPlayerOpened()
    }
    LaunchedEffect(openRoute) {
        openRoute ?: return@LaunchedEffect
        // The player may be open over the screens
        if (playerSheet.isExpanded) playerSheet.collapse()
        topLevel.push(openRoute)
        onRouteOpened()
    }
    val currentRoute = topLevel.backStack.lastOrNull() as? Route
    // Only the tabs have the bar or rail, other screens have the mini player alone once something plays
    val hasTabBar = currentRoute?.let(Tab::of) != null
    val tabNavigation = tabNavigationType()
    val tabBarAtBottom = hasTabBar && tabNavigation == NavigationSuiteType.NavigationBar
    val hasBottomBar =
        tabBarAtBottom || (currentRoute?.hasMiniPlayer == true && playing.hasMiniPlayer)
    val navigator = remember(topLevel, currentRoute) { Navigator(currentRoute, topLevel::push) }
    val songMenu = remember { SongMenuHost() }
    // Holding the Songs tab names the song playing nearby, the foss build only says it can't
    val recognition =
        if (BuildConfig.NON_FREE_NET) koinViewModel<SongRecognitionViewModel>() else null
    val holdSongs = if (recognition != null) {
        rememberHoldToListen(rememberListen(recognition), recognition::stop)
    } else {
        val resources = LocalResources.current
        rememberHoldToListen(
            onStart = {
                notifier.post(
                    resources.getString(
                        R.string.status_not_available_in,
                        BuildConfig.FLAVOR.uppercase()
                    )
                )
            },
            onStop = {},
        )
    }

    KreateTheme(
        themeMode = themeMode,
        contrastLevel = contrastLevel,
        colorSeed = seed,
        fontFamily = appFontFamily,
        preset = themePreset,
        brightness = presetBrightness,
    ) {
        if (offered.isNotEmpty() && currentRoute != LegacyDownloadsSelect)
            LegacyDownloadsDialog(
                count = offered.size,
                onDownloadAll = legacyDownloads::downloadAll,
                onSelect = { topLevel.push(LegacyDownloadsSelect) },
                onSkip = legacyDownloads::dismiss,
            )
        CompositionLocalProvider(
            LocalPlayerSheet provides playerSheet,
            LocalIconOnly provides iconOnly,
            LocalPlaylistInitial provides playlistInitial,
            // The settings keep them apart, a backup could bring two of a kind
            LocalPlaylistButtons provides (firstButton to
                    if (secondButton != firstButton)
                        secondButton
                    else
                        PlaylistButton.entries.first { it != firstButton }),
            LocalSongStorage provides songStorage,
            LocalNotifier provides notifier,
            LocalLyricsFont provides lyricsFontFamily,
            LocalMessageHost provides messages,
            LocalNavigator provides navigator,
            LocalSongMenuHost provides songMenu,
        ) {
            // Inside, for the notifier of the links they open
            DeviceWarning()
            updater?.let {
                val scope = rememberCoroutineScope()
                UpdateDialogs(it, notifier) { route ->
                    // The player may be open over the screens
                    if (playerSheet.isExpanded) scope.launch { playerSheet.collapse() }
                    navigator.open(route)
                }
            }
            recognition?.let {
                SongRecognitionDialog(it) { query ->
                    topLevel.push(SearchResults(query, Origin.YOUTUBE, Tab.SONGS))
                }
            }
            Box(Modifier.fillMaxSize()) {
                // The tabs' buttons: a bar under the mini player, or a rail along the start in a
                // wide window, see tabNavigationType
                NavigationSuiteScaffold(
                    navigationItems = {
                        TabNavigationItems(
                            selected = topLevel.currentTab,
                            onSelect = topLevel::switchTab,
                            type = tabNavigation,
                            itemModifier = { if (it == Tab.SONGS) holdSongs else Modifier },
                            heldTab = Tab.SONGS,
                            iconOverlay = {
                                if (it == Tab.SONGS) recognition?.let { r -> ListenOverlay(r) }
                            },
                        )
                    },
                    navigationSuiteType =
                        if (hasTabBar) tabNavigation else NavigationSuiteType.None,
                    navigationSuiteColors = tabNavigationColors(),
                ) {
                    Scaffold(
                        bottomBar = {
                            when {
                                // On top of the tabs' bar, which keeps clear of the system's
                                tabBarAtBottom ->
                                    PlaybackMiniPlayer(miniPlayer, controller = playback)

                                // Other screens, and the tabs beside the rail, cover the whole window
                                // until something plays
                                hasBottomBar -> Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    // Without the bar, the mini player stays clear of the system's
                                    Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                                        PlaybackMiniPlayer(miniPlayer, controller = playback)
                                    }
                                }
                            }
                        },
                        snackbarHost = {
                            val route = topLevel.backStack.lastOrNull() as? Route
                            if (route?.showsMessages != false) MessageHost()
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) { barPadding ->
                        // Before the screens, so their own handling of going back comes first
                        ExitConfirmation(
                            atBottom = topLevel.backStack.size == 1,
                            snackbar = messages
                        )
                        // Pictures move from a screen to the one it opens, like an artist's to their page
                        SharedTransitionLayout {
                            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                                NavDisplay(
                                    backStack = topLevel.backStack,
                                    onBack = topLevel::pop,
                                    // As long as the pictures they share take to move
                                    transitionSpec = { screenTransform() },
                                    popTransitionSpec = { screenTransform() },
                                    // A swipe back too, following the finger
                                    predictivePopTransitionSpec = { screenTransform() },
                                    entryDecorators = listOf(
                                        rememberSaveableStateHolderNavEntryDecorator(),
                                        rememberViewModelStoreNavEntryDecorator(),
                                    ),
                                    entryProvider = entryProvider {
                                        // The bar already keeps clear of the system's, the screens don't again.
                                        // The mini player isn't kept clear of from outside, the lists end with
                                        // room for it instead, see MiniPlayerSpace
                                        val barBottom =
                                            PaddingValues(bottom = barPadding.calculateBottomPadding())
                                        val paddingModifier = Modifier
                                            .padding(miniPlayer.outside(barBottom))
                                            .consumeWindowInsets(barBottom)
                                        val contentPadding = miniPlayer.inside
                                        // Pages that keep clear of the system's bar themselves, their colors
                                        // reach under it while no bar of the app is there
                                        val edgeModifier =
                                            if (hasBottomBar) paddingModifier else Modifier

                                        entry<Songs> {
                                            HomeSongsScreen(
                                                { topLevel.push(Search) },
                                                { topLevel.push(Account) },
                                                { topLevel.push(Settings) },
                                                recognition?.let { it::open },
                                                paddingModifier,
                                                contentPadding,
                                            )
                                        }
                                        entry<Albums> {
                                            HomeAlbumsScreen(
                                                { topLevel.push(albumRoute(it)) },
                                                { topLevel.push(Search) },
                                                { topLevel.push(Account) },
                                                { topLevel.push(Settings) },
                                                paddingModifier,
                                                contentPadding,
                                            )
                                        }
                                        entry<Artists> {
                                            HomeArtistsScreen(
                                                { topLevel.push(artistRoute(it)) },
                                                { topLevel.push(Search) },
                                                { topLevel.push(Account) },
                                                { topLevel.push(Settings) },
                                                paddingModifier,
                                                contentPadding,
                                            )
                                        }
                                        entry<Playlists> {
                                            HomePlaylistsScreen(
                                                { topLevel.push(playlistRoute(it)) },
                                                { topLevel.push(CreatePlaylist()) },
                                                { topLevel.push(Search) },
                                                { topLevel.push(Account) },
                                                { topLevel.push(Settings) },
                                                paddingModifier,
                                                contentPadding,
                                            )
                                        }

                                        entry<CreatePlaylist> {
                                            CreatePlaylistScreen(
                                                origin = it.songOrigin,
                                                songId = it.songId,
                                                onBack = topLevel::pop,
                                            )
                                        }

                                        entry<Search> {
                                            SearchScreen(
                                                onBack = topLevel::pop,
                                                onOpenAlbum = { topLevel.push(albumRoute(it)) },
                                                onOpenArtist = { topLevel.push(artistRoute(it)) },
                                                onOpenPlaylist = { topLevel.push(playlistRoute(it)) },
                                                onSearch = { query, origin ->
                                                    topLevel.push(
                                                        SearchResults(query, origin, Tab.SONGS)
                                                    )
                                                },
                                            )
                                        }
                                        entry<SearchResults> {
                                            SearchResultsScreen(
                                                initialTab = it.tab,
                                                onBack = topLevel::pop,
                                                onOpenAlbum = { item ->
                                                    topLevel.push(
                                                        albumRoute(
                                                            item
                                                        )
                                                    )
                                                },
                                                onOpenArtist = { item ->
                                                    topLevel.push(
                                                        artistRoute(
                                                            item
                                                        )
                                                    )
                                                },
                                                onOpenPlaylist = { item ->
                                                    topLevel.push(
                                                        playlistRoute(
                                                            item
                                                        )
                                                    )
                                                },
                                                viewModel = routeViewModel(it),
                                            )
                                        }

                                        entry<Account> {
                                            AccountScreen(
                                                onBack = topLevel::pop,
                                                onOpen = topLevel::push,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }
                                        entry<History> {
                                            HistoryScreen(
                                                topLevel::pop,
                                                paddingModifier,
                                                contentPadding
                                            )
                                        }
                                        entry<Statistics> {
                                            StatisticsScreen(
                                                onBack = topLevel::pop,
                                                onOpenSong = { id -> topLevel.push(SongStatistics(id)) },
                                                onOpenAlbum = { topLevel.push(AlbumStatistics(it.mediaId)) },
                                                onOpenArtist = { topLevel.push(ArtistStatistics(it.mediaId)) },
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }
                                        entry<AlbumStatistics> {
                                            GroupStatisticsScreen(
                                                onBack = topLevel::pop,
                                                onOpenSong = { id -> topLevel.push(SongStatistics(id)) },
                                                onOpenPage = { item -> topLevel.push(albumRoute(item)) },
                                                viewModel = routeViewModel(it),
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }
                                        entry<ArtistStatistics> {
                                            GroupStatisticsScreen(
                                                onBack = topLevel::pop,
                                                onOpenSong = { id -> topLevel.push(SongStatistics(id)) },
                                                onOpenPage = { item ->
                                                    topLevel.push(
                                                        artistRoute(
                                                            item
                                                        )
                                                    )
                                                },
                                                viewModel = routeViewModel(it),
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }
                                        entry<SongStatistics> {
                                            SongStatisticsScreen(
                                                onBack = topLevel::pop,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<SongDetails> {
                                            SongDetailsScreen(
                                                onBack = topLevel::pop,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<AlbumDetails> {
                                            AlbumDetailsScreen(
                                                onBack = topLevel::pop,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<ArtistDetails> {
                                            ArtistDetailsScreen(
                                                onBack = topLevel::pop,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<Liked> {
                                            LikedScreen(
                                                onBack = topLevel::pop,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }
                                        entry<Disliked> {
                                            DislikedScreen(
                                                onBack = topLevel::pop,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }
                                        entry<Downloaded> {
                                            DownloadedScreen(
                                                onBack = topLevel::pop,
                                                onOpenQueue = { topLevel.push(DownloadQueue) },
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }
                                        entry<LegacyDownloadsSelect> {
                                            LegacyDownloadsScreen(
                                                onBack = topLevel::pop,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }
                                        entry<DownloadQueue> {
                                            DownloadQueueScreen(
                                                onBack = topLevel::pop,
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                            )
                                        }

                                        entry<Settings> {
                                            SettingsScreen(
                                                onBack = topLevel::pop,
                                                onOpen = topLevel::push,
                                            )
                                        }
                                        entry<GeneralSettings> { GeneralSettingsScreen(topLevel::pop) }
                                        entry<DataSettings> { DataSettingsScreen(topLevel::pop) }
                                        entry<PlayerSettings> {
                                            PlayerSettingsScreen(
                                                onBack = topLevel::pop,
                                                onOpenVoiceSearch = {
                                                    topLevel.push(
                                                        VoiceSearchSettings
                                                    )
                                                },
                                            )
                                        }
                                        entry<VoiceSearchSettings> {
                                            VoiceSearchSettingsScreen(
                                                topLevel::pop
                                            )
                                        }
                                        entry<UiSettings> {
                                            UiSettingsScreen(
                                                onBack = topLevel::pop,
                                                onOpenTheme = {
                                                    topLevel.push(ThemeSettings)
                                                },
                                                onOpenThemePresets = {
                                                    topLevel.push(ThemePresets)
                                                },
                                                onOpenLanguages = {
                                                    topLevel.push(
                                                        LanguageSettings
                                                    )
                                                },
                                            )
                                        }
                                        entry<ThemeSettings> {
                                            ThemeSettingsScreen(topLevel::pop)
                                        }
                                        entry<ThemePresets> {
                                            ThemePresetsScreen(topLevel::pop)
                                        }
                                        entry<LanguageSettings> {
                                            LanguageSettingsScreen(
                                                topLevel::pop
                                            )
                                        }
                                        entry<FontPreview> {
                                            FontPreviewScreen(
                                                it.key,
                                                topLevel::pop
                                            )
                                        }
                                        entry<NetworkSettings> {
                                            NetworkSettingsScreen(
                                                onBack = topLevel::pop,
                                                onOpen = topLevel::push,
                                            )
                                        }
                                        entry<YouTubeSettings> {
                                            YouTubeSettingsScreen(
                                                onBack = topLevel::pop,
                                                onSignIn = { topLevel.push(YouTubeSignIn) },
                                            )
                                        }
                                        entry<OpenSubsonicSettings> {
                                            OpenSubsonicSettingsScreen(
                                                onBack = topLevel::pop,
                                                onSignIn = { topLevel.push(OpenSubsonicSignIn) },
                                            )
                                        }
                                        entry<OpenSubsonicSignIn> {
                                            OpenSubsonicSignInScreen(
                                                topLevel::pop
                                            )
                                        }
                                        entry<JellyfinSettings> {
                                            JellyfinSettingsScreen(
                                                onBack = topLevel::pop,
                                                onSignIn = { topLevel.push(JellyfinSignIn) },
                                            )
                                        }
                                        entry<JellyfinSignIn> {
                                            JellyfinSignInScreen(topLevel::pop)
                                        }
                                        discordSettingsEntry(topLevel::pop)
                                        entry<ListenBrainzSettings> {
                                            ListenBrainzSettingsScreen(topLevel::pop)
                                        }
                                        platformEntries.forEach { with(it) { add(topLevel::pop) } }
                                        entry<ProxyEditor> {
                                            ProxyEditorScreen(
                                                it.key,
                                                topLevel::pop
                                            )
                                        }
                                        entry<BackupSettings> { BackupSettingsScreen(topLevel::pop) }
                                        entry<About> {
                                            AboutScreen(
                                                onBack = topLevel::pop,
                                                onOpenLicenses = { topLevel.push(OpenSourceLicenses) },
                                            )
                                        }
                                        entry<OpenSourceLicenses> {
                                            OpenSourceLicensesScreen(
                                                topLevel::pop
                                            )
                                        }
                                        entry<YouTubeSignIn> {
                                            YouTubeSignInScreen(
                                                onBack = topLevel::pop,
                                                onSignedIn = topLevel::pop,
                                            )
                                        }

                                        entry<LocalAlbum>(metadata = pictureFirst()) {
                                            LocalAlbumDetailScreen(
                                                onBack = topLevel::pop,
                                                onOpenArtist = topLevel::push,
                                                onOpenStatistics = {
                                                    topLevel.push(
                                                        AlbumStatistics(
                                                            it.id
                                                        )
                                                    )
                                                },
                                                onEdit = {
                                                    topLevel.push(
                                                        EditAlbum(
                                                            it.id,
                                                            Origin.LOCAL
                                                        )
                                                    )
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<LocalArtist>(metadata = pictureFirst()) {
                                            LocalArtistDetailScreen(
                                                onBack = topLevel::pop,
                                                onOpenAlbum = { item ->
                                                    topLevel.push(
                                                        albumRoute(
                                                            item
                                                        )
                                                    )
                                                },
                                                onOpenDetails = { name ->
                                                    topLevel.push(
                                                        ArtistDetails(
                                                            name
                                                        )
                                                    )
                                                },
                                                onOpenStatistics = {
                                                    topLevel.push(
                                                        ArtistStatistics(
                                                            it.id
                                                        )
                                                    )
                                                },
                                                onEdit = {
                                                    topLevel.push(
                                                        EditArtist(
                                                            it.id,
                                                            Origin.LOCAL
                                                        )
                                                    )
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<LocalPlaylist>(metadata = pictureFirst()) {
                                            LocalPlaylistDetailScreen(
                                                onBack = topLevel::pop,
                                                onEdit = { topLevel.push(EditPlaylist(it.id)) },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }

                                        entry<EditSong> {
                                            EditSongScreen(
                                                onBack = topLevel::pop,
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<EditAlbum> {
                                            EditAlbumScreen(
                                                onBack = topLevel::pop,
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<EditArtist> {
                                            EditArtistScreen(
                                                onBack = topLevel::pop,
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<EditOnlinePlaylist> {
                                            EditOnlinePlaylistScreen(
                                                onBack = topLevel::pop,
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<EditPlaylist> {
                                            EditPlaylistScreen(
                                                onBack = topLevel::pop,
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }

                                        // Items of external sources are fetched live and never stored
                                        entry<OpenSubsonicAlbum>(metadata = pictureFirst()) {
                                            OpenSubsonicAlbumDetailScreen(
                                                onBack = topLevel::pop,
                                                onOpenArtist = topLevel::push,
                                                onOpenStatistics = {
                                                    topLevel.push(
                                                        AlbumStatistics(
                                                            it.id
                                                        )
                                                    )
                                                },
                                                onEdit = {
                                                    topLevel.push(
                                                        EditAlbum(
                                                            it.id,
                                                            Origin.OPEN_SUBSONIC
                                                        )
                                                    )
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<JellyfinAlbum>(metadata = pictureFirst()) {
                                            JellyfinAlbumDetailScreen(
                                                onBack = topLevel::pop,
                                                onOpenStatistics = {
                                                    topLevel.push(AlbumStatistics(it.id))
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<JellyfinArtist>(metadata = pictureFirst()) {
                                            JellyfinArtistDetailScreen(
                                                onBack = topLevel::pop,
                                                onOpenAlbum = { item ->
                                                    topLevel.push(albumRoute(item))
                                                },
                                                onOpenDetails = { name ->
                                                    topLevel.push(ArtistDetails(name))
                                                },
                                                onOpenStatistics = {
                                                    topLevel.push(ArtistStatistics(it.id))
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<OpenSubsonicArtist>(metadata = pictureFirst()) {
                                            OpenSubsonicArtistDetailScreen(
                                                onBack = topLevel::pop,
                                                onOpenAlbum = { item ->
                                                    topLevel.push(
                                                        albumRoute(
                                                            item
                                                        )
                                                    )
                                                },
                                                onOpenSongs = { name, picture ->
                                                    topLevel.push(
                                                        OpenSubsonicArtistSongs(
                                                            it.id,
                                                            name,
                                                            picture
                                                        )
                                                    )
                                                },
                                                onOpenDetails = { name ->
                                                    topLevel.push(
                                                        ArtistDetails(
                                                            name
                                                        )
                                                    )
                                                },
                                                onOpenStatistics = {
                                                    topLevel.push(
                                                        ArtistStatistics(
                                                            it.id
                                                        )
                                                    )
                                                },
                                                onEdit = {
                                                    topLevel.push(
                                                        EditArtist(
                                                            it.id,
                                                            Origin.OPEN_SUBSONIC
                                                        )
                                                    )
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<OpenSubsonicArtistSongs> {
                                            OpenSubsonicArtistSongsScreen(
                                                topLevel::pop,
                                                edgeModifier,
                                                contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<OpenSubsonicPlaylist>(metadata = pictureFirst()) {
                                            OpenSubsonicPlaylistDetailScreen(
                                                onBack = topLevel::pop,
                                                onEdit = {
                                                    topLevel.push(
                                                        EditOnlinePlaylist(
                                                            it.id,
                                                            Origin.OPEN_SUBSONIC
                                                        )
                                                    )
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<JellyfinPlaylist>(metadata = pictureFirst()) {
                                            JellyfinPlaylistDetailScreen(
                                                onBack = topLevel::pop,
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<YouTubeAlbum>(metadata = pictureFirst()) {
                                            YouTubeAlbumDetailScreen(
                                                onBack = topLevel::pop,
                                                onOpen = { tab, item ->
                                                    itemRoute(tab, item)?.let(topLevel::push)
                                                },
                                                onSeeMore = { title, more ->
                                                    topLevel.push(
                                                        youTubeMoreRoute(
                                                            title,
                                                            more
                                                        )
                                                    )
                                                },
                                                onOpenArtist = topLevel::push,
                                                onOpenStatistics = {
                                                    topLevel.push(
                                                        AlbumStatistics(
                                                            it.id
                                                        )
                                                    )
                                                },
                                                onEdit = {
                                                    topLevel.push(
                                                        EditAlbum(
                                                            it.id,
                                                            Origin.YOUTUBE
                                                        )
                                                    )
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<YouTubeArtist>(metadata = pictureFirst()) {
                                            YouTubeArtistDetailScreen(
                                                onBack = topLevel::pop,
                                                onOpen = { tab, item ->
                                                    itemRoute(tab, item)?.let(topLevel::push)
                                                },
                                                onSeeMore = { title, more ->
                                                    topLevel.push(
                                                        youTubeMoreRoute(
                                                            title,
                                                            more
                                                        )
                                                    )
                                                },
                                                onOpenPlaylist = { id ->
                                                    topLevel.push(
                                                        YouTubePlaylist(
                                                            id
                                                        )
                                                    )
                                                },
                                                onOpenDetails = { name ->
                                                    topLevel.push(
                                                        ArtistDetails(
                                                            name
                                                        )
                                                    )
                                                },
                                                onOpenStatistics = {
                                                    topLevel.push(
                                                        ArtistStatistics(
                                                            it.id
                                                        )
                                                    )
                                                },
                                                onEdit = {
                                                    topLevel.push(
                                                        EditArtist(
                                                            it.id,
                                                            Origin.YOUTUBE
                                                        )
                                                    )
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<YouTubeMore> {
                                            YouTubeMoreScreen(
                                                onBack = topLevel::pop,
                                                onOpen = { tab, item ->
                                                    itemRoute(tab, item)?.let(topLevel::push)
                                                },
                                                modifier = paddingModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                        entry<YouTubePlaylist>(metadata = pictureFirst()) {
                                            YouTubePlaylistDetailScreen(
                                                onBack = topLevel::pop,
                                                onEdit = {
                                                    topLevel.push(
                                                        EditOnlinePlaylist(
                                                            it.id,
                                                            Origin.YOUTUBE
                                                        )
                                                    )
                                                },
                                                modifier = edgeModifier,
                                                contentPadding = contentPadding,
                                                viewModel = routeViewModel(it),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                // Last, so it covers everything and handles going back first
                PlayerSheet(playerSheet, controller = playback)
                SongMenuOverlay(songMenu)
                // Over everything while the picture-in-picture window is open, the app stays
                // composed under it so the window opens back on the same screen
                PictureInPictureView(
                    pip = koinInject(),
                    item = playing.current,
                    isPlaying = playing.isPlaying,
                    controller = playback,
                )
            }
        }
    }
}

/**
 * Tells the user about settings that couldn't be loaded or saved, see [Preferences.failures].
 * Like [ShowMessages] it listens only while the app is on screen, failures meanwhile wait.
 */
@Composable
private fun ShowPreferenceFailures(notifier: Notifier) {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    if (!state.isAtLeast(Lifecycle.State.STARTED)) return

    LaunchedEffect(notifier) {
        // Failures stay queued until a screen shows them, a post before that is dropped
        notifier.awaitScreen()
        Preferences.failures.collect { failure ->
            val reason = getString(
                when (failure.reason) {
                    PreferenceFailure.Reason.STORAGE -> Res.string.error_file_unavailable
                    PreferenceFailure.Reason.DAMAGED -> Res.string.error_file_damaged
                    PreferenceFailure.Reason.UNKNOWN -> Res.string.error_unknown
                }
            )
            val message = when (failure.store) {
                PreferenceFailure.Store.SETTINGS ->
                    if (failure.saving)
                        Res.string.snackbar_couldnt_save_settings
                    else
                        Res.string.snackbar_couldnt_load_settings

                PreferenceFailure.Store.SECRETS ->
                    if (failure.saving)
                        Res.string.snackbar_couldnt_save_credentials
                    else
                        Res.string.snackbar_couldnt_load_credentials

                PreferenceFailure.Store.GLOBAL ->
                    if (failure.saving)
                        Res.string.snackbar_couldnt_save_global_settings
                    else
                        Res.string.snackbar_couldnt_load_global_settings
            }
            val text = getString(message, reason)
            notifier.post(Message(text, MessageDuration.LONG, dismissable = true))
        }
    }
}
