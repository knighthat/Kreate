# File index: `:android` ui/screen/

Paths are relative to `android/src/main/kotlin/me/knighthat/kreate3/`; checked against the tree on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

ui/screen/

- `KreateApp.kt` — top-level scaffold: bottom bar, Navigation 3 `NavDisplay` entry → screen mapping,
  MiniPlayer; with an `AppUpdater` (github, patreon) calls `checkOnOpen` on every start and shows
  `update/UpdateDialogs.kt` (Available: notes, Download & install / Ignore this version / Close;
  Downloading/Installing: progress dialog that can't be closed, opens the system's confirmation;
  Failed: reason + Close; a settings check's answer as a snackbar, a refusal's with its button).
  `Route.hasMiniPlayer` puts the
  mini player at the window bottom; a screen with its own
  bottom bar (Search, SearchResults) must opt out there and draw `PlaybackMiniPlayer` above its bar
  itself, or the mini player lands under that bar.
- player/`SongReaction.kt` — `rememberSongReaction(item)`: like/dislike state of a song (player,
  song menu) from `UserSongRepository.find`, toggles write `liked_at` on the global scope
  (OpenSubsonic songs through `OpenSubsonicLibrary.react`, which stars them; a failed star is taken
  back and posted to `LocalNotifier`). A song not in the library shows neutral and is added on its
  first reaction (`SongStore` first); `null` (buttons off) only while the lookup loads or the item
  has no origin. A dislike also calls `PlaybackController.remove(items)`.
