---
paths:
  - "tv/**"
---

# KreateTV (`:tv`)

## Look

- Always `ThemeMode.DARK` (white on black), with no theme setting: `Preferences.THEME_MODE` isn't
  read on TV (maintainer, 2026-12-04). Contrast stays a setting.
- No filled backgrounds (but for a choice's selected row, below) and no primary color to show
  selection. Unselected icons and text are
  dimmed (`onSurface` at `UNSELECTED_ALPHA`), selected ones are plain `onSurface`, and the item with
  the cursor gets an outline. Buttons only get an outline on focus (`ActionButton`). Switches use
  the surface's own colors, not the primary. Quick action buttons (`QuickActionButton`, over a
  detail page's list) are the exception: a dimmed icon that grows its label like a top tab and
  fills in (`onSurface` behind, `surface` text) while it has the cursor.
  The player's Repeat and Shuffle are another exception: their icon and label turn `primary`
  while the mode is on (Repeat One/All, Shuffle On), cursor or not (maintainer, 2026-12-01).
- A button that can't be used is grayed out and the cursor skips it, never a dimmed button that
  takes the cursor and does nothing. One that turns off while it has the cursor hands it to a
  neighbour first (the player's previous/next give it to Play), or the cursor is lost.
- Picking one of several values, or a question, happens in a panel sliding in from the end
  (`SideModal`), never a centered dialog; the selected value's whole row is filled (faint
  `onSurface`, `SelectableRow`), without radio buttons or check marks (maintainer, 2026-12-01).
- Only the item with the cursor grows (the top tabs' text expands sideways); nothing else enlarges
  on focus.
- Never the system keyboard: text is typed on `OnScreenKeyboard` into display-only boxes. Pick the
  `KeyboardLayout` for what is typed (`ADDRESS` for web addresses). Google's sign-in page is the
  only exception, it's a web page. A hardware keyboard types into the same boxes: the screen's root
  takes `hardwareTyping` with the same typing and backspace as its on-screen keys. The keyboard's
  Enter runs the screen's action where it has one (Next or Sign in; not Search, where it presses
  what has the cursor); the D-pad's center keeps pressing.

## Navigation

- Settings is a route (`Settings`) in two panes: the pages' names at the start and, wider, the
  selected page. OK on a name shows its page; only Left and Right change panes; Back returns from a
  row to its page's name, then leaves. Coming back from a screen a row opened, the cursor is on that
  row.
- Coming back to a screen, the cursor is on the item that opened the other one
  (`rememberFocusReturn` and `target`), not on the screen's first-visit target.
- Only a tab's screen has the top bar; search results (`SearchResults`) count as the search tab's
  and lay out like Home (rail + pages). Settings, the screens opened from it, and the album, artist
  and playlist pages (`Detail`), take the whole screen inside the overscan padding, and Back pops
  them.
- The player (`Player`) is a full-screen route: starting a list (a song row or card, Play all,
  Shuffle) opens it through `LocalOpenPlayer`. With background playback on, the top bar's mini
  player (after the tabs, set apart) reopens it; off, there is nothing to reopen, the queue is gone.
- A detail page wraps the phone's route (`Detail(page)`) and reads the phone's view model through
  `routeViewModel`; a route without a TV page (`hasTvPage`) isn't opened. It follows the phone's
  landscape layout per kind (album shade, playlist blurred cover, artist full picture): a header
  pane at the start that never takes the cursor, and the content beside it on `background`: quick
  actions on top, the description box (opens a scrolling dialog), then the list. Unlike the phone,
  the description sits in the content, not the header pane.

## Scope

- The TV app never runs in the background: no system notifications (`Notifier` without
  `SystemMessages`), no sleep timer, no local-media scan or loudness workers, no downloads or song
  caching. Don't bind `DownloadNotifier`, `SleepTimerNotifier` or `LocalScanNotifier` there.
  It plays through its own `PlaybackService` (a plain `MediaSessionService`, Media3's own media
  notification only) on the phone's player: `playbackCoreModule` and `SessionListeners` are shared,
  songs are streamed (`SongCaches.streamingOnly`). Closing the app (Back out, removing its task)
  always stops the music, empties the queue and releases the player, whatever the setting.
  Background
  playback (`TV_BACKGROUND_PLAYBACK`, off by default): off, leaving the player screen or the app
  with Home stops the music and empties the queue, so no media button resumes it; on, both keep
  playing. Off, a start after the app was killed (the TV losing power, a crash) deletes the saved
  queue instead of restoring it, so nothing is left for a media button either.
- Sources have no on/off switches on TV: signing in turns the source on.
- TV-only texts go in `tv/src/main/res/values/`; texts the phone has too belong in `:composeApp`
  (`strings.md`).
- Password and secret fields on TV are masked and have a Show button too (`ui.md`, Components).
