---
paths:
  - "tv/**"
---

# KreateTV (`:tv`)

## Look

- No filled backgrounds and no primary color to show selection. Unselected icons and text are
  dimmed (`onSurface` at `UNSELECTED_ALPHA`), selected ones are plain `onSurface`, and the item with
  the cursor gets an outline. Buttons only get an outline on focus (`ActionButton`). Switches use
  the surface's own colors, not the primary. Quick action buttons (`QuickActionButton`, over a
  detail page's list) are the exception: a dimmed icon that grows its label like a top tab and
  fills in (`onSurface` behind, `surface` text) while it has the cursor.
- Only the item with the cursor grows (the top tabs' text expands sideways); nothing else enlarges
  on focus.
- Never the system keyboard: text is typed on `OnScreenKeyboard` into display-only boxes. Pick the
  `KeyboardLayout` for what is typed (`ADDRESS` for web addresses). Google's sign-in page is the
  only exception, it's a web page.

## Navigation

- Settings isn't a route: `SettingsModal`, a `Dialog` panel sliding in from the end (window
  animation and dim off, its own scrim). A screen it opens is pushed once the panel has slid out.
- Only a tab's screen has the top bar. Screens opened from settings, and the album, artist and
  playlist pages (`Detail`), take the whole screen inside the overscan padding, and Back pops them.
- A detail page wraps the phone's route (`Detail(page)`) and reads the phone's view model through
  `routeViewModel`; a route without a TV page (`hasTvPage`) isn't opened. It follows the phone's
  landscape layout per kind (album shade, playlist blurred cover, artist full picture): a header
  pane at the start that never takes the cursor, and the content beside it on `surfaceDim`: quick
  actions on top, the description box (opens a scrolling dialog), then the list. Unlike the phone,
  the description sits in the content, not the header pane.

## Scope

- The TV app never runs in the background: no system notifications (`Notifier` without
  `SystemMessages`), no sleep timer, no local-media scan or loudness workers, no downloads or song
  caching. Don't bind `DownloadNotifier`, `SleepTimerNotifier` or `LocalScanNotifier` there.
- Sources have no on/off switches on TV: signing in turns the source on.
- TV-only texts go in `tv/src/main/res/values/`; texts the phone has too belong in `:composeApp`
  (`strings.md`).
