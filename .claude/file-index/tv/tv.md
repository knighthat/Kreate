# :tv

KreateTV, the Android TV app (`me.knighthat.kreate3.tv`). Dark window and splash whatever the
system's mode, a TV is watched in the dark. Top bar, library navigation, search box, account cards,
settings, playback and the player screen are built.

- `KreateApplication.kt` — starts Koin: the global `CoroutineScope`, `AppDirectories`, a `Notifier`
  without system notifications, `preferencesModule`, `networkModule`, an `OpenSubsonicProvider`
  (sign in and certificate trust only), a `YouTubeProvider` (PO tokens from `webPoTokens`) and
  `Providers` of those two (no device songs). Playback: `playbackCoreModule(PlaybackService)`,
  `SongCaches.streamingOnly` (nothing kept), `SongStore`, `lyricsModule` +
  `YouTubeLyricsSource`. It is also Coil's
  `SingletonImageLoader.Factory`: `SourceNetworkClient`, 15% memory
  cache,
  128 MB disk cache in `cacheDir/image_cache`, `OpenSubsonicCoverFetcher` before the network
  fetcher. The library: `DatabasePlatform` + `databaseModule` (TV's own database),
  `ProfileUserSync` as `ActiveUser`, `OpenSubsonicLibrary`/`YouTubeLibrary`, the
  `YouTubeAccountStore` and the phone's `YouTubeAccountViewModel` (the settings' account row), and
  what the home
  view models need: `KeptSongs.None`, a `CollectionSongs` giving no songs (only the phone's config
  sheet asks),
  `PlaylistImporter` with a silent `PlaylistImportNotifier`, `CreatedPlaylists`, the four
  `Home*ViewModel`s (`viewModelOf`); for the detail pages `DeviceReactions`, `CoverFiles`,
  `PickedCovers` and the nine Local/OpenSubsonic/YouTube album, artist and playlist view models;
  the phone's `SearchViewModel` and `SearchResultsViewModel`.
  Not the phone's `providerModule` (device songs, PO tokens).
- `playback/PlaybackService.kt` — `MediaSessionService` on the phone's `KreatePlayer` and
  `SessionListeners` (loudness, recovery, history, saved queue, queue extender, played songs);
  the app's own controller gets `PlayNextCommand` and `SetContinuationCommand`, items queue with
  `withSongUri` (no `ArtworkProvider`). No Auto library, voice, sleep timer, downloads or playback
  resumption; closing the app (task removed) pauses and stops it. Its session's saved queue is
  only restored while `TV_BACKGROUND_PLAYBACK` is on (`SessionListeners`' `restoresQueue`), else
  deleted at start.
- `KreateActivity.kt` — the only activity (leanback launcher). Shows `SplashScreen` from the first
  frame until `Preferences.awaitLoaded()`, then `KreateApp`. No `core-splashscreen`: the system
  splash didn't show on the TV, and holding the first frame with it left a transparent window.
  Without `TV_BACKGROUND_PLAYBACK` it stops the music and empties the queue on `onUserLeaveHint`
  (Home, another app;
  not `onStop`, the screen saver stops it too) and when finishing.
- `ui/screen/KreateApp.kt` — `KreateTheme` (always the Dark theme, contrast from `Preferences`), the
  top bar
  and a navigation3 `NavDisplay` over a plain back stack that starts at `Home`; a top tab replaces
  the
  stack's one entry. `Settings` and the screens it opens are pushed on top of the tab's, full screen
  without the top bar (only a tab's screen has it); Back pops them. Detail pages (`Detail`) are
  pushed the same way. Entries have the saveable
  state and view model store decorators. Holds the discover state so it survives a detail page.
- `ui/navigation/Route.kt` — `Route`: `Home`, `Search`, `SearchResults(query, origin)` (part of
  the search tab, the top bar shows over it), `Account`, `Settings`,
  `YouTubeSignIn`, `OpenSubsonicSignIn` and `JellyfinSignIn` opened from it, `Player`, and `Detail(page)` wrapping the
  phone's route
  of an
  album, artist or playlist. Not `NavKey`/serializable: the
  back stack isn't saved.
- `ui/screen/HomeScreen.kt` — `LibraryRail` at the start, the selected tab's page (Discover runs
  under the rail); Right from the rail / Down from the top bar go to the page.
- `ui/screen/LibraryPages.kt` — `SongsPage`, `AlbumsPage`, `ArtistsPage`, `PlaylistsPage` on the
  phone's `Home*ViewModel`s (refresh on each visit like the phone's tabs) through the `internal`
  `LibraryPage` (search results reuse it): `LibraryCard`s in an
  adaptive grid (160 dp min), stored items then live ones, origin `FilterChip`s above while
  there's a choice. No config sheet (random, play, import, the filter chips); an album,
  artist or playlist card opens its detail page (`detailRoute`), a song card plays the library from
  it (a radio while `HOME_SONGS_TAP_RADIO` is on) and opens the player.
