---
paths:
  - "android/src/main/kotlin/**/ui/**"
  - "composeApp/src/*/kotlin/**/ui/screen/**"
---

# UI conventions

Strings: `strings.md`; previews: `previews.md`; covers: `covers.md`; full player: `player.md`;
charts: `.claude/docs/phone/charts.md`.

## Components

- Buttons used on more than one screen (search, profile, settings, back, …) live in
  `ui/component/Buttons.kt` as `XButton(onClick, modifier = Modifier)` wrapping the private
  `IconAction`. Don't inline an `IconButton` in a scaffold; a one-off button can stay in its screen.
- Buttons show a `Tooltip` (`Buttons.kt`) on long press, labeled ones too, whatever Icon only
  says (maintainer, 2026-11-29): an icon button its `semantic_*` description; `LabeledIconButton`
  and `LabeledIconToggle` their `description`; `NavigationIcon` (bar and rail buttons),
  `RequirementChip` and `QueuePlayButton` what they are labeled. A button with a long press of its
  own gets none, nor do drag handles, the long press would fire mid-drag. Top bars provide
  `LocalTooltipSide provides TooltipSide.BELOW` (clear of the status bar); elsewhere it's above.
  A `TooltipBox` places its bubble with `rememberTooltipPlacement`, never a `TooltipDefaults`
  position provider, whose pointer shows beside a button near a side of the window (material3
  1.5.0).
- A button whose action takes time (a fetch from the internet or the database) shows a loading
  indicator in its place, or beside its label, while it works, never nothing (maintainer,
  2026-12-05). Shared buttons take a `loading: Boolean = false` for it (`ShareButton`: a 20 dp
  `CircularProgressIndicator` with `strokeWidth = 2.dp` in place of the icon).
  Queue buttons (Play, Add next, Add to queue) show it only when they have to reach the internet
  or the database for their songs; one that works on songs already in memory, like a shuffle of
  the queue, shows none (maintainer, 2026-12-05).
- A text field for a password or secret (token, key, cookie) is masked and has a Show button that
  reveals and hides the text (maintainer, 2026-12-05). Use `CredentialField(hidden = true)`
  (`CredentialField.kt`), which has both.
- `ItemRow` (`ItemParts.kt`) already pads rows (16dp × 6dp): never add padding to `SongItem`,
  `PlaylistItem` or other row items, or horizontal `contentPadding` to a list of them. Grid cards
  (`AlbumItem`, `ArtistItem`) have no padding of their own.
- Every item of a lazy list or grid shown in the UI is animated: keyed, with
  `Modifier.animateItem()` on the item (`ReorderableItem` already has it), so items that leave,
  arrive or move fade and slide instead of jumping (Songs tab under the Cached chip, the queue).
- Helpers shared across files are `internal` top-level extensions (
  `internal fun Context.restart()`),
  not companion-object functions; companions are for the class's own constants and factories.
- Export and import icons (maintainer, 2026-12-02): an export that extracts data to a file is
  `R.drawable.download`; taking a user's file into the app's data is `R.drawable.upload`.
- Origin badges and the source chips both use `Origin.icon`; keep them in step. The YouTube
  Music and OpenSubsonic logos are the maintainer's choice and the trademark risk was discussed:
  don't raise it again or swap in a generic icon unless asked.
- Screens with the mini player never pad around it from outside, or swiping it away leaves an
  empty band: they pad only for the rest of the bottom bar (`MiniPlayerSpace.outside`) and end
  their lists with room for it as content padding (`MiniPlayerSpace.inside`). `PlaybackMiniPlayer`
  measures into the `MiniPlayerSpace` it's given.
- A screen with a bottom bar of its own (search results' tabs, the new playlist screen's sources)
  draws the mini player **on top of that bar**, like the home screens: its scaffold's `bottomBar` is
  `Column { PlaybackMiniPlayer(rememberMiniPlayerSpace()); bar }`, its route is `false` in
  `Route.hasMiniPlayer` and `showsMessages` (`KreateApp.kt`) and it has its own `MessageHost` as
  `snackbarHost`. Never lift the bar above the mini player. Search is the exception: no mini
  player, its source chips are there (one selected at a time, in one row that swipes sideways and
  fades at an end with more past it, and scrolls the selected one into view), and no config sheet;
  its search button is the text box's trailing icon (maintainer, 2026-11-30).
- Flows are collected with `collectAsStateWithLifecycle()`, never `collectAsState()`, except the
  lifecycle's own `currentStateFlow` (`KreateApp.kt`, `Messages.kt`), which must keep collecting.
- A composable reads strings from `LocalResources.current` (`resources.getString`, or a helper
  taking `Resources`), never through `LocalContext.current`: `LocalResources` changes with the
  configuration (locale) and recomposes, the context doesn't. Keep `LocalContext` only for what
  needs a `Context` (starting activities, image loaders). View models keep their `Context` and
  pass `context.resources` to such helpers.
