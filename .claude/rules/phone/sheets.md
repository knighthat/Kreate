---
paths:
  - "android/src/main/kotlin/**/ui/**"
---

# Config sheets

What goes in a screen's sheet for sorting and filtering: `lists.md`.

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
- A sheet's row of quick action buttons (a `ConfigSheet`'s `actions`, the song and collection
  menus' rows) holds at most 4 buttons; the less used ones beyond that go under it as
  `ConfigEntry` rows with `menu_*` labels. A Delete all row goes last of the entries (`ConfigSheet`
  's `lastEntries`), still above the toggles (maintainer, 2026-11-16, toggles moved
  under it 2026-11-26).
- A quick action button's label is a single word ("Play", "Shuffle"), two only where one wouldn't
  be clear ("Add next", "Add last"); what it does goes in its `description`, a `semantic_*` string
  read by screen readers ("Add songs to end of queue"), left out only when the label says it all
  (maintainer, 2026-11-29).
- Menu sheets (every `ConfigSheet`, the song and collection menu) open halfway when taller than
  half the screen, the rest a drag up; never `skipPartiallyExpanded` (maintainer, 2026-11-16).