- `ui/component/LibraryCard.kt` — square cover (own picture, a playlist's first song cover, else
  the tab's icon) with title and dimmed subtitle; outline on focus. `MediaItem.cardCover`.
- `ui/screen/DetailPage.kt` — `DetailPage`, the phone's side-by-side page, panes run under the
  overscan with their contents inside it (`safePadding`). Header pane (40% wide, min 280 dp,
  never focused; its contents keep only the overscan from its edges, the same on both sides) by
  `HeaderStyle`: ALBUM = `rememberCoverShade` fill, name + details at the top-start, cover (up to
  45% of the height, shadow) centered with artists · year under it in white; PLAYLIST = blurred
  cover (`BlurredField`, 16 px, 48 dp blur) under `background` at 55%, cover with name, details
  and owner (primary) under it, all centered; ARTIST = picture fills the pane, shaded top and
  bottom, name + subtitle at the bottom-start, left aligned, 24 dp from the pane's sides. Content
  pane on `background`: `QuickActionButton`s (Play all, Shuffle, Play next, Add to queue
  with the page's `songs`, Play/Shuffle open the player; More alone at the row's end without
  expanding, does nothing; cursor starts on the first),
  then a `LazyColumn` (spinner / failure reason
  until ready) starting with the description box (3 lines, `surfaceContainer`; opens
  `DescriptionDialog`, Up/Down scroll it). `DetailStatus`; `LazyListScope` helpers `heading`,
  `songs` (list or paging; `SongRow`s play `shownSongs` from the row and open the player, through
  `LocalSongClick`) and `shelf` (row of
  `LibraryCard`s).
- `ui/component/Playing.kt` — `LocalOpenPlayer` (KreateApp pushes `Player` once), `QueueAction`,
  `rememberQueueActions(songs)` (the phone's queue actions without messages; Play/Shuffle reset
  the modes and open the player; Play next/Add to queue with nothing queued start a new queue and
  open it too) and `rememberSongClick(radio, songs)` (the song + the playable
  ones after it, or a radio; opens the player).
- `ui/screen/PlayerScreen.kt` — the player route: `BlurredField` of the song's 1440 cover under 60%
  black, cross-fading between songs; cover + title/artist/album centered, sliding in from the
  end for a later song in play order (from the start for an earlier one, `horizontalPageSlide`).
  Previous is grayed out without a song before it (unless 3 s in, when it restarts the song),
  next without one after it (repeat-all counts); grayed buttons are skipped by the cursor (one
  turning off while focused hands it to Play). Controls hidden until a direction or OK key, and
  always shown while paused (that
  press only shows them, on the seek bar for Left/Right, else on Play/Pause), hidden again 5 s after
  the last key while playing or by
  Back: time + `SeekBar` (Up from the buttons; thickens with a knob on focus, Left/Right seek
  10 s, Down back to Play), then previous (`previous()`), rewind/forward 10 s, play/pause,
  next in the middle, Repeat (off/one/all, `cycleRepeat()`) and Shuffle (on/off, `toggleShuffle()`)
  at the start, Queue and Lyrics at the end (`PlayerButton`: white, dimmed, outline on
  focus; Repeat, Shuffle, Queue and Lyrics grow their label out on focus, `expand`). Queue/Lyrics
  split the screen (song on the left half, panel on the right) and keep the
  cursor until Back, which returns it to their button. `QueuePanel` (play order, current row
  undimmed + play icon, cursor starts there, OK jumps, `loadMore` at the end). Leaving the screen
  stops the music and empties the queue unless `TV_BACKGROUND_PLAYBACK`; the screen closes itself
  (`onEmpty`) once the queue it showed is gone. `LyricsPanel`
  (phone's `loadLyrics`, no source buttons): timed lines follow the song a third down, Up/Down
  mark a line, OK plays from it; plain text scrolls; status texts and "From …". With 5 s left of
  a song (`NEXT_UP_LEAD`) a `NextUpPill` for the one after it slides in at the top end and takes
  the cursor: OK skips to it, Back closes it until the song nears its end again; none while one
  song repeats or nothing follows, and it waits while Queue or Lyrics are open.
- `ui/component/NextUpPill.kt` — `NextUpPill(item, millisLeft, lead, onClick)`: round cover dimmed
  under the seconds left, in a ring filling over the lead, title over artists (a line each);
  outlined with the cursor, which it keeps (D-pad keys are consumed).
- `ui/component/FocusReturn.kt` — `FocusReturn` and `Modifier` from `target(key)`: the cursor goes
  back to the item that opened another screen (home's Discover tiles and library cards,
  search results' cards). `rememberFocusReturn(fallback)` gives the rail the cursor on a first
  visit, or after 1 s if the item is gone.
- `ui/component/PageSlide.kt` — `verticalPageSlide(forward)` (library pages, `HomeScreen`'s
  `AnimatedContent`) and `horizontalPageSlide(forward)` (top tabs, `KreateApp`'s `NavDisplay`;
  other pushes fade): 500 ms, `EaseInOutCubic`.
- `ui/component/QuickActionButton.kt` — dimmed icon; on focus the label grows out and it fills
  (`onSurface`/`surface`); `expand = false` only fills.
- `ui/component/FadingEdges.kt` — `Modifier.verticalFadingEdges(state)`: top/bottom fade (48 dp,
  `DstIn`) while the list can scroll that way, animated in and out; `EdgeClearBringIntoViewSpec`
  keeps the focused item clear of the fades. Used by the detail list and the description dialog.
  Also `Modifier.fadeUnderBars(top, start)`: a home page's rows fade out under the top bar (72 dp)
  and the rail; Discover and the library tabs use it.
- `ui/screen/DetailScreen.kt` — `DetailScreen(route)`: one page per phone route (Local,
  OpenSubsonic, Jellyfin and YouTube album, artist, playlist) on the phone's view models via
  `routeViewModel`; `detailRoute(LibraryTab, item)`, `Route.hasTvPage`. Lines: albums artists ·
  year and `12 songs · 47 minutes`, playlists the count line (YouTube: its subtitle and summary),
  YouTube artists the audience. Descriptions: OpenSubsonic and YouTube albums and artists. Album:
  songs (+ YouTube sections); artist: songs, albums row (+ YouTube sections); playlist: songs
  (YouTube loads more at the end). No YouTube "See more".
- `ui/screen/DiscoverScreen.kt` — the Discover tab: the focused item's cover as a faded backdrop
  (cross-fades), its title/subtitle as a header, 4-column quick cards, shelves of cover tiles;
  focus = outline + scale, `onItemClick` opens the item's detail page (`DiscoverItem.route`;
  "See more" not wired). `DiscoverContent.kt` — `DiscoverItem`,
  `DiscoverShelf`, `DiscoverContent`, `DiscoverState`. `DiscoverLoader.kt` — YouTube home feed
  (first
  page + one continuation): every row is a shelf, the first page's `background` the backdrop.
- `ui/screen/SearchScreen.kt` — top row, 10% in from each side: a display-only search box over the
  source chips in a wrapping row (the width the keyboard leaves; the phone's sources and
  `SEARCH_ORIGIN`, chips only
  with more than one), `OnScreenKeyboard` (40% wide, 20% of the screen's height) and under it
  Backspace, Clear and Search (outline only while focused); selecting the tab focuses the keyboard.
  The query is kept in `KreateApp`, the phone's `SearchViewModel` follows it. Under the top row the
  screen splits in half: start = whole searches (YouTube's suggested ones, then the earlier ones
  starting with the text, headings only while both show; picking one types it and searches),
  end = item suggestions (library: up to 6 matches picked round-robin by kind like the phone's;
  YouTube/server: their live items) as rows with cover (round for artists), title, subtitle and
  the kind; a song plays alone or as a radio (`SEARCH_SONGS_TAP_RADIO`), the rest open their
  detail page. The keyboard's Enter doesn't search (it presses what has the cursor). Search and a
  picked search record it (`submit`) and push `SearchResults`. `Tab.libraryTab` maps the phone's
  kinds to `LibraryTab`.
- `ui/screen/SearchResultsScreen.kt` — the home screen's layout: `LibraryRail` with Songs, Albums,
  Artists and Playlists (cursor starts there), the kind's results on `LibraryPage` sliding
  vertically, from the phone's `SearchResultsViewModel` (`routeViewModel` of the phone's
  `SearchResults`). Empty page: spinner while loading, "Couldn't search …" + Try again (takes
  the cursor) on failure, the kind's "No … found" line otherwise. Songs play from the one picked
  over the loaded ones, or a radio (`SEARCH_SONGS_TAP_RADIO`); cards open detail pages.
- `ui/screen/AccountScreen.kt` — the phone's account entries (History, Statistics, Liked, Disliked,
  Downloaded, Switch profile) as 16:9 cards in a grid, focus = outline + scale; they do nothing.
- `ui/component/HomeTopBar.kt` — `TopTab` (Home, Search, Account; `of` maps `SearchResults` to
  Search) at the start, then the
  `miniPlayer` slot 24 dp apart, Settings at the end. The tab with the cursor expands (outlined,
  with its text), the selected one's icon animates
  to undimmed, the rest are dimmed; no backgrounds.
- `ui/component/OnScreenKeyboard.kt` — `KeyboardLayout` (`TEXT`, `ADDRESS`: `.` and `/` after `m`
  in the last letter row) picks the letter rows; text (one-time caps), number and ASCII special
  keyboards, the
  switching keys and space in a column on the right;
  the key that switches gives the cursor to the key that leads back. `Modifier.hardwareTyping`:
  a hardware keyboard's characters and Backspace on a screen's root (Search, OpenSubsonic sign in),
  Enter optional (sign in runs Next or Sign in; Search leaves it pressing).
- `ui/component/ContentPadding.kt` — `LocalContentPadding`: overscan + the floating top bar's
  height;
  `KreateApp` provides it, screens apply it (Discover draws behind it).
- `ui/component/PageFocus.kt` — `PageFocus`/`LocalPageFocus`: what Down from the top bar focuses;
  the
  Home screen sets it while Discover has items.
- `ui/component/LibraryRail.kt` — `LibraryTab` (Discover, Songs, Albums, Artists, Playlists) as a
  column of
  icons (`tabs` picks which, all by default), same dimming and focus outline.
- `ui/screen/SettingsScreen.kt` — the `Settings` route in two panes, page names at the
  start (30%, `surfaceContainer`; OK selects) and the selected page beside them, its rows scrolling
  under its title. General: Background playback. Accounts: the two sign-ins (signed in to YouTube
  Music, its row shows the channel's name and opens `YouTubeAccountModal`; signed out or ended, it
  opens the sign-in screen) and Report plays. UI:
  Contrast.
  Player: Radio from Songs / search, When a song fails, Even out loudness, Pause history, and under
  Lyrics the source, preferred timing and Always fetch lyrics. Network: each source's streaming
  quality, the Wi-Fi (unmetered) one only; YouTube's signed in one (with Original, which is asked
  for in the session whatever Login for playback says, so nothing else is set) or signed out one.
  Only
  Left/Right change panes; Back returns to the selected name, then leaves. The cursor starts on the
  selected name, or back from a sign-in screen on the row that opened it.
