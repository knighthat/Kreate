---
paths:
  - "android/src/main/kotlin/**/ui/**"
  - "composeApp/src/*/kotlin/**/ui/screen/**"
---

# Sorting, filtering and search of lists

Sheet layout (button rows, toggles): `sheets.md`.

- What narrows a home tab's, Downloaded's or a playlist page's list is a chip of three states
  (`RequirementChip`: neutral → must have → must not have), not a toggle; songs get theirs from
  `SongFilterChips`. Playlist pages have source chips on the app's playlists only; a YouTube
  playlist asks to load the rest before a chip applies (maintainer, 2026-11-29). Those sheets have
  no section headers: source chips and the other chips share one wrapping row, sources first, with
  a space only below it (maintainer, 2026-11-29). History and Statistics keep their headers.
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
