# :composeApp

- `ProfileUserSync.kt` (`commonMain`, out of `:android`; its test stays in `android/src/test`) —
  keeps DB `user` table in step with `ProfileManager` ids; implements `ActiveUser`. Both apps
  bind it.
- font/ (`FontFiles.kt` in `androidMain`, `Sfnt.kt` in `commonMain`) — `FontFiles.kt` (Koin single;
  `SavedFont` = the `<id>:<name>` a font preference stores,
  `FontSlot` APP/LYRICS; fonts picked by the user in `noBackupFilesDir/profiles/<id>/fonts/
  <slot>-<id>.font`: `stage` (copy + check), `keep`, `forget`, `backupFiles`/`restore`/
  `isBackupPath` for the zip), `Sfnt.kt` (reads a font's table directory: is it a font, is it
  variable).

export/ (a downloaded song written to a file; bound in `:android`'s `DownloadModule.kt`)

- `FileTags.kt` (`commonMain`) — `TagKeys` (the tags an export writes; never loudness or the
  source's
  address), `TagPicture`, `FileTags`, `SongTags` (edits replace, known values only fill, same for
  the cover) and `FileTags.with`.
- `AudioContainer.kt` (`commonMain`) — the kind of file told by its first bytes (`audioContainerOf`,
  `holdsOpus`).
- `AudioTagger.kt` (`androidMain`) — interface reading and replacing a file's tags and pictures.
- `SongTagsReader.kt` (`androidMain`) — a song's stored values as `SongTags` (`songTags`; several
  artists as one `A, B`), lyrics as LRC or text (`taggedLyrics`; imported file → settings' source →
  any stored), the user's cover else the downloaded one; asks no source.
- `SongExporter.kt` (`androidMain`) — `plan` (file kind, suggested `Artists - Title.ext`) and
  `write`: copy out of the downloads, Opus in WebM/Matroska → Ogg on Android 10+, tag in
  `cacheDir/song_export/`, copy to the picked document, deleted when that fails.
- `OggRemux.kt` (`androidMain`) — `remuxToOgg` (`MediaExtractor` + `MediaMuxer`, no re-encoding).

scrobble/ (what is listened to, told to ListenBrainz and the OpenSubsonic server)

- `Scrobbler.kt` (`commonMain`) — `ScrobbleTrack` and the interface the playback service tells
  (`nowPlaying`, `listened`), every one Koin has.
- `PlayTracker.kt` (`commonMain`) — `listenThreshold` (half the song or 4 minutes) and
  `PlayTracker`, the played time of one play in the song's time.
- `ScrobbleService.kt` (`commonMain`) — what one service differs in (`batchSize`, `accepts`,
  `nowPlaying`, `submit` → `SendResult`).