- `ui/component/SettingsChoice.kt` — `SettingsChoice`: a `SettingsEntry` naming the selected value
  that opens a `SideModal` of the values (cursor on the selected one, its row filled; OK picks and
  closes).
- `ui/component/SideModal.kt` — a `Dialog` window with a 420 dp panel (full height, a column)
  sliding in from the end over a scrim; Back, a tap outside or `close` slides it out, then
  `onDismiss`.
- `ui/component/SelectableRow.kt` — `SelectableRow`: a row of a `SideModal`, the whole row filled
  while selected, outlined with the cursor; `SettingsChoice` and `YouTubeAccountModal` use it.
- `ui/component/YouTubeAccountModal.kt` — the signed in YouTube Music account in a `SideModal`:
  the account's channels on top (picture, name, handle; the one acted as filled, the cursor on it)
  and Sign out right after the last channel, an entry like the channels' rows with its text in the
  middle; it
  asks first (Cancel and Sign out as the same kind of entries, Cancel has the cursor). One channel,
  or the channels not known yet: only the question. Like the phone's channel picker and sign out
  dialog.
- `ui/component/SettingsRows.kt` — `SettingsEntry` (title over summary, opens something) and
  `SettingsSwitch` (flips in place, the surface's own colors): no fill, outline and brighter text on
  focus.
- `ui/component/MiniPlayer.kt` — the song playing as a top bar button, shown by `KreateApp` while
  background playback is on and the queue has a song: round cover turning (8 s a turn) while
  playing, keeping its angle when paused; title over artist; at most 30% of the screen wide;
  dimmed, outline on focus; opens the player.
- `ui/component/DeviceWarning.kt` — `DeviceWarning()` (in `KreateApp`): on anything but a TV,
  while `Preferences.DEVICE_WARNING` is on, a panel saying the app is made for TV with three
  `ActionButton`s stacked at the end: Get app (the phone app's F-Droid page), Don't show again,
  Close.
- `ui/component/ActionButton.kt` — `RowScope.ActionButton(label, enabled, modifier)`: no fill,
  outline and
  brighter text on focus, equal widths in a row; disabled = dimmer and skipped.
- `ui/screen/YouTubeSignInScreen.kt` — Google's sign in page full screen (`signInWebView` of
  `:composeApp`, YouTube's proxy through `useInWebViews`); signed in → `keepYouTubeSession`,
  `YOUTUBE_ACCOUNT_ENABLED` on, closes. No channel choice (account's own). Back = page back, then
  leave. No WebView / proxy unusable → the reason instead.
- `ui/screen/JellyfinSignInScreen.kt` — address, username, password on `OnScreenKeyboard` like the
  OpenSubsonic one (its boxes and trust switch are shared): Show text for the password, Sign out
  once signed in, the trust switch pings a typed `https://` address with `stagedJellyfinProvider`.
  Sign in keeps the token and turns Jellyfin on.
- `ui/screen/OpenSubsonicSignInScreen.kt` — address and credentials typed on `OnScreenKeyboard`:
  display-only boxes (selecting one makes it the typed-into box and focuses the keyboard), auth
  chips, the address layout while the address box is typed into, Backspace / Clear / Next (while a
  box of the chosen way is blank: types into the first blank one) or Sign in (Update). Under them
  Trust self-signed certificate (switch row): a typed `https://` address is pinged 1 s after it
  stops changing (`stagedOpenSubsonicProvider`, no credentials); a self-signed certificate it
  presents can be trusted ("Server presents…" / "Trusted <short fingerprint>"); applies as it is
  flipped (on: allow + pin, off: forget + disallow), not on Sign in. Sign in keeps them like the
  phone and turns
  `OPEN_SUBSONIC_ENABLED` on. No sign out.
- `ui/screen/SplashScreen.kt` — logo (`ic_splash`), "KreateTV" and a progress bar fading in on
  `window_background`; takes its colors from resources, the theme isn't there yet.
- `src/debug/res/xml/network_security_config.xml` — debug builds' copy of `:composeApp`'s, also
  allowing plain HTTP to `10.0.2.2` (local test servers).
- `res/` — `home`, `explore`, `account_circle`, player icons (`pause`, `skip_previous`,
  `skip_next`, `fast_rewind`, `fast_forward`, `lyrics`) and `semantic_rewind`,
  `semantic_fast_forward`, `semantic_now_playing` (`semantics.strings.xml`), `tab_*` and
  `screen_discover_failed` (`screens.strings.xml`), `action_backspace`, `action_see_more`
  (`actions.strings.xml`), `setting_description_sign_in_no_webview`,
  `*_trust_self_signed_certificate*`, `*_background_playback*` (`settings.strings.xml`),
  `seconds_short` (`common.strings.xml`)
  (the other texts, the account
  icons,
  `search` and `settings` are `:composeApp`'s); `Theme.Kreate` (dark window background; `ic_splash`
  is `:composeApp`'s),
  `window_background` and a `splash_icon` override (light logo in any mode), the launcher banner is
  still to be made from
  `assets/tv_banner.svg` (320×180, black: "Kreate" in white and "TV" in pink `#F468B9` on one line,
  no logo; Outfit and Space Grotesk, both OFL, as outlines; the manifest points at
  `@drawable/banner`). The launcher icons are `:composeApp`'s.
