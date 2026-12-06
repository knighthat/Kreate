# File index: `:android` ui/component, ui/navigation, ui/theme

Paths are relative to `android/src/main/kotlin/me/knighthat/kreate3/`; checked against the tree on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

ui/component/ (shared composables; each file that draws something ends with its own previews,
`.claude/rules/previews.md`)

- `Buttons.kt` —
  Back/Search/Profile/Settings/More/Share/PlayAll/Shuffle/PlayNext/AddToQueue/Random/CreatePlaylist/
  PlayPause/SeeMore/ClearSearch/Config/SortOrder (newest/oldest first)
  /PlaylistOrder/UndislikeAll/DeleteAllDownloads
  buttons, `QueueActionButton` (the one of PlayAll/Shuffle/PlayNext/AddToQueue a `QueueAction`
  names, album/artist page bars), `FilterIconButton` (a filter as its icon alone, origin chips while
  Icon only; `excluded` in the error color),
  `BookmarkButton`/`FollowButton` (filled in the primary color while set), `MoreSheetButton` (⋮ that
  opens a `ConfigSheet`, the artist pages'), `TileButton` (
  big icon+title+subtitle tile with busy spinner; wizard restore, Backup
  settings), `NavigationIcon` (a bar's or rail's button icon, named in a tooltip), `Tooltip` +
  `rememberTooltipPlacement` (`TooltipPlacement`: a bubble near a window's side lines up with its
  button's edge, so the pointer is on the button)
  (`.claude/rules/ui.md`).
- `SongItem.kt`, `AlbumItem.kt`, `ArtistItem.kt`, `PlaylistItem.kt` — list/grid items. `SongItem`
  long-press opens the song menu (`hasMenu = false` in QueuePage, `menuActions` for list-specific
  rows, `trailing` in place of the length, like History's play times); `SongRow` draws both the row
  and its lifted copy. `PlaylistItem` without a picture of its
  own shows its covers (`EXTRA_COVERS`): 4 → 2 × 2 grid, 1–3 → the most played alone, none →
  `queue_music` icon, or the name's first letter on a hue from the name (HCT) while
  `LocalPlaylistInitial` (`Preferences.PLAYLIST_INITIAL`, provided in `KreateApp`) is on; drawn
  through `Thumbnail`'s `placeholder` slot. `ImportingPlaylistItem(name, step, searched)`: the name
  over the
  import's step (`ImportStep.labelRes`, or "Searching 120 of 1,722" while `searched`), a spinning
  ring for a cover, for a playlist a file import
  hasn't made yet, through `PendingPlaylistItem(name, status)` (any playlist not there yet, also
  the YouTube ones `CreatedPlaylists` waits for).
- `OpenSubsonicName.kt` — `openSubsonicName()`: what texts call the OpenSubsonic server (the
  software's name from `OpenSubsonicServer`, else `source_opensubsonic`); `Resources` variant for
  messages, composable one (reads `Preferences`) for screens to pass to their content.
- `ConfigSheet.kt` — `ConfigSheet` (a screen's options: a row of `LabeledIconButton` actions given
  `close`, at most 4, then `filters` (filter chips), then `entries` and `lastEntries` under a
  divider, options (toggles) last
  under another; opens halfway when taller than half the screen), `ConfigToggle` (row with a
  trailing `Switch`, optional spinner and long press),
  `ConfigEntry` (an action,
  optional long press and `summary` line,
  as a row, given `close` like the buttons; the artist menu's). Used by the home tabs.
- `BlurredCover.kt` — `Blur` (sample size + radius) and `BlurredCover` (a few pixels of a cover
  stretched and blurred, blurred on every Android version), for the full player and artist pages.
- `SongMenu.kt` (2026-10-20) — `LabeledIconButton` / `LabeledIconToggle` (internal, the sheet's top
  row, `showLabel`; the toggle also in the artist menu (Follow); also
  History's and `ConfigSheet`'s
  sheet), `SongMenuHost`/`LocalSongMenuHost`/`SongMenuOverlay` (one menu for
  the app, placed last in KreateApp's root Box), the lifted row (`LiftedRow`, `SheetPlacement`
  progress from `sheetState.requireOffset()`), the ModalBottomSheet (Dislike/Like/Share header, play
  next, add to queue, add to playlist + picker of the app's playlists (newest first, create button
  in its header), radio, go to album/artist(s) + picker, list actions like "Remove from playlist",
  Details opens `SongDetails` with the item's title, first artist and length).
  `SongMenuAction` for list-specific actions; `SongMenuHost.openPlaying(item)` for the full player's
  button (`rowBounds = null`: no lifted row; `showQueueActions = false`: no play next / add to
  queue).
- `OpenLink.kt` — `rememberOpenLink()`: opens a link, posts `error_no_browser` when no app can.
- `DeviceWarning.kt` — `DeviceWarning()` (in `KreateApp`): on a TV (`isTelevision`), while
  `Preferences.DEVICE_WARNING` is on, its own side sheet from the end (private,
  nothing else uses it) saying the app is made for phones, with full-width buttons for a remote
  (filled with the cursor, which starts on Close): Get app (KreateTV's F-Droid page), Don't show
  again (turns the setting off), Close (until next launch).
- `LoadPlaylistDialog.kt` — `LoadPlaylistDialog(name, onConfirm, onDismiss, onSkip)`: asks before
  the rest of a YouTube playlist is loaded (its page's order button, move and remove), warns on a
  metered network; with `onSkip` it is Yes / No / Cancel, No goes on with the songs loaded.
- `SongDownload.kt` — `LocalSongStorage` (provided in KreateApp), `MediaItem.storage`,
  `StorageBadge` (downloaded > cached, in `ItemBadges`), `SongDownloadAction` (song menu header
  button next to Share: Download / Cached → move-or-remove dialog with worse-quality warning /
  Downloading → stop dialog / Paused → stop or Resume / Downloaded → delete dialog);
  `DownloadCoverOverlay(item, shown)` (a download button over a `SongItem` cover, no dialogs:
  Download for not kept or cached (`download`, which moves or re-downloads by `plan`), Delete for
  downloaded (at once, no message), a ring filling with the progress while downloading or
  spinning while queued (tap cancels), a still ring + play while paused (tap resumes)),
  `ProvideDownloadProgress(active)` / `LocalDownloadProgress` (`SongDownloads.progress` polled only
  while active), `MediaItem.downloadable`, `DownloadButtonsToggle` (the sheets' Download toggle).
  Used by the playlist and album pages (`PlaylistMenu`, `AlbumMenu`), the Songs tab and "Songs by"
  (OpenSubsonic artist songs); `onCover = false` draws it without the scrim, for album tracks.
- `SongExportRow.kt` — `SongExportRow(item, onDone)`: the song menu's last row, Export (remote
  songs, grayed out until downloaded): `SongExporter.plan`, the system's file picker, `write` on the
  app scope, a snackbar after `awaitScreen`.
- `AddCollectionToPlaylist.kt` — `CollectionPlaylistPicker(source, title, …)`: the "Add to playlist"
  page of a collection menu and of a playlist page's ⋮ sheet (`CollectionSource`: kind, origin, id).
  Local targets store what the list gave (`SongStore.storeListed`, no request per song); a YouTube
  playlist goes into the user's YouTube playlists with one `ACTION_ADD_PLAYLIST`
  (`YouTubeProvider.addPlaylistToPlaylist`); the server's songs go into its playlists after
  `SkipDuplicatesDialog` for both remote targets (YouTube: a flag; the server: Yes reads the target
  first, metered warning).
- `CollectionMenu.kt` — the long-press menu of an album, artist or playlist item (rides in a
  `SongMenuRequest.collection`, drawn by `SongMenu.kt`'s sheet): `rememberCollectionAnchor` (the
  item's modifier + `onLongClick`, lifted copy: grid cards (albums, artists) stay in the grid and a
  row (`LiftedItemRow`)
  slides up with the sheet; playlist rows rise out of their place and widen), `CollectionSongs` (an
  item's songs by origin,
  dislikes left out; YouTube artists give their top songs, as their page plays),
  `CollectionMenuContent`
  (Play / Shuffle / Share (not local) on top, songs fetched under a spinner, then Play next, Add to
  queue, Add to playlist (`CollectionPlaylistPicker`), Details
  (album, artist), Go to
  artist (s) (album), Edit (playlists too: the app's, or the source's `EditOnlinePlaylist`), Delete
  playlist (local only, asks)).
- `PlaylistSortSheet.kt` — generic
  `SortSheet<T>(choices, selected, onChange, onDismiss, label, icon, hint, unsupported)` (also the
  home tabs' sort sheet; `icon` extensions for the four sort enums) and `PlaylistSongSort`'s
  `PlaylistSortSheet(selected, onChange, onDismiss)`: a `ModalBottomSheet`
  listing the `PlaylistSongSort` fields (labels: `labelRes` in `EnumLabels.kt`), the ones in use
  first in order of priority (drag the icon to move one, tap the name to turn it off), the rest
  below (tap to put one last); opened by a long press on the playlist order button, changes apply
  at once.
- `PlaylistExport.kt` — `rememberPlaylistExport(playlistId, name, onDone)` → `PlaylistExport`
  (`loading`, `start`): an app playlist to CSV; fetches the songs (`PlaylistExportSongs`), dialog
  with a checkbox per origin (all checked, an origin without songs grayed out and unchecked), SAF
  `CreateDocument` (type from the extension, so the name keeps it), writes on the app scope,
  snackbar. Used by `CollectionMenu` (app playlists) and the app playlist page's menu.
- `AddToPlaylist.kt` — `rememberAddToPlaylist(item)`: the app's (`LOCAL`) playlists newest first,
  `add` on the global scope with an Added/Already in/Couldn't message; a song not in the
  `song` table is stored first (`SongStore`). The song's own source's playlists it may add to
  (`addablePlaylists`) are fetched live under a header,
  a progress ring while loading; `Origin.playlistOrigins` says which playlists a song can go in. New
  playlists are made on the `CreatePlaylist` screen.
- `ItemParts.kt` — `ItemRow`, `Thumbnail` (fallback drawable, `.claude/rules/covers.md`; a model in
  memory goes first unless under `minCachedSize`, then it is only the placeholder, no shimmer, the
  loaded one cross-fades over it), `LoadingShimmer`,
  `thumbnailModel`, `ItemBadge(s)` (origin/explicit badges; `OriginBadge`, `ExplicitBadge` alone),
  `MediaItem.localSongId`. `formatDuration` moved to `:composeApp` (`ui/component/Durations.kt`).
- `MediaItemDsl.kt` — model → `MediaItem` conversions (`toMediaItem`, `toLiveMediaItem`), `EXTRA_*`
  keys, `isExplicit`/`isBookmarked`/`hasBadges`.
- `QueueActions.kt` — (`QueueAction` enum is in `:preferences` `constant/`), `QueueActionRow`
  (detail screens: Play, then Shuffle / Play next / Add to queue icon buttons, optional `menu` for a
  more button), `QueuePlayButton` (labeled, filled icon when icon-only), `QueueMoreButton`,
  `PlaybackController.queue` (quick actions). The app's playlists pass the move/remove switches as
  its menu (`PlaylistActionRow` in `LocalPlaylistDetailScreen.kt`), device albums a Reorder switch.
- `CoverEdit.kt` — `CoverEditMode` NONE/REORDER/REMOVE and `CoverEditOverlay` (drag handle or X
  button over a `SongItem` cover, the handle being the caller's reorderable `draggableHandle`), for
  the queue and the app's playlists; `DragHandle` (the handle alone in the cover's place, for
  cover-less rows: device albums; `ItemRow` draws `thumbnailOverlay` alone without the cover);
  `CoverIcon`/`CoverScrim` (the darkened cover with something white over it, also for
  `DownloadCoverOverlay`).
- `MiniPlayer.kt` (`PlaybackMiniPlayer`: own vertical `draggable` — up drives
  `PlayerSheetState.dragBy`/`settle`, down from a closed sheet slides+fades it, past half height or
  a fling calls `PlaybackController.stop()` = stop + clear queue; `MiniPlayerSpace`/
  `rememberMiniPlayerSpace`: measured mini player height, `outside(barPadding)` for the screen's
  outer padding, `inside` for list content padding), `SectionTitle.kt`.
- `Placeholders.kt` — shimmering stand-ins while a section loads: `LoadingBlock`,
  `ItemRowPlaceholder`, `TextPlaceholder` (description lines), `CardRowPlaceholder` (album/artist
  cards); used by the OpenSubsonic and YouTube artist pages.
- `SharedPicture.kt` — `LocalSharedTransitionScope` (KreateApp's `SharedTransitionLayout` around
  `NavDisplay`), `screenTransform` (400 ms fade of every screen change), `pictureFirst()` (entry
  metadata of the artist, album and playlist screens: opening, the picture moves for 350 ms while
  the screens
  fade,
  then the rest fades in over 200 ms; going back is the plain fade),
  `rememberSharedPicture(key, corners, otherCorners, onlyAway)` (artists; a `(key, shape,
  onlyAway)` overload for a same-shaped picture, album covers, `ShapeClip`): shared element with its
  own clip
  in a `graphicsLayer` (none while moving), corners morphing in the overlay by how far it grew
  (`MorphingClip`), `overlay` for what lies over it (artist bar, bottom fade); `onlyAway` (the
  artist and album cards, playlist rows) turns the match off while its screen comes back, so nothing
  moves back;
  `rememberContentsAfterPicture()`: the alpha of the rest of such a screen (keep the picture out
  of it); `rememberContentsAfterPictureBelow(top)` fades only what is below a line, for a list
  whose first item holds the picture (playlist page);
  `artistPictureKey`, `albumPictureKey`, `playlistPictureKey(route)` (by `Route.screen`).
- `RefreshBox.kt` — `RefreshBox`: pull-to-refresh around a scrollable (`pullToRefresh` + indicator,
  `enabled`, `indicatorTop`); used by `HomeScaffold`, the live detail screens
  (`LiveDetailViewModel.RefreshOnPull`), `YouTubeMoreScreen` and `SearchResultsScreen`.
- `TabBar.kt` — the tabs' buttons on the material3 adaptive navigation suite: `tabNavigationType()`
  (bottom bar under 600dp of window width, rail from there, a sideways phone included),
  `tabNavigationColors()` (rail in the bar's color), `TabNavigationItems` (one `NavigationSuiteItem`
  per `Tab`, labels dropped under `LocalIconOnly`, `itemModifier`/`iconOverlay` per tab for the
  Songs hold, see `recognition/`) placed by `KreateApp`'s `NavigationSuiteScaffold` (type `None`
  off the tabs), and `TabBar` (the same buttons in a bar, the search results tabs).
- `Messages.kt` — moved to `:composeApp` (`commonMain`, `ui/component/`; `MessageSnackbar` is public
  now), its preview is in `MessagesPreview.kt`. `LocalNotifier`/`LocalMessageHost` (provided in
  `KreateApp`), `ShowMessages` (
  collects only while STARTED, read from `currentStateFlow` — not repeatOnLifecycle, lint flags it
  since `KreateActivity` calls setContent in onStart; newest replaces current), `MessageHost` (the
  app scaffold shows it except on Search/SearchResults, which put it above their own bottom bar).
  Screens no longer have their own SnackbarHostState.
- `FilterField.kt` — `FilterField` (slim 32dp pill search bar narrowing the screen's own list as
  the user types: search icon, hint, `ClearSearchButton` (backspace icon) while it holds text; the
  keyboard's Search only closes the keyboard; owns its `TextFieldState`, `text` only starts it,
  changes go out through `onTextChange`),
  home toolbars' `search` slot; `SearchBarToggle` (the sheets' switch for a bar hidden at first:
  playlist pages, "Songs by").
- `RequirementChip.kt` — `RequirementChip` (filter chip of a `Requirement`: neutral, must have
  (selected), must not have (error color, X icon); a `FilterIconButton` while Icon only),
  `FilterChips` (the wrapping row of them).
- `SongFilterChips.kt` — `SongFilterChips`: the Disliked, Cached and Downloaded chips of
  `SongFilters` (Songs tab, playlist pages).
- `IconOnly.kt` — `LocalIconOnly` (provided in `KreateApp` from `Preferences.ICON_ONLY`, false in
  previews): bottom bar drops its text, sheets' filter chips become `FilterIconButton`s (primary
  on / error excluded / 38% onSurface off), `QueuePlayButton` becomes a FilledIconButton;
  icons carry the content description.
- `PreviewSamples.kt` (sample data, `previewItem` with album/media type/reaction for badges,
  `PreviewTheme`, `@ScreenPreviews` phone-sized light+dark, `@ComponentPreviews` wrap-content
  light+dark, `previewCover()` a made-up cover drawn as a `Bitmap`).
- `ArtistTap.kt` — `rememberArtistTap(item)`: what a tap on a song's artist does (the full player's
  artist name): the page for one artist, a `ConfigSheet` of `ArtistPicker` for several, the song
  fetched once when it names none (`SongLookup` of `SongMenu.kt`); `ArtistPickerRow.kt` — a row of
  that picker: round picture (library's, else `ArtistPictures`), name, song count in the library.
- `PlayerText.kt` — `PlayerText`, a full player text outlined while its `outlineWidth` (dp) is
  above 0 (`OutlinedText` of `:composeApp`).
- `SecureScreen.kt` — `SecureScreen()`: `FLAG_SECURE` on the activity window while the calling
  screen is composed (no screenshots, recordings or recents preview), counted so overlapping
  screens in a transition don't clear it early, off while `Preferences.SCREENSHOT_CREDENTIALS`
  allows screenshots (General → Privacy); called by the OpenSubsonic, YouTube and proxy sign-in
  contents.
- `Sliders.kt` — thin-track sliders on a private `BallSlider` (4dp track, number in a ball/pill
  thumb 26dp, 34dp while held, no gap, unit label under the middle, `leadingIcon`/`trailingIcon`
  slots, `held` overloads for previews): `LufsSlider` (-18..-10 LUFS in 0.5 steps, filled from a
  mark at -14, "LUFS", fixed-width pill, volume down/up icons), `PixelSlider` (range in steps,
  filled
  from a marked `fillFrom` value, "px"; Discord's largest cover) and
  `SecondSlider` (whole seconds of an `IntRange` in `step`s, 1 by default, filled from the start,
  "seconds", `number` for
  what the ball shows, hourglass -/+ icons) and `PercentSlider` (whole percents, "%", no default
  icons) and `MinuteSlider` (minutes of an `IntRange` in `step`s, "minutes", hourglass -/+ icons)
  and
  `CountSlider` (whole numbers, caller's `unit`, no default icons) and `StopSlider`
  (index of n stops, empty ball, nothing under it), all on a private
  `WholeSlider`; `ThinRangeSlider` (two `PinheadThumb`s on the same thin track, the Edit song
  screen's playback range); `PinheadThumb` (16dp round handle, the seek bar's too); `SliderIcon`
  (icon with an optional small badge). Used by `SecondSetting`/
  `PercentSetting`/`CountSetting`/`LufsSetting`/`SliderSetting` and the Data size dialog. The thumb
  keeps one
  shape: the maintainer rejected pointed corners at the track ends.
- seekbar/`SeekBar.kt` — the full player's seek bar (moved out of PlayerSheet.kt by the maintainer),
  with previews and a private fake `PlaybackController`.

ui/navigation/

- `Route.kt` — every screen as a `Route` (Tab routes, Local*/OpenSubsonic*/YouTube* detail routes,
  SearchResults, YouTubeMore, settings, Account and its pages). `albumRoute`/`artistRoute` also take
  `(origin, id)`; `artistRoute(item)`/`albumRoute(item)` carry the card's name and picture
  (`OPENED_NAME`/`OPENED_PICTURE`, read as `OpenedItem`).
- `Navigator.kt` (2026-10-20) — `Navigator(current, open)` + `LocalNavigator`, provided by
  KreateApp, for opening screens from components that don't own the back stack (song menu).
- `TopLevelBackStack.kt` — one back stack per Tab; `push` goes back to a page the tab already has
  open (`Route.screen`: detail routes without the name/picture they were opened with).
- `PlatformEntries.kt` — screens only one platform has (patreon's Patreon page), declared in that
  platform's `platformModule`; `KreateApp` adds every one Koin has to its entries.
- `RouteResults.kt` — pages opened for an answer like an activity result: `rememberRouteResult`
  (key saved, `RouteLauncher.launch(input)`, answer delivered once the opener is back),
  `RouteResults` Koin single holding inputs and answers in memory (`ProxyEditor` uses it).
- `ExitConfirmation.kt` — PredictiveBackHandler at the bottom of the stack (composed before
  NavDisplay in `KreateApp`): `EXIT_ON_BACK` off swallows back; on, `EXIT_CONFIRMATION_TIMEOUT`
  above 0 shows "
  Press/Swipe again to exit" for that many s (0 exits at once) (swipe = progress events or
  navigation_mode 2), second back moves the task back (API 31+) or finishes. Settings: General →
  Navigation.
- `StorageUsage.kt` — `StorageUse` (user/all/limit bytes and texts, `shared`, `limited`; off = 0,
  unlimited = `Long.MAX_VALUE` drawn against used + free room), `Context.storageUse`,
  `Resources.fileSize` (every size shown in the app, KiB/MiB or kB/MB by `BINARY_SIZES`),
  `StorageUsage` (this user's and all users' text over one stacked bar); Downloaded and Data.

ui/theme/ — (`Theme.kt`, `ChartColors.kt` and `Type.kt` moved to `:composeApp`, see
`compose-app.md`)
`ThumbnailSeed.kt` (
`rememberThumbnailSeed`, runtime-only — `.claude/rules/storage.md`; `rememberCoverSeed` and
`extractSeed` are in `:composeApp`'s `CoverSeed.kt`),
`CoverTheme.kt` (`CoverTheme(models)`: an album, artist or playlist page seeds its own colors from
its cover
while the theme is a Thumbnail one and the player is empty; `seedContrast` in `Theme.kt`),
`Fonts.kt` (`rememberInstalledFont(slot)`, `fontFamilyOf(file)` (all weights when the font is
variable),
`LocalLyricsFont` + `forLyrics()` applied by the lyrics pages),
`KreateThemePreview.kt`.