- What only the default profile may use (app-wide sizes and logging, Backup, Clean up database)
  still shows to other profiles: the entry is grayed out (`DISABLED_ALPHA`, taps do nothing) with a
  line naming the default profile; buttons inside such an entry (Data's Clear/Delete) are left out
  (maintainer, 2026-11-16).
- Text stays a literal (not in a `*.strings.xml`) only for: the labels of a setting's values (not
  extracted yet), protocol names (`HTTP`, `SOCKS5`) and examples (never translated), the ` · `
  separator joining parts of a line,
  preview-only text, and what Discord's presence reads (`presence/DiscordTexts.kt`, English on
  purpose: Discord shows it as it is to everyone).
- `Notifier` drops a message without a channel while no screen listens (one with a channel goes
  to the system instead), and `ShowMessages` starts listening a moment after the screen starts.
  Code that posts as the app opens (a failure found at startup) or right after another activity
  closes (a file picker's result) calls `notifier.awaitScreen()` first, like
  `ShowPreferenceFailures`, `rememberPlaylistExport` and `HomePlaylistsViewModel.importFile`.

## Permissions

- A button asking for a runtime permission launches the request first and opens the system's
  settings only when the denial comes back without a prompt (within `NO_PROMPT_MILLIS`,
  `rememberListen`, the wizard's `PermissionItem`). Never decide beforehand from
  `shouldShowRequestPermissionRationale`: it is `false` before the first request too.

## Config sheets

- A screen's options go in a `ConfigSheet` (`ConfigSheet.kt`) opened by `ConfigButton`: the button
  row holds actions, which close the sheet before running; `ConfigToggle`s apply at once and leave
  it open.
- Toggles (`ConfigToggle`, and other options that apply at once) always go below every other entry
  of a sheet, separated from the rows above by a divider: pass them as `ConfigSheet`'s `options`,
  never inside `entries`/`lastEntries` (maintainer, 2026-11-26). Modes that edit a list (moving
  and removing a playlist's songs, reordering an album) are such toggles too: the sheet stays open,
  one waiting for its source shows a spinner (maintainer, 2026-11-29). The exception is filter
  chips,
  which go above the entries as `filters` (`sheetFilters`), never on the screen itself (home
  tabs, Liked, Disliked, Downloaded, playlist pages; maintainer, 2026-11-26).
- What narrows a home tab's, Downloaded's or a playlist page's list is a chip of three states
  (`RequirementChip`: neutral → must have → must not have), not a toggle; songs get theirs from
  `SongFilterChips`. Playlist pages have source chips on the app's playlists only; a YouTube
  playlist asks to load the rest before a chip applies (maintainer, 2026-11-29). Those sheets have
  no section headers: source chips and the other chips share one wrapping row, sources first, with
  a space only below it (maintainer, 2026-11-29). History and Statistics keep their headers.
- A sheet's row of quick action buttons (a `ConfigSheet`'s `actions`, the song and collection
  menus' rows) holds at most 4 buttons; the less used ones beyond that go under it as
  `ConfigEntry` rows with `menu_*` labels. A Delete all row goes last of the entries (`ConfigSheet`
  's `lastEntries`), still above the toggles (maintainer, 2026-11-16, toggles moved
  under it 2026-11-26).
- A quick action button's label is a single word ("Play", "Shuffle"), two only where one wouldn't
  be clear ("Add next", "Add last"); what it does goes in its `description`, a `semantic_*` string
  read by screen readers ("Add songs to end of queue"), left out only when the label says it all
  (maintainer, 2026-11-29).
- Sort controls stay in the bar, never in the sheet (maintainer, 2026-10-30). Home tabs have a
  `ListOrderButton` there: a tap turns the order around, a long press opens the sort sheet
  (`SortSheet`); each tab saves its own fields and direction (`HOME_<TAB>_SORT`, `_REVERSED`),
  name ascending at first; the list jumps to the top when it changes. Albums, Artists and Playlists
  list stored and live items as one list (`mergeLive`, `LibraryOrder.kt`): a live item sorts by what
  its source tells (name, artist, year, track count, explicit, origin, monthly), and by a field it
  lacks (play time, dates) it comes after the stored ones. A fuzzy search lists best match first
  instead (maintainer, 2026-12-06).
- Liked, Disliked and Downloaded have the same button (`ListOrderButton`, long press opens
  `SortSheet`) in place of the newest/oldest arrows, most recent first at first. Liked and
  Disliked sort by `PlaylistSongSort` (Disliked's `LIKED_AT` reads "Date disliked", no play
  time fields), Downloaded by `DownloadedSort` (date downloaded, title, artists, album, length,
  source, file size, in memory). Fields and direction live in the view model, never stored, so
  they reset on revisit. History keeps its newest/oldest arrows: its plays are grouped by day,
  another sort would break the groups (2026-12-06).
- The grid tabs (Albums, Artists, Playlists) animate their items (`animateItem()`) and, while a
  source syncs their kind of item (`albumsSynced` and the like), draw their first list only when
  the sources have answered or after 1 s, whichever comes first (`LiveItems.awaitFirstFetch`),
  so the stored items don't show alone and the live ones then come in among them; with no source
  syncing they draw at once, and later lists never wait. What still comes in above the first
  item of a grid at the top leaves it at the top (`KeepAtTopOnInsert`); a grid scrolled down keeps
  its item in view (maintainer, 2026-12-06).
- The OpenSubsonic "Songs by …" page has the same order button next to Config
  (`OpenSubsonicArtistSongsViewModel`): the
  sheet lists the fields of `OPEN_SUBSONIC_PLAYLIST_SORTS` only (no Not supported section), none on
  follows the server's
  order. Sort and direction live in the view model, never stored, so they reset on revisit
  (maintainer, 2026-12-06).
- Menu sheets (every `ConfigSheet`, the song and collection menu) open halfway when taller than
  half the screen, the rest a drag up; never `skipPartiallyExpanded` (maintainer, 2026-11-16).
- Home tabs' toolbars can hold buttons before `ConfigButton` (`HomeScaffold`'s `actions`): the
  `ListOrderButton`. The Playlists tab's Create playlist is a `ConfigEntry` in its sheet
  (maintainer, 2026-12-06). The Add to playlist menus list the app's playlists in the same order
  (`inTabOrder`, maintainer, 2026-12-06).
- A screen's search bar that narrows its own list is a `FilterField`, where the source chips used
  to be: on home tabs `HomeScaffold`'s `search`, left of the `actions` and `ConfigButton`; on
  Liked, Disliked and Downloaded above the songs. Its text lives in the view model (`SearchText`),
  never in the preferences. Pages where it's rarely needed (playlist pages, "Songs by") hide it
  until a `SearchBarToggle` in their sheet shows it, under the page's play buttons; off at first,
  not stored, emptied when hidden (maintainer, 2026-11-27).
- Artist, album and playlist pages open theirs (`ArtistMenu`, `AlbumMenu`, `PlaylistMenu`) from a ⋮
  `MoreSheetButton`; its less used actions are `ConfigEntry` rows (maintainer, 2026-11-01). Album
  and artist bars also have one `QueueActionButton` before it, its action picked in the General
  settings (maintainer, 2026-11-02); nothing else goes in those bars. Playlist bars have a
  `PlaylistOrderButton` before it (`Preferences.PLAYLIST_REVERSED`, one value for every playlist;
  maintainer, 2026-11-08), off while editing. Where a page can sort its songs, a long press on that
  button opens the sort sheet (`PlaylistSortSheet`; the app's playlists,
  `Preferences.LOCAL_PLAYLIST_SORT`;
  YouTube's, `YOUTUBE_PLAYLIST_SORT`, after the load-all dialog, sorted on the device, with the
  fields it can't read grayed under "Not supported"), the tap still turns the order around
  (maintainer, 2026-12-06). Editing keeps the order shown; what is saved or
  sent is in the playlist's own order (maintainer, 2026-11-28). On YouTube, whose songs come in
  parts, it looks off until they are all there. The order button and moving and removing songs
  ask first (`LoadPlaylistDialog`, with a warning on a metered network). Order, sort and chips
  offer Yes / No / Cancel: No uses the songs loaded so far and stops scroll fetching until the page
  is left or fetched again; moving and removing are Load / Cancel only, they save the whole
  playlist (maintainer, 2026-12-06); queue actions never load
  every song, on the page or a card's menu (`playlistQueue`). The page follows the saved order only
  when complete as it opens or after a
  tap on the button, never turning around by itself (maintainer, 2026-11-28).
- Filters live in the screen's view model: kept while the screen is in the back stack (A > B > C,
  back to B keeps them), off when it is opened again. Never reset them from a `LaunchedEffect`, it
  also runs on coming back from a page and on rotation.
- Filters that can't apply together turn each other neutral (must have on Songs' Cached and
  Downloaded); one that can't apply right now is grayed out (`enabled = false`), not hidden
  (Playlists' Monthly).

## Navigation

- Screens open with `TopLevelBackStack.push` (`Navigator.open`), which goes back to a page the tab
  already has open instead of stacking a copy (maintainer, 2026-11-15). A route carrying what only
  shows while its page loads (name, picture) overrides `Route.screen` to leave it out.

## Menus and hints

- A tap on an album, artist or playlist doesn't ripple (cards with `indication = null`, rows with
  `ItemRow`'s `ripple = false`, search suggestions and the album page's artist name too); songs
  keep it (maintainer, 2026-11-15).
- Menus of list items open by long-press; rows have no trailing ⋮ (more) button. The pressed row
  lifts out of the list and hovers above the bottom sheet as a card, and the sheet's first button
  row is its header with no divider (`SongMenu.kt`). Menus for albums, artists and playlists reuse
  this pattern. Ask before changing the gesture.
- A new `SongItem` option that changes how the row looks goes into `SongMenuRequest` too, or the row
  lifted above the menu draws without it.
- Selection menus put the check mark **before** the label; unchecked rows keep an empty 24dp
  `leadingIcon` so labels line up.
- Hint text that names a button shows its icon inline (`appendInlineContent` +
  `InlineTextContent(Placeholder(1.2.em, 1.2.em, TextCenter))`, see `LyricsPage.kt` `Message`).
