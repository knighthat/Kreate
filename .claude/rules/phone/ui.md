---
paths:
  - "android/src/main/kotlin/**/ui/**"
---

# UI conventions

Strings: `strings.md`; previews: `previews.md`; covers: `covers.md`; full player: `player.md`;
config sheets: `sheets.md`; sorting, filtering and search:
`lists.md`; view models: `view-models.md`; charts: `.claude/docs/phone/charts.md`.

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
  Music, OpenSubsonic and Jellyfin logos are the maintainer's choice and the trademark risk was discussed:
  don't raise it again or swap in a generic icon unless asked.
- The mini player is an overlay: on a screen that shows it, the content runs down to the bottom of
  the mini player (under it, and under the bar below it) and ends with room for it as bottom
  content padding, so the last item scrolls clear and swiping the mini player away leaves no empty
  band. Never pad around it from outside: pad only for the rest of the bottom bar
  (`MiniPlayerSpace.outside`) and end the lists with `MiniPlayerSpace.inside` as content padding
  (`DetailScaffold` and `HomeScaffold` add it to the padding they hand their content).
  `PlaybackMiniPlayer` measures into the `MiniPlayerSpace` it's given. A page that scrolls but is
  not
  a lazy list (forms, `verticalScroll` columns) is a `ScrollingDetailScaffold` (or
  `Modifier.scrollUnderBars(padding)`
  where it can't be one, `MiniPlayer.kt`), which puts the bottom of that padding inside the
  scrolled content, never `.padding(padding)` before a `verticalScroll`, which clips the page above
  the mini player. Centered loading and error notices may stay inside the
  whole padding.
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

## Dialogs

- Dialogs are `KreateDialog` (`KreateDialog.kt`), never Material's `AlertDialog`. Portrait: title,
  body, then the buttons one per row aligned to the end (maintainer, 2026-12-10). Landscape: the
  title on top, the body on the left, the button column at the bottom right. The title row is
  `icon`, `title`, `trailingIcon`; a dialog that only adjusts values (the player's Sound and
  Background) has a `ResetButton` as `trailingIcon` and no Close button. A body of two groups
  uses `SplitInLandscape`; a body with a `LazyColumn` passes `scrollable = false`, any other
  body must not scroll by itself.

## Permissions

- A button asking for a runtime permission launches the request first and opens the system's
  settings only when the denial comes back without a prompt (within `NO_PROMPT_MILLIS`,
  `rememberListen`, the wizard's `PermissionItem`). Never decide beforehand from
  `shouldShowRequestPermissionRationale`: it is `false` before the first request too.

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