- `SetupWizardScreen.kt` — first-run wizard (permissions, import, a sign-in page for YouTube
  Music/OpenSubsonic (a switch row each with its quality sliders; a Kreate zip's server address is
  read from the staged backup and filled in; self-signed certificate dialog), ToS; sign-in keeps
  secrets at once, address/switches/quality go to `KreateActivity` as extras and are written after
  the restore; a migrated (old app) import still gets the quality sliders, a Kreate zip only the
  sign-in rows;
  `setupCompletedFile`.
- details/ — `AlbumDetailsScreen.kt` + `AlbumDetailsViewModel.kt` (album menu's Details: best match
  of a MusicBrainz release-group search by title + artist, no search picker),
  `SongDetailsScreen.kt` + `SongDetailsViewModel.kt` (song menu's Details: the kept
  `user_song.music_brainz_id` fetched again, else `MusicBrainz.identify`; header, facts (length,
  first released, ISRCs, genres, id opens musicbrainz.org), releases; search button = "Find the
  recording" dialog listing matches, a tap shows and keeps one; every fetched id is kept on the
  global scope when the song is in the library, else a "not kept" hint).
  `ArtistDetailsScreen.kt` + `ArtistDetailsViewModel.kt` (artist menu's Details: best match of
  `MusicBrainz.identifyArtist` by name, nothing kept; facts (type, area, born/formed, died/dissolved
  by type, aliases, genres, ISNI, id), links (url relations, own site first); search button = "Find
  the artist" dialog, a pick shows that artist for the page's life). Shares `Notice`, `Message`,
  `SearchHint`, `Fact` with `SongDetailsScreen.kt`.
- account/ — `LegacyDownloadsScreen.kt` (+ `LegacyDownloadsViewModel.kt`: the old app's downloaded
  songs looked up as they load, tap = pick with a green check over the cover, Clear all / Select
  all, leaving downloads the picked ones, none is fine;
  `LegacyDownloadsDialog` is shown by `KreateApp` while `LegacyDownloads.pending` has ids).
  `AccountScreen.kt` (the profile button's page: rows open History, Statistics, Liked,
  Disliked,
  Downloaded, and Switch profile starts `ProfilesActivity`). `DownloadedScreen.kt` +
  `DownloadedViewModel.kt` (the active user's whole downloads from `UserSongRepository.downloaded`,
  sorted by `DownloadedSort` (`DownloadedOrder.kt`), kept to `DownloadsOverview.files`, row
  `trailing` = size · quality; storage header =
  `StorageUsage`
  of this user's and all users' bytes against `MEDIA3_DOWNLOAD_SIZE`; In progress section shows the
  running downloads and the next in line (else the first one), its See more opens the rest; the
  bar's `ConfigButton` opens
  `DownloadedSheet` (`ConfigSheet`): Play, Shuffle, Add next, Add last, source chips and a
  Disliked chip (`sheetFilters`), a Delete all row at the end (confirm, only what's shown); a
  `FilterField` item above the songs (where
  the chips were, in memory by `MediaItem.matches`, Play and Delete all take only what it
  finds) (`UserSongRepository.downloaded` includes
  disliked songs, left out by default, marked with a thumb when shown); the newest/oldest button
  stays
  in the bar; tap plays the list from the song;
  nothing kept). `DownloadQueueScreen.kt` + `DownloadQueueViewModel.kt`
  (every unfinished download in the order asked for, failed last: state over the darkened cover
  (ring + percent, hourglass, faded ring + pause, warning), `UnfinishedRow.status` above the title
  (bytes of total, "Nth in line" for the first 5, "Paused at x%", the failure reason in the error
  color), tap pauses/resumes/retries, only Cancel at the end, no badges here; waiting-for line;
  `UnfinishedItem`, `WaitingLine`, `unfinishedActions` are shared with Downloaded, whose view model
  extends this one; flows stop 5 s after the screen, `WHILE_SHOWN`).
  `LikedScreen.kt` + `LikedViewModel.kt` (paged `UserSongRepository.liked`, sorted by
  `SongListOrder`, trailing
  time, `ListOrderButton` (tap turns the order around, long press opens `SortSheet`), tap plays the
  song alone; the bar's
  `ConfigButton` opens a sheet with Unlike (all shown) and source chips (`sheetFilters`); a
  `FilterField`
  under the bar (where the chips were, hidden while nothing is liked) narrows the list, Unlike all
  and the empty text (`LikedViewModel.search`); confirm dialog
  with a line per YouTube/OpenSubsonic
  among the songs affected, one song at a time via `reactToSong`, one `unlikedMessage` with Undo).
  `SongReactions.kt` (`reactToSong`, shared with Disliked). `relativeTime` and
  `removedReactionMessage` live in `DislikedViewModel.kt`.
  `DislikedScreen.kt` + `DislikedViewModel.kt` (paged
  `UserSongRepository.disliked` sorted like Liked, each row's `trailing` says how long ago it was
  disliked; a
  `FilterField` under the bar like Liked's (`search`, also for Undislike all); the bar's
  `ConfigButton` opens a `ConfigSheet` with source chips (only sources with dislikes) and
  Undislike (all shown; confirm dialog, only what's shown while filtered, one song at a time, then
  one
  message from
  `undislikedMessage`: done, the reason, or counts with failures; the song menu's Dislike takes one
  back); the newest/oldest button stays in the bar; tap plays the song alone; undislikes go through
  the song's source like the song menu, on
  the app scope; nothing is kept). `StatisticsScreen.kt` + `StatisticsViewModel.kt`
  (Config opens `StatisticsSheet`: source chips and All time / This month / 3 months / 6 months /
  This year presets (`StatisticsPeriod.range`) plus a calendar, as `StatisticsFilter`, nothing kept;
  the bar's subtitle names the days (`periodText`, `DateUtils.formatDateRange`, "All time" for all);
  summary
  tiles with the change against last month up to the same day (`monthToDate`, This month only), top
  5 songs with minutes, 3 albums, 10 artists, time per source;
  songs open `SongStatisticsScreen.kt` + `SongStatisticsViewModel.kt`, albums and artists
  `GroupStatisticsScreen.kt` + `GroupStatisticsViewModel.kt` (one of each per `AlbumStatistics`/
  `ArtistStatistics` route: header opening the real page, numbers, charts, top 10 songs opening
  theirs), all of all time), `ListeningCharts.kt` (`ChartBar`, `ListeningCharts`, built from plays
  by day/week/month, hour, weekday), `StatisticsDetail.kt` (parts the three detail screens share:
  charts section, `NumberLines`, `MinutesText`, `playDate`, preview charts), `StatisticsCharts.kt`
  (`TimeColumnChart`: Vico columns with a tap marker, every column labeled for Vico;
  `ArtistColumns`: Compose columns by time under `Thumbnail` avatars, a crown on the first, a
  `timeTicks` time axis with grid lines; `SourcesPie`: Vico donut + legend, a lone origin drawn as
  two halves to dodge Vico's filled full ring). `HistoryScreen.kt` + `HistoryViewModel.kt`
  (paged `HistoryRepository.plays` over `HistoryBuckets.spans()` clipped to the range, large
  pages; every play is a `HistoryRow` with its time in `SongItem`'s `trailing`, the day too with
  a range; `insertSeparators` adds `HistoryHeader`s, sticky, with a `ListItem` whose subtitle is two
  lines: plays · songs, then time
  summary from `periodSummaries` and Play/Play next/Add to queue, none while a range is picked; tap
  plays from
  that play on in its group (`songsFrom`); while the first page loads, placeholder groups (Today,
  Yesterday, This week, 1 week ago, 3–10 `ItemRowPlaceholder`s each, header buttons off); menu adds
  Delete from history (that play); top bar:
  newest/oldest toggle and Config, which opens `HistorySheet` (a `ModalBottomSheet`: Play,
  Add next, Add last, Shuffle as a row of `LabeledIconButton`s (labels hidden
  while Icon only), origin chips and date presets with an inline
  `DateRangePicker` from
  `FilterSheet.kt`, each applied at once); nothing is kept, the
  page opens unfiltered and
  newest first; entries carry the `query` they came from, keys use it and the list goes to the top
  when it changes; no Clear history (Data settings has one); paused banner with Resume),
  `HistoryGroups.kt` (`HistoryBuckets`: Today, Yesterday, days to 6, weeks to a month, months to a
  year, years up to 50; `spans()` gives each bucket's time span; `HistoryRange` as picker UTC days,
  presets). `FilterSheet.kt` (the sheets' filter parts: History's and Statistics' `SheetHeader`,
  `OriginFilter` (a Source header over the chips of an `OriginChoice`) and `DateRangeFilter` with
  `RangePreset` chips and an inline `DateRangePicker` up to today; `sheetFilters` (a
  `ConfigSheet`'s `filters` without headers: the source chips and the other chips in one row, a
  space below, `null` with neither: the home tabs, Liked, Disliked, Downloaded)).
- home/ — `HomeScaffold.kt` (`ScrollToTopOnOrder`, `KeepAtTopOnInsert` for the grid tabs; collapsing
  title/toolbar, `contentPadding` added to its bars'; the
  toolbar's `ConfigButton` opens the tab's `sheet`, `actions` sit before it, a `search` bar
  (`FilterField`) fills the room left of them; no chips, every tab's are in its sheet),
  `Home{Songs,Albums,Artists,Playlists}Screen/ViewModel.kt` (each tab's `ConfigSheet`: Songs play
  all/shuffle/play next/add to queue + a Recognize song entry (`onRecognize`, the dialog from
  `KreateApp`; `null` hides it in foss; grayed with "Disabled in settings" while `SHAZAM_ENABLED` is
  off), a `FilterField` in every tab's toolbar (`search`: a `SearchText` in each view model, passed
  as `query` to the repository's `all`/`count`/`random` and matched against the live items with
  `MediaItem.matches`; Playlists also filters the placeholders of just-made YouTube playlists, not
  the ones being imported), filter chips above the entries in every tab's sheet (`sheetFilters`:
  source chips, only with 2+ sources:
  off → shown → excluded → off, `HOME_*_EXCLUDED_ORIGINS`, Auto's tabs follow them; Songs: a filter
  change jumps the list to the top, `ScrollToTopOnFilter`); Songs' search bar narrows the list
  and its quick actions to title/artists/album matches (`HomeSongsViewModel.query`,
  `UserSongRepository.all/list(query)`, kept while the tab is in the back stack); chips Disliked
  (must not have at first), Cached, Downloaded (`SongFilters`, never must have on both of the last;
  cache/download from `SongDownloads.songs`; while either isn't neutral the tab shows the whole list
  `HomeSongsViewModel.storageSongs`, from `UserSongRepository.observeList`, instead of the
  pages), Download toggle (`DownloadCoverOverlay`, page state); Albums
  open random, play random (songs via
  `AutoLibrary.songsOf`) + Bookmarked chip; Artists open random + Followed chip (live items by their
  `isBookmarked`/`isFollowed`); Playlists open random, play random (new playlist is a
  a `Create playlist` entry in the config sheet; every home tab has a `ListOrderButton` in the
  toolbar: tap turns the order around, long press opens `SortSheet`, prefs `HOME_<TAB>_SORT`/
  `_REVERSED`); list entries
  "Import from file" (a
  CSV picked with SAF, "Look up songs again?" dialog when it has YouTube songs, "Search for the
  songs?" (playlist name field, Search/Cancel stacked; `answerSearch`) when it is an Exportify file
  (`pendingImport`, both with a
  `searchTime` estimate),
  `PlaylistImporter` on the app scope, result as a message); + Monthly chip (grayed out unless local
  playlists exist and show); filters live in the view model, kept while the
  tab is in the back stack),
  `CreatePlaylistScreen/ViewModel.kt` (route `CreatePlaylist`, from the Playlists tab and the song
  menu's picker: a bottom bar item per place a playlist can be made, a sliding page each, no
  swiping, Local default; YouTube Music takes a
  description and who can see it, OpenSubsonic a description and public, Local pin; places that
  are off or signed out have no item; with a song only Local and the song's own source),
  `OriginFilter.kt` (`OriginChoice`: shown + excluded origins, `next` off → shown → excluded → off
  (TV's chips skip excluded), `keeps`, `choices`; used by every source filter. `OriginFilter`: a
  home tab's choice kept in its two preferences),
  `LiveItems.kt` (live items appended after DB items; `awaitFirstFetch` holds a tab's first list up
  to 1 s while a source syncs; `pull` = the user's pull to refresh). Pulling
  a home tab refetches its live items; Songs syncs both libraries now (`refreshNow`, past the time
  gate).
- detail/ — `AlbumDetail.kt` (`AlbumDetailScaffold`: header in a tone-30 shade of the cover's color
  (`rememberCoverSeed`), cover at the start with badges, ALBUM, name, `ArtistLine` (tap opens the
  artist), song count + length beside it, the description under them (name at most 2 lines). The
  header (`TintedHeader`, a custom `Layout`) is pinned over the list, which starts under it and
  scrolls behind its bottom fade; scrolling up first shrinks it (`NestedScrollConnection`, the list
  moved up with it by a `layout` offset, so even short lists shrink it): cover 136 → 56dp, badges,
  name and description fade out, ALBUM slides down over the name and stays beside the small cover,
  the bar (transparent over the shade) fades in the name
  with the badges under it; it grows back once the list is at its top. The cover grows from the
  album card (`rememberSharedPicture`, same shape) with the card's cover standing in, the rest fades
  in
  after it (`rememberContentsAfterPicture`). The bar has a `QueueActionButton` before ⋮, its action
  `Preferences.ALBUM_PAGE_ACTION` (read by the album screens, off without songs). `AlbumMenu`:
  Play / Bookmark / Share buttons, Shuffle /
  Play
  next / Add to
  queue / Go to artist / Statistics rows, then toggles: Reorder (long press: reset) for device
  albums, Download (`DownloadCoverOverlay` in the track numbers' place; not for device albums).
  `albumArtistRoute`: the credited artist the album names, else the first song's first. Used by the
  three album screens; tracks numbered by position.),
  `PlaylistDetail.kt` (`PlaylistDetailScaffold`: the playlist's picture (moving in from its row,
  `pictureKey`; remote pages show the row's name and picture until they load), else a 2 × 2 grid of
  its
  song covers (`songCovers`, `CoverGrid`), the first alone with fewer, a playlist icon with none,
  framed on a blurred copy that fades into the page; origin badge, name, owner (YouTube author),
  count · length (YouTube's own "35 tracks • 1 hour" from the page), a `PlaylistOrderButton` before
  ⋮ flipping the songs (`PLAYLIST_REVERSED`; local and OpenSubsonic, not while editing, the header
  keeps the playlist's start), two buttons picked in the
  General settings (`LocalPlaylistButtons`, default Play + Shuffle; Share, Play next, Add to queue
  too); bar
  see-through, then the blurred cover under a scrim with name + count · length once the name scrolls
  under; pages wrapped in `CoverTheme` (picture, else first song cover); the app's playlist counts
  every song again when its paging refreshes (`totals`). `PlaylistMenu`: Add next / Add last /
  Save / Share
  buttons, move / remove toggles (remove not for monthly playlists; the sheet stays open, a spinner
  on the one a server playlist waits for), Search bar toggle (`searching`, the app's playlists only:
  `LocalPlaylistDetailViewModel.searching`/`search`, a
  `FilterField` item under the header's buttons, off at first and never stored, emptied when hidden,
  hidden and grayed while reordering; the header keeps the whole playlist's count and covers),
  filter chips (`filters`, `sheetFilters` + `SongFilterChips`: Disliked, Cached, Downloaded on all
  three pages, source chips on the app's playlists; taps and quick actions take what's listed; all
  grayed while moving songs, Disliked also while a server playlist is edited; the app's playlist
  lists `storageSongs` whole while Cached or Downloaded is picked, the live pages their `found`;
  YouTube's chips look off until every part is there and ask first (`LoadPlaylistDialog`, Yes loads
  the
  rest and the tapped chip moves, No moves it on the loaded songs and stops scroll fetching),
  starting over when the playlist is fetched again),
  Download
  toggle (`DownloadCoverOverlay` over the covers, page state; off while a mode edits, a mode turns
  it off), Export playlist (the
  app's
  playlists only, `exportId`, spinner while its songs load) and Delete playlist (asks first, monthly
  ones too) as rows for the app's playlists. `EmptyPlaylist`. Used by
  the three playlist screens). OpenSubsonic playlists reorder and remove songs on the page
  (`arranging` in the view
  model) and send the edits once, on turning the mode off or from the leave dialog
  (`rearrangePlaylist`); moves and removals (with Undo) are made on the
  page and sent together; Delete playlist (`deletePlaylist`) asks first and waits for the server,
  `PlaylistEdit.kt` (state of editing a server playlist's songs: `arranging`, mode, `save` with a
  `PlaylistChanges`, `delete`; used by the OpenSubsonic and YouTube playlist view models),
  `PlaylistEditing.kt` (its page side: `PlaylistEditState`/`Actions`, `rememberPlaylistEditing` with
  the reorderable rows and the Undo, leave and delete dialogs). YouTube playlists of the user
  (`editable` from the page's editing header) fetch every part first, then send removals in one
  request and moves one by one (`moves`, fewest moves),
  `ArtistDetail.kt` (`ArtistDetailScaffold`: the artist's picture over 40% of the screen
  under a see-through top bar shaded from the top (name, under it the origin badge or a
  `subtitle` in its place, YouTube's monthly audience; ⋮), the `description` the list's first item
  (a placeholder while `descriptionLoading`); beside the list it sits under the name at the bottom
  of the picture, which blurs while it is expanded (`DetailDescription.onExpandedChange`); the
  list starts under the picture and
  scrolls over it, see-through, fading out over 32dp under the bar (`fadeTop`, a `DstIn` mask); the
  picture fades into its `BlurredCover` as the list goes up, fully blurred once the list's top
  reaches the bar. A `QueueActionButton` before ⋮ does `Preferences.ARTIST_PAGE_ACTION` (read by
  the artist screens, off without songs). `ArtistMenu`: `ConfigSheet` with Play / Follow / Share
  buttons, Shuffle / Play
  next / Add to queue / Details / Statistics rows; used by all three artist screens; the header
  grows from the card (`rememberSharedPicture`) with the card's picture standing in while the large
  one
  loads),
  `SidePanes.kt` (pages 600dp wide and wider than tall, `isSideBySide`: the album, artist and
  playlist scaffolds put their header in a pane at the start, 40% of the width, at least 280dp,
  and the list beside it under a bar with the page's buttons; `SidePanes`, `HeaderPaneColumn`
  (centered, scrolls when taller), `HeaderPaneBar` (back, optional title: `HeaderPaneTitle`, the
  name over source
  icon · details; album pane: `rememberCoverShade` fill, cover, explicit badge, artists,
  description; playlist pane: blurred picture toned to the page, cover, owner, no header buttons),
  `ListPaneBar` (wide pages put Play / Shuffle / Play next / Add to queue
  there, `ListPaneQueueButtons`, and their ⋮ sheets leave those out, `LocalQueueButtonsInBar`),
  `headerPaneCover`; each
  scaffold builds what it shows once, `AlbumContent`/`ArtistContent`/`PlaylistContent` plus its bar
  `actions`, and hands it to `Vertical…Layout` or `Horizontal…Layout`),
  `DetailScaffold.kt` (`OpenedItem` / `SavedStateHandle.openedItem()`: the name and picture of the
  card an artist or album was opened from, shown until the page has its own; optional `subtitle`
  under the title; `contentPadding` added
  to the bar's; lists take its padding as content
  padding), `EasedFade.kt` (`drawEasedFade`, `fadeCurve`/`softFadeCurve`: curved fades drawn in
  two-stop pieces), `DetailHeader.kt` (`DetailHeader`, unused since the redesigns;
  `DetailDescription`;
  `AlbumTrack` (track number in
  the cover's place, a download button there while `downloadButtons`), `DiscHeader`,
  `Resources.albumSummary`, `Resources.songCount`,
  `Resources.totalLength`,
  `ArtistLine`; `DetailDescription`
  takes colors), `LiveDetail.kt` (
  `LiveDetailViewModel` (state re-filtered by `dislikedIds` through each subclass's
  `withoutSongs`), `LiveState`, `LiveSectionRow`, `LiveDetailScreen`, `LiveStatus` (spinner or
  failure + retry, alone)),
  `ShareAction.kt` (`rememberLinkShare`/`LinkShare` behind `ShareAction` and the artist menu's
  Share,
  OpenSubsonic share link on demand),
  `SourceToggle.kt` (bookmark/follow kept by a source: flips at once, sent in tap order on the app
  scope, flipped back with a message on failure; `serverFailure`/`youTubeFailure` texts);
  `EditItemScreen.kt`/`EditItemViewModel.kt` (routes `EditSong`/`EditAlbum`/`EditArtist` from the
  song
  menu and the ⋮ of the six album and artist pages: title/name, artists (one per line) and picture
  as
  the user's overrides of the shared values, a song's playback range (`ThinRangeSlider` in whole
  seconds, times under it, `clipOf`), "Use original" per field, Reset/Apply in the top bar,
  leaving asks; a remote item not stored yet is fetched when the screen opens and stored, with the
  override, only on Apply; `EditablePicture` is the pencil-over-picture shared with the playlist
  screen),
  `EditOnlinePlaylistScreen/ViewModel.kt` (route `EditOnlinePlaylist`, from the ⋮ of the YouTube and
  OpenSubsonic playlist pages the user may change: name, description, visibility, sent to the
  source on Apply, nothing stored on the device; the picture is shown, never changed),
  `EditPlaylistScreen/ViewModel.kt` (route `EditPlaylist`, from the local playlist page's menu:
  name,
  pin and picture (device file copied to `CoverFiles.custom`; a pencil over the picture opens the
  picker) kept in memory as a
  `PlaylistDraft` until Apply; Reset; leaving with changes asks, `PlaylistLeaveDialog`),
  `{Local,OpenSubsonic,YouTube}{Album,Artist,Playlist}DetailScreen/ViewModel.kt` (album screens
  have Bookmark, artist screens Follow: local columns, the server's star, YouTube's library save /
  subscription, or local columns while signed out of YouTube; the album screen of a `LOCAL`
  album (not stored remote ones, they keep the server's order) has Reorder in `AlbumMenu`: the whole
  album loaded in `arranged`, `DragHandle`s where track numbers would be, a drop calls
  `moveInAlbum` serialized by a `Mutex`, like the app's playlists; a long press on Reorder asks to
  reset to the album's order; `tracks` = every song at once for the header's count, length and
  artist; the OpenSubsonic artist page is ready after `getArtist`, its `topSongs` (`TopSongs`) and
  `description` load after it as their own `LiveState`s with placeholders meanwhile, a failure
  leaves the section out; the YouTube artist page shows placeholders until its one answer);
  `YouTubeMoreScreen/ViewModel.kt` (grid behind "See more");
  `OpenSubsonicArtistSongsScreen/ViewModel.kt` ("Songs by", its bar over the artist's blurred
  picture, passed in the route (`DetailScaffold`'s `barPicture`), the page in its colors
  (`CoverTheme`); its bar's `ConfigButton` sheet has
  the Search bar and Download toggles; the search bar (`searching`, off at first, never stored) is
  an item under the queue's buttons, `shown` filters the fetched songs in memory
  (`MediaItem.matches`) for the list and its actions; every song of a server artist, behind "See
  more" of
  the artist screen's 10 top songs: `getTopSongs` filled from `search3`; Play/Shuffle there start
  a random top song at once and the rest follow, `rememberQuickQueueActions` +
  `PlaybackController.follow`).
- player/ — `PictureInPicture.kt` (Koin singleton `PictureInPicture`: window open, lyrics page open,
  timed lyrics, published by `FullPlayer`; `PictureInPictureView`, drawn over the app by `KreateApp`
  while open: `SyncedLyricsList` or the cover), `StatsForNerds.kt` (technical details of the
  song playing in place of the cover while `StatsForNerdsSwitch` (Koin, not stored) is on,
  switched at the end of the player's ⋮ song menu), `PlayerSheet.kt` (full player sheet:
  anchoredDraggable over the window, nested scroll
  lets lists drag it down; pager of Player/Lyrics/Queue tabs at the bottom over the blurred cover,
  indicator on top with a full-width track; no collapse button; its own `MessageHost` above the
  tabs, the app's is under the sheet; on wide windows (`isSideBySide`) `NowPlayingPane` (whole
  cover, left out when too short, controls and Player buttons) at the start and Lyrics/Queue
  beside it, opening on Queue, over the blurred cover without the fade; `FullPlayer` keeps the
  state and pages, `VerticalPlayer`/`HorizontalPlayer` lay them out), `LyricsPage.kt`
  (loads through `loadLyrics` of `:composeApp`'s `LyricsLoading.kt` once any part of it is on
  screen, rules in `.claude/rules/common/lyrics.md`; `LyricsRequest` for bar picks,
  `LyricsControls` hoisted per song in `FullPlayer`, text scaled via `LocalDensity.fontScale` ×
  `LYRICS_TEXT_SIZE`), `LyricsButtons.kt` (lyrics bar: source menu with the imported file's row,
  Import from file… and
  Remove imported lyrics, search dialog, timing menu, text size stepper, copy), `LyricsImport.kt`
  (`rememberLyricsImport`: file picker → `importLyricsFile` stores the file as
  `LyricsProvider.FILE` lyrics, file name as credit; `decodeLyricsFile` BOM/UTF-8/legacy charset of
  the device language, 2 MB cap, NUL = not text; `removeImportedLyrics`), `PlayerButtons.kt` (Player
  page bar: EQ = system effect panel via
  StartActivityForResult, sound button opening `PlayerSoundDialog`, sleep timer menu with countdown,
  more button opening the song menu via
  `SongMenuHost.openPlaying`), `PlayerDialogs.kt` (`PlayerSoundDialog`: player volume, device
  volume (`AudioManager`), speed and pitch (`PlaybackController.sound`, 25–500 %);
  `PlayerBackgroundDialog`: `PLAYER_BLUR_STRENGTH` / `PLAYER_BLUR_BACKDROP`, opened by holding the
  cover (`onHold`) in `NowPlayingPage` and `NowPlayingPane`; `Blur.scaled`), `QueuePage.kt`
  (`PlaybackController.queue`,
  rows in `shuffledOrder` while shuffled (queue order while its size lags), tap → `jumpTo` and
  remove at `positionOf` (row in queue order, queue index less pending removals when shuffled),
  `FullPlayer` scrolls the list to the playing song's row when the order switches; entries keyed
  `mediaId#n`, `CoverEditMode` (`CoverEdit.kt`) turns covers into
  drag handles (sh.calvin.reorderable, local order, `move` on drop) or X buttons (`remove`);
  `QueueButtons` locate/lock/trash/clear + ⋮ (`MoreSheetButton`: a `ConfigSheet` with the Download
  toggle; `DownloadCoverOverlay` over the covers, `queueDownloads` in `PlayerSheet`, off with a mode
  on or off the page) (clear asks first: `PlaybackController.clear` keeps the
  song playing, or with "Remove currently playing song" checked `stop`, which closes the player);
  while shuffled the lock is `ModeButton(dimmed = true)` and a
  tap posts "Turn shuffle off to move songs", `FullPlayer` leaves REORDER when shuffle turns on).
  The bar under the tabs (`PageButtons` in PlayerSheet.kt,
  `BUTTON_BAR_HEIGHT`) shows each page's buttons, fading with the pager; queue list state and mode
  are hoisted into `FullPlayer`; the mode resets to NONE whenever the pager's current page leaves
  the queue (`.claude/rules/phone/player.md`: leaving a page resets its buttons).
- recognition/ — song recognition: `SongRecognitionViewModel.kt`
  (`RecognitionState` Idle/Listening/Identifying/Found/Failed/Ready; `listen`/`stop` from a hold,
  under `MIN_LISTEN` 8 s too short (snackbar from the tab, red text in the dialog), `MAX_LISTEN`
  16 s stops on its own; `retry` turns Failed or Found into the hold button; `open` shows the hold
  button from the Songs tab sheet's Recognize song entry),
  `SongRecognition.kt` (`rememberListen`: a "Disabled in settings" snackbar while `SHAZAM_ENABLED`
  is off, else
  listens, or asks for RECORD_AUDIO; a denial at the prompt
  posts a snackbar, one without a prompt opens the app's settings; `rememberHoldToListen`: long
  press + haptic, eats the release so the tab
  isn't tapped; `ListenOverlay`: persistent `PlainTooltip` bubble above the Songs tab's icon with
  a small `ListenRing`; a big one in the dialog; the ring draws the `ZONES` red 0–8 s, yellow
  8–12 s, green 12–16 s, dim until reached; `SongRecognitionDialog`, closable only once a result is
  in; Found shows the explicit badge and Play (`play`: first playable YouTube song for
  `searchQuery`, played like a search-result tap per `SEARCH_SONGS_TAP_RADIO`, spinner while
  searching, `notFound` line when none), Show matches (closes, opens YouTube song search results of
  `searchQuery`), View on Shazam (`rememberOpenLink`, stays open), Retry (to the hold button),
  Close). Wired in
  `KreateApp` through `TabBar`'s `itemModifier`/`iconOverlay`; in foss (`BuildConfig.NON_FREE_NET`
  off) there is no view model, a hold only posts `status_not_available_in`.
- search/ — `SearchScreen.kt` + `SearchViewModel.kt` (one swiping row of source chips with faded
  ends, the server's under its name, and input in the bottom bar, no mini player; history,
  YouTube/server suggestions of every kind;
  the screen restores and saves `Preferences.SEARCH_ORIGIN`, falling back to LOCAL while the server
  is off), `SearchResultsScreen.kt` + `SearchResultsViewModel.kt`.
- settings/ — one subpackage per page; shared bits stay at the root: `SettingsScreen.kt` (page
  list, Backup grayed with a note for other profiles, "Become a supporter" except in patreon, then
  Reset to default), `SupporterSheet.kt` (its sheet of Patreon, Liberapay and crypto links) +
  `SettingsViewModel.kt` (`reset`: every `ServiceSignOut`,
  `Secrets.clearAll`, `Preferences.reset`, deletes the profile's fonts, device language when it had
  its own), `SettingsComponents.kt` (`ConfirmSetting`
  (row whose tap asks in a dialog first), SettingsPage (top bar actions + restart-app button with
  confirm
  dialog)/Section, MainSwitch (page-top switch), SettingsSummary (row text: title 1 line, summary
  2), Switch/Choice/Radio/Number/Text settings, Slider setting (`StopSlider`, optional end icons),
  SecondSetting/MinuteSetting/PercentSetting/CountSetting/LufsSetting/PixelSetting (slider rows
  saved on release,
  optional
  summary, dimmed
  while disabled)), `StreamQualitySettings.kt` (Wi-Fi + mobile quality sliders),
  `LibrarySyncSettings.kt` (per-section sync/show switches of a
  source); both, like `ProxySettings`, also have a stateless overload taking values that previews
  call. `ProxySettings.kt` (switch + a Server row opening `ProxyEditorScreen.kt`: HTTP/SOCKS5
  radios, host and port on one row, username, optional password disabled without a username,
  Clear (saves an empty proxy) / Save in the top bar; answers a `ProxyConfig` through
  `rememberRouteResult`),
  `CredentialField.kt` (one-line credential field with show/hide eye, optional placeholder).
  `general/GeneralSettingsScreen.kt` (Updates slot first, library scan, navigation, album and
  artist page buttons, privacy: screenshots of credential screens, logging),
  `general/UpdateSettings.kt` (github, patreon: Auto update mode choice, `GlobalPreferences`,
  picking
  Automatic without the install permission opens the system's page and sets it only once allowed;
  patreon also: Update channel choice, Stable/Beta/Alpha, the installed version's until picked;
  Check for update with the installed version / Checking…; other builds: `UpdatesNotAvailable`, both
  rows dimmed with "Not available in X build", mode shown Off), `data/DataSettingsScreen.kt`
    + `DataSettingsViewModel.kt` (Storage: `DeviceStorageUsage.kt` bar of the device with the app's
      parts (`StoragePart`: image cache, song cache, downloads, download covers, lyrics) and other
      apps, then image disk cache, song cache, song downloads as `StorageUsage` bars, polled every 2
      s; a tap opens a MiB field + slider of presets from Off to Unlimited, a size below what is
      stored asks first (Turn it off? / Smaller…, Apply, Apply & restart for caches, Cancel);
      default
      profile only: Clear / Delete each, confirmed (`SongCaches.clear`, Coil `diskCache.clear` +
      memory cache when ticked, `SongDownloads.deleteAll`); then Downloads and Images (memory cache)
      settings; Database: Clear search history, Clear listening history (active
      user; `clearPlays`, Undo puts them back), Clean up database (grayed out with a
      note for other profiles, `CleanupRepository`, deletes removed playlists' picked pictures)),
      `player/PlayerSettingsScreen.kt` (player behavior/UI
      only: Queue, failure action + stall limit, Sound (even out loudness switch,
      target loudness slider), Buffering (load ahead incl.
      Unlimited / before
      playing sliders, keep played switch), History; Android Auto section with
      the three
      `AUTO_*_TAP` choices and a Voice search row), `player/VoiceSearchSettingsScreen.kt` (voice
      search origins: drag to reorder via `ReorderableColumn`, switch to skip; OpenSubsonic dimmed,
      not movable or switchable while `OPEN_SUBSONIC_ENABLED` is off),
      `ui/UiSettingsScreen.kt` (theme row describing the current theme, opening `ThemeSettings`,
      contrast slider between two icons,
      locked and saying why
      for the wallpaper and presets themes;
      language row opening `LanguageSettings` + "Translate
      this language" and
      "Request new language" rows (both open the Crowdin project; translate hidden while System or
      English is picked); Layout: icon only, playlist
      initial, binary units; Font: `FontSettings`; app icon),
      `ui/ColorChoicesPage.kt` (radio rows drawn in each choice's colors, the picked ones spreading
      from the tap), `ui/ThemePresetsScreen.kt` (the presets theme's color schemes under
      Light/Auto/Dark pills),
      `ui/ThemeSettingsScreen.kt` (radio list, rows drawn in each theme's colors; a picked theme
      spreads over the page from the tap; holding a row says what the theme does in a snackbar),
      `ui/LanguageSettingsScreen.kt` (radio list of System + `AppLanguage.available`),
      `ui/FontSettings.kt` (App font / Lyrics font rows, `ButtonSetting`, Reset shown only once a
      font is kept: tap → file picker (.ttf/.otf by name) → `FontFiles.stage` →
      `FontPreview` route for an answer → Save keeps it (`FontFiles.keep`, preference set), Back
      drops it; lyrics show the app's font name while they have none),
      `ui/FontPreviewScreen.kt` (`FontPreviewScreen(key)`: sample text per script group in the
      staged
      font, pager with the full player's tab bar along the bottom, tabs Latin (accents), CJK, RTL,
      Thai, Indic, each named by a glyph; regular and bold sentences, Latin also italic and a
      paragraph; Save in the top bar answers the `StagedFont`),
      `network/NetworkSettingsScreen.kt` (timeout second sliders, retries count slider + "
      Configure YouTube/OpenSubsonic" rows, their status read from `YouTubeAccountStore` and
      `OpenSubsonicServer`, nothing asked there; Integrations: "Configure Discord" with
      `discordSummary()`, "Configure ListenBrainz" with `listenBrainzSummary()` (every build), the
      Shazam
      switch `SHAZAM_ENABLED`; Discord and Shazam dimmed with "Not available in FOSS
      build" in foss; "Configure Patreon" with `patreonSummary()` (from the device secrets
      `PATREON_TOKEN`/`PATREON_PROFILE`: "Sign in to enable cloud backup" / "Signed in as" name,
      else
      username), dimmed with "Not available in …
      build" outside patreon and for profiles other than the default one (naming it)),
      `screen/patreon/PatreonGate.kt` (under `android/src/patreon/`: the sign in screen that
      replaces
      the whole app unless the token has `PatreonFeature.APP`: signed out Sign in + Download other
      versions, signed in without it Check again + Upgrade + Sign out; renews an old token at
      start),
      `network/patreon/PatreonSettingsScreen.kt` (under `android/src/patreon/`; its
      `platformModule` adds the `PatreonSettings` entry as `PlatformEntries`) (Account: sign in
      opens the API's login in the browser / tap to sign out with a dialog, then Tier (`tierTitle`,
      else "Not a patron") and Renewal date (day of `nextChargeDate`, else "None scheduled"), not
      tappable; Check membership again (refresh) while the tier lacks `backups`; Backup: Cloud
      backup
      switch `GlobalPreferences.CLOUD_BACKUP`, grayed while signed out or when the token's
      `features`
      lack `backups` (then a tap opens `HOMEPAGE_URL`, the Patreon page)),
      `network/discord/DiscordSettingsScreen.kt` (under `android/src/nonfree/`; also
      `discordSummary()` and `discordSettingsEntry` for `KreateApp`, foss has stand-ins in
      `android/src/foss/…/DiscordSettings.kt`: the FOSS text, no page) (main switch, account
      row: sign in opens Discord's page / tap to sign out with a dialog, per-source switches with
      "Show private playlists" (`DISCORD_PRIVATE_PLAYLISTS`) under YouTube Music, largest
      cover `PixelSetting` filled from 1024, Wi-Fi / mobile size `SliderSetting`s on
      `DiscordCovers.sizes`), `network/ScrobblerSettings.kt` (what the scrobbling pages share:
      `scrobblerSummary`, `ScrobblerSettingsContent` (main switch, account slot, "Unsent listens",
      per-source switches; turning OpenSubsonic on while plays are reported to the server
      (`reportingServer()`) asks first: Enable anyway / Use this instead (stops reporting) / Close),
      `ScrobblerSignOutDialog`), `network/listenbrainz/`
      (`ListenBrainzSettingsScreen.kt`: `listenBrainzSummary()`, account row → token dialog / sign
      out dialog, "Token rejected" row; `ListenBrainzSettingsViewModel.kt`: sign in, sign out, send
      now), `network/lastfm/LastFmSettingsScreen.kt` (under `android/src/patreon/`: account row →
      browser sign in / sign out dialog / sign in again once rejected; the Network row "Configure
      Last.fm" is in `NetworkSettingsScreen`, dimmed without `BuildConfig.HAS_LASTFM`),
      `network/youtube/` (`YouTubeSettingsScreen.kt`
      account
      page + always-shown Region choice and Playback quality sliders, `YouTubeAccountViewModel.kt`,
      `YouTubeSignInScreen.kt` WebView sign-in (`YouTubeSignInContent` takes callbacks, the wizard
      reuses it), `YouTubeChannelPicker.kt`), `network/jellyfin/` (`JellyfinSettingsScreen.kt`,
      `JellyfinSignInScreen.kt`, `JellyfinSettingsViewModel.kt` in `:composeApp`), `detail/` (`JellyfinDetailScreens.kt`,
      `JellyfinPlaylistDetailScreen.kt`, view models in `:composeApp`), `network/opensubsonic/` (
      `OpenSubsonicSettingsScreen.kt` + `OpenSubsonicSettingsViewModel.kt`: server, cert trust,
      "Sign
      in" row with the check's status, direct play (disabled while the song cache is Off, value
      kept),
      quality sliders, ReplayGain reference (LUFS), "Report plays to the server", library;
      `OpenSubsonicSignInScreen.kt`: a
      segmented button per sign-in way (fields are `CredentialField`), Sign out / Save in the top
      bar), `backup/` (
      `BackupSettingsScreen.kt` +
      `BackupViewModel.kt`, SAF export/restore; with a `RemoteBackupPage` from Koin (patreon) a
      bottom
      bar with Local / Remote tabs (Remote grayed and closed while `RemoteBackupPage.active` is off)
      and its own `MessageHost`; `RemoteBackupPage.kt` is that hook;
      under `android/src/patreon/`: `RemoteBackupsPage.kt` + `RemoteBackupsViewModel.kt`, the online
      list (signed out → Sign in opens the Patreon page, no `backups` feature → Upgrade opens
      `HOMEPAGE_URL` and Check again refreshes, failure → Retry, rows of name, size and upload time,
      a tap asks to restore (download or the kept copy, `Backup.stage`, restart; the row says
      Downloading… / Reading…), a download button saves it to a file picked (`CreateDocument`, the
      kept copy or a download, "Saved <name>"), an ✕ at the end asks to
      delete it online (Deleting…, off the list
      without a new request, "Deleted <name>" only when the server deleted it; one found gone, on
      delete or restore,
      just leaves the list), 180-day note),
      through `RemoteBackups`, so only when the tab opens), `about/` (`AboutScreen.kt` version (a
      tap
      opens `ChangelogSheet.kt`: `Changelog` read from `R.raw.changelog`, its lists under Added /
      Removed / Changed / Fixed; no tap when the flavor's notes are empty),
      license and the
      licenses row, links through `rememberOpenLink`; `OpenSourceLicensesScreen.kt` +
      `OpenSourceLicensesViewModel.kt`: libraries read
      from AboutLibraries' generated `R.raw.aboutlibraries`, search, license text sheet).