- `QueuedScrobbler.kt` (`commonMain`) — one per service: queues then sends, sign in and out,
  `FlushResult`, a rejected sign in isn't tried again until a sign in or `sendNow`;
  `ListenRetryScheduler`, `ListenFailureReporter` (`:android`'s `ListenFailureMessages`),
  `NetworkStatus` (nothing is sent offline).
- `ListenQueue.kt` (`commonMain`) — `QueuedListen`s waiting to be sent, one JSON file per service
  and profile in `noBackupFilesDir/profiles/<id>/` (`listenbrainz_queue.json`,
  `opensubsonic_queue.json`), 10,000 at most.
- `ScrobblerSettings.kt` (`commonMain`) — interface over a service's switches and account, and
  `PreferencesScrobblerSettings`.
- `ListenBrainz.kt` (`commonMain`) — `ListenBrainzService` (through `:listenbrainz`, batches of
  100) and `ListenBrainz` (token sign in).
- `OpenSubsonicScrobble.kt` (`commonMain`) — `OpenSubsonicScrobbleService` (plays reported by
  song id, one a request, error mapping) and `OpenSubsonicScrobblerSettings`
  (`OPEN_SUBSONIC_REPORT_PLAYS`; the account is the server's address and user).
- `ScrobbleRecorder.kt` (`androidMain`) — `Player.Listener` telling the scrobblers; made by
  `SessionListeners` when there is any.
- `ScrobbleWorker.kt` (`androidMain`) — the retry of one `QueuedScrobbler` once there is a
  network, and its scheduler `ScrobbleRetries` (own unique work per service).
- `ScrobbleModules.kt` (`androidMain`) — `scrobbleModule` (what the internet services share),
  `listenBrainzModule(appVersion)` (`LISTENBRAINZ` qualifier), only `:android` includes both;
  `openSubsonicScrobbleModule` (`OPEN_SUBSONIC_PLAYS`, silent on failures, sends on any network),
  in `:android` and `:tv`; each `ServiceSignOut` lets a settings reset forget its own.

recognition/ (`commonMain`)

- `SongRecognizer.kt` — `SongRecognizer` (start/cancel/`finish(heard)` → `RecognizedSong?`, Koin
  single) and `RecognizedSong` (title, artist, album, cover, `explicit`, `pageUrl`, `searchQuery`).

utils/ (`androidMain`) — `AndroidVersion.kt` (`IS_ANDROID_<n>_AND_UP` version checks lint reads as
SDK_INT checks).

logging/ — `AppLog.kt`, `LogFiles.kt`, `WorkerLogging.kt` in
`androidMain`, `Redaction.kt`, `NetworkLogger.kt` and `CoilLogger.kt` in `commonMain`: what `app.md`
's logging entry
describes, except
`LogActions.kt`, `CrashHandler.kt` and `CrashActivity.kt`, which stay in `:android`.

utils/ (`androidMain`) — also `PermUtil.kt` (audio/notification permission helpers).

utils/ (`androidMain`) — also `DeviceKind.kt` (`Context.isTelevision`: TV UI mode or the
leanback feature; F-Droid page addresses of both apps).

`AppRestart.kt` (`androidMain`) — see `app.md`.

`NetworkModule.kt` — `expect` `networkModule(debug)`, the Koin module of the app's Ktor client:
`androidMain` OkHttp (shared `OkHttpClient` with timeouts/retries from Preferences and HTTP/2 pings
every 15 s, `HttpClientFactory`, proxy variant, request log), `jvmMain` CIO (timeouts from
Preferences, request log, the app proxy read at start: plain HTTP proxies only, SOCKS and
proxies with a sign in block requests). `HttpClientDefaults.kt` (`commonMain`) — `appJson()` and
`HttpClientConfig.appDefaults` (JSON bodies, retries on server errors).

All in `androidMain` (the descriptions are still in the `:android` parts named here):

- `source/` whole — `app-source.md`. The device scan and loudness workers tell the user through
  `LocalScanNotifier` (`source/local/LocalScanNotifier.kt`, `LoudnessFailure`); `:android`'s
  `LocalScanNotifications` implements it and the app binds it.
- `playback/` but `PlaybackService.kt`, `SleepTimerNotification.kt`, `PlaybackModule.kt` and
  `PresenceReporter.kt` (they stay in `:android`) — `app-playback.md`. Two interfaces point back to
  the app: `PlaybackHost.kt` (what `PlaybackLifecycle` asks of the service: `player`, `stop()`) and
  `SleepTimerNotifier.kt` (what `SleepTimerRunner` shows). `PlaybackControllerImpl` takes the
  service class as `serviceClass`. `PlaybackCoreModule.kt` — `playbackCoreModule(serviceClass)`,
  the Koin part both apps share (formats recorder, resolver, cache copies, continuation state,
  radio, controller, lifecycle, song clips, the `KreatePlayer` factory with `SongLoadErrorPolicy`);
  the app
  binds `SongCaches` (`SongCaches.streamingOnly` keeps nothing, for TV). `SessionListeners.kt` —
  what a service runs beside a session's player (normalizer, recovery, history, persistent
  queue, queue extender, played-song recorder, scrobble recorder, changed song clips),
  `release()` before the player; `restoresQueue` (app's call, TV's follows background playback)
  says whether the saved queue comes back or is deleted at start.
- `playlist/` whole — `PlaylistCsv.kt`, `CreatedPlaylists.kt`, `PlaylistSong.kt` (`PlaylistSong` and
  `PlaylistToImport`), `PlaylistImporter.kt`, and `PlaylistImportNotifier.kt` (what an import tells
  the user; `PlaylistImportNotifications` implements it).
- `notification/` — `commonMain`: `Notifier.kt` (`Message`, `MessageDuration`, `Notifier` and
  `SystemMessages`, which `:android`'s `SystemNotifications` implements) and `AppChannel.kt` (the
  channel names and `notificationId` only); `androidMain`: `NotificationChannels.kt` (`id`,
  `titleRes`, `descriptionRes`, `importance`, `isSilent` of an `AppChannel`,
  `createNotificationChannels`) and `UndoMessage.kt` (`undoMessage`); every other notification
  class stays in `:android`.
- `ui/component/Messages.kt` (`commonMain`) — snackbar messages: `LocalNotifier`,
  `LocalMessageHost`, `MessageHost`, `MessageSnackbar`, `ShowMessages` (details in `app-ui.md`).
- `ui/screen/SearchText.kt` (`commonMain`) — what a screen's search bar holds, in its view model:
  `text` for the bar, `query` (trimmed, distinct) for the list, `current`, `type`, `clear`, the
  bar's `fuzzy` toggle (starts as the General setting says, kept by the view model, `setFuzzy`) and
  `request`
  (`SearchRequest`: the query, empty while a fuzzy one is under the minimum characters).
- `ui/screen/FuzzyIndex.kt` (`commonMain`) — `FuzzyIndex`: a list's searchable text read and folded
  once (kmatch's `Fuzz.ratio`), `search(query, cutoff)`: items containing the whole text first, then
  those where every typed word resembles a word of any field (score ≥ the cutoff), best first.
- `ui/screen/SongFilters.kt` — `SongFilters` (the Disliked, Cached, Downloaded picks of a list of
  songs, `next(SongTrait)`, `keeps`, `whileEditing`), `narrowed` (a live
  list filtered and searched, shown disliked songs marked) and `keptBy` (a list read whole); the
  Songs tab and the playlist pages.
- `ui/screen/ItemSearch.kt` — `ItemSearch` (narrows a list by a `SearchRequest`, exactly or through
  a cached `FuzzyIndex`), `ITEM_FUZZY_FIELDS`, `SONG_VIEW_FUZZY_FIELDS`, `fuzzyFound` (a fuzzy list
  of a paged tab, `null` unless fuzzy).
- `ui/component/` — `MediaItemDsl.kt` (`MediaItem` mapping, `origin`, `EXTRA_*`, `matches`: the
  in-memory search of live items, case ignored) and
  `PlaylistSongOrder.kt` (`arrangedBy`: the in-memory sort of a live playlist's songs, and
  `LIVE_PLAYLIST_SORTS`, what it can read) and `SourceNames.kt`
  (`Origin.sourceRes`, `Resources.sourceName`, `Resources.openSubsonicName`).
- `ui/navigation/Route.kt` — the routes and `Tab`.
- `download/` but `SongDownloadService.kt` and `DownloadModule.kt` (they stay in `:android`) — the
  download parts of `app.md`. `DownloadNotifier.kt` is what `SongDownloads` tells the user
  (`DownloadNotifications` implements it). `KeptSongs.kt` is where songs are kept, for list
  filters: `SongDownloads` implements it, `KeptSongs.None` (TV) keeps none. `SongDownloads` takes
  the service class as
  `serviceClass`.
- `auto/CoverSources.kt` — `Context.cover(source, size)`, `Uri.coverSource()` and the constants and
  `isServedCover` checks of the cover addresses, taken out of `auto/ArtworkProvider.kt` (stays in
  `:android`).
- `ui/screen/player/LyricsLoading.kt` — `LyricsState`, `LyricsSettings`, `LyricsRequest`,
  `MediaItem.lyricsQuery()` and `loadLyrics`, taken out of `LyricsPage.kt` (the page stays in
  `:android`).
- `ui/component/SourceNames.kt` also has `LyricsProvider.sourceRes`.
- `backup/` whole (`Backup.kt`, `LegacyBackup.kt`) and `musicbrainz/MusicBrainz.kt` — `app.md`. The
  app's version name is a constructor parameter of `MusicBrainz` (`appVersion`), for its
  User-Agent; the app passes `BuildConfig.VERSION_NAME`.
- `ui/screen/home/` view models — `HomeSongsViewModel`, `HomeArtistsViewModel`,
  `HomeAlbumsViewModel`, `HomePlaylistsViewModel`, `CreatePlaylistViewModel`, with `LiveItems.kt`,
  `LibraryOrder.kt` (`mergeLive`: stored and live items as one sorted list, `SortedItems`) and
  `OriginFilter.kt` (their screens are in `:android`, see `app-screens.md`). The albums and
  playlists view models take a `CollectionSongs` (`source/CollectionSongs.kt`: the songs of a
  collection item); `AutoLibrary` implements it and `PlaybackModule` binds it.
- `ui/screen/search/` view models — `SearchViewModel` (with `SearchViewModelTest`) and
  `SearchResultsViewModel`; the screens stay in `:android`, `:tv` has its own on them.
- `ui/screen/account/` view models — `HistoryViewModel`, `LikedViewModel`, `DislikedViewModel`,
  `StatisticsViewModel`, `GroupStatisticsViewModel`, `SongStatisticsViewModel`,
  `DownloadedViewModel`, `DownloadQueueViewModel`, `LegacyDownloadsViewModel`, with
  `SongListOrder.kt` (Liked's and Disliked's sort fields and direction, never stored),
  `DownloadedOrder.kt` (`DownloadedSort`, `sortedBy`: the Downloaded page's in-memory sort),
  `HistoryGroups.kt`, `ListeningCharts.kt`, `SongReactions.kt` and `TimeSpent.kt`
  (`Resources.timeSpent`,
  taken out of `HistoryScreen.kt`). Also from mixed files of `:android`:
  `ui/component/StorageSizes.kt`
  (`StorageUse`, `storageUse`, `fileSize`, out of `StorageUsage.kt`), `ui/component/EnumLabels.kt`
  (only `StreamQuality.labelRes` and `DownloadStage.labelRes`; the rest stays in `:android`) and
  `ui/screen/detail/SourceToggle.kt` (`itemName`, `serverFailure`, `youTubeFailure`, the toggles'
  logic).
- `ui/screen/detail/` and `ui/screen/details/` view models — all of them (edit, local, OpenSubsonic,
  YouTube detail/more, song/album/artist details), with their tests, `PlaylistEdit.kt`, and what
  they use taken out of mixed files of `:android`: `detail/LiveDetail.kt` (`LiveState`,
  `LiveDetailViewModel`, `LiveSection`, the server-off/not-found helpers), `detail/OpenedItem.kt`
  (`OpenedItem`, `openedItem`, out of `DetailScaffold.kt`), `detail/ShareLinks.kt` (`canShare`,
  `shareLinkOf`, out of `ShareAction.kt`), `detail/PlaylistCovers.kt` (`songCovers`, out of
  `PlaylistDetail.kt`), `ui/component/CoverEditMode.kt` (out of `CoverEdit.kt`) and
  `ui/component/SongThumbnails.kt` (`songThumbnailModels`, `thumbnailModel`, `localSongId`,
  `memoryCacheKey`, `GRID_COVERS`, out of `ItemParts.kt` and `PlaylistItem.kt`). The composables
  stay
  in `:android`.
- `ui/screen/settings/` view models — `network/opensubsonic/OpenSubsonicSettingsViewModel`,
  `network/youtube/YouTubeAccountViewModel` and `about/OpenSourceLicensesViewModel`. The last takes
  the raw resource the AboutLibraries plugin wrote (`licensesRes`) from the app, which binds it with
  `R.raw.aboutlibraries` in `ViewModelModule.kt`. Also `SettingsViewModel`, `backup/BackupViewModel`
  and
  `data/DataSettingsViewModel`, which reach the app through `AppRestarter.kt` (`KreateApplication`
  implements it: `restartApp()`, `restartAfterPlayback()`) and `LanguageSelector.kt` (bound in
  `KreateApplication`'s Koin module to `AppLanguage.select`). `ServiceSignOut.kt`, `ImageCache.kt`
  (`Context.imageCacheDir()`) and `ui/screen/settings/data/DeviceStorage.kt` (`DeviceStorage`,
  `PartUse`, `StoragePart`, out of `DeviceStorageUsage.kt`) came along. Only
  `SongRecognitionViewModel` stays in `:android`.
- `ui/navigation/RouteViewModel.kt` — `routeExtras` (route args → ViewModel `SavedStateHandle`),
  `routeViewModel`; phone and TV open the detail pages with it (moved from `:android`).
- `ui/component/Durations.kt` — `formatDuration` (`m:ss`), out of `:android`'s `ItemParts.kt`.

ui/theme/ (`commonMain`)

- `ColorPalette.kt` — one Material 3 scheme as ARGB `Long`s, no UI toolkit (each frontend makes
  its own color type: Compose `Color(value)`).
- `ColorPalettes.kt` — `ColorPalettes.of(isDark, contrastLevel)`: the six static schemes (light and
  dark × normal, medium, high), what `colors.xml` held before.
- `Theme.kt` — `KreateTheme(themeMode, contrastLevel, colorSeed, fontFamily)`, `kreateColorScheme`
  (its colors, for previews), `LocalColorSeed`: palette → Material 3
  scheme, thumbnail seed (material-kolor), the black and white schemes, dynamic color through `SystemTheme.kt`;
  `ColorFamily`, `seedContrast`.
- `ThemePresetColors.kt` — each `ThemePreset`'s hand-picked light and dark colors and the scheme
  mixed from them
- `SystemTheme.kt` — `expect` `dynamicColorScheme(darkTheme)` (Android 12+ wallpaper colors, `null`
  elsewhere) and `SystemBarIcons(darkTheme)`; actuals in `androidMain` and `jvmMain`.
- `ChartColors.kt` — fixed chart palette per light/dark, `MaterialTheme.chartColors`,
  `Color.onChart()`. `Type.kt` — `appTypography(family)`.
- `InterFont.kt` — `rememberInterFontFamily()` (bundled variable Inter, one entry per weight of
  `weights`, from `composeResources/font/inter.ttf`), `INTER_NAME`.
- `CoverSeed.kt` (`androidMain`) — `rememberCoverSeed(models)` (most fitting color of the first
  cover that loads), `extractSeed` (memory hit if not hardware, else a 48 px software request),
  `rememberCoverShade(tint)` (HCT tone 30, animated; the album header pane's fill). Out of
  `:android`'s `ThumbnailSeed.kt` and `AlbumDetail.kt`, the TV detail pages use them too.

preferences/ (`commonMain`, actuals in `androidMain` and `jvmMain`)

- `PreferenceDsl.kt` — `Preference<T>`/`Secret` `.collectAsStateWithLifecycle()` as Compose state:
  `expect`,
  Android (phone and TV) uses the lifecycle-aware collector, JVM plain `collectAsState`.

res/xml/ (`androidMain`)

- `network_security_config.xml` — what the phone and TV apps trust: the system's and the user's
  certificate authorities; both manifests name it.

ui/screen/settings/network/youtube/ (`androidMain`, used by the phone's and TV's sign in screens)

- `SignInProxy.kt` — moved from `:android` (see `app-screens.md`); `Unavailable.reason` is a
  `StringResource`.
- `SignInWebView.kt` — `signInWebView(context, proxySignIn, onYouTubeMusic)` (Google's sign in
  page from cleared cookies, proxy sign in once, cookies on each YouTube Music page),
  `clearWebData()`, `hasWebView(context)`.

Moved to `commonMain` (same packages, entries above and in `app-*.md` still describe them):
`AppRestart.kt`, `AppRestarter.kt`, `ServiceSignOut.kt`, `playlist/PlaylistSong.kt`,
`source/DeviceReactions.kt`, `source/SongDetails.kt`, `source/SongStore.kt`,
`source/local/LocalScanNotifier.kt`, `source/local/LoudnessMeter.kt`,
`source/youtube/BatchSearches.kt`,
`ui/component/CoverEditMode.kt`, `ui/screen/detail/ShareLinks.kt`,
`ui/screen/settings/data/DeviceStorage.kt`,
`ui/screen/settings/network/opensubsonic/OpenSubsonicSettingsViewModel.kt`,
`ui/screen/settings/network/youtube/YouTubeAccountViewModel.kt`.
Also in `commonMain`: `LanguageSelector.kt` (takes a BCP 47 tag, not a `Locale`),
`musicbrainz/MusicBrainz.kt`,
`playlist/PlaylistCsv.kt` (`parsePlaylistCsv` and `readCsv` take the file's text, not a `Reader`),
`playlist/CreatedPlaylists.kt`, `source/ArtistPictures.kt`.

Texts (`commonMain/composeResources/values/`, see `strings.md`): the shared code's strings and
plurals,
read as `Res.string.x`; `androidMain/res/values/` holds the texts code reads as `R.string`
(notifications, enum labels, services, `MediaItem` subtitles) and copies of the ones `R.string`
readers still need, in the files of the same names (`*.strings.xml`, `plurals.xml`). New
in `commonMain` for them: `ui/component/UiText.kt` (`UiText`
`Res`/`Plural`/`Plain`/`Join`, `asString()` in a composition, `get()` in a coroutine),
`ui/component/DecimalText.kt` (`decimalText`, `expect`, actuals in `androidMain` and `jvmMain`).
Moved there with them: `notification/UndoMessage.kt` (suspend `undoMessage(text, undo)`),
`ui/component/EnumLabels.kt` (`StreamQuality.labelRes`), `SourceNames.kt` (`sourceRes`,
`sourceName`, `openSubsonicName` as `UiText`), `StorageSizes.kt` (`fileSize` as `UiText`, suspend
`storageUse`), `ui/screen/account/TimeSpent.kt` (`timeSpent` as `UiText`), `SongReactions.kt`
(`reactToSong` returns a `UiText?`), `ui/screen/detail/SourceToggle.kt` (`failure` returns a
`UiText`;
`itemName`, `named`, `serverFailure`, `youTubeFailure`). No `Resources`-based twins are left: code
that
can't suspend reads the few keys it needs from those copies (`MediaItemDsl`'s
`sourceNameOf`);
`ui/component/DownloadStageLabels.kt` has `DownloadStage.labelRes`.
