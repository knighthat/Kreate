# File index: `:composeApp` androidMain

Paths are relative to `composeApp/src/androidMain/kotlin/me/knighthat/kreate3/`; split by platform
on
2026-12-07, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

What the phone and TV apps share and desktop can't use. `playback/` is in `android/playback.md`,
`source/` in `android/source.md`.

Root

- logging/ — in `:composeApp` (see `common/compose-app.md` too): `AppLog.kt` (Kermit setup: Logcat +
  `FileLogWriter`, rolls `kreate.log` over in
  `externalCacheDir/logs`, queues until the level is known, `follow` applies the `GlobalPreferences`
  log settings), `LogFiles.kt` (folders, tail, zip), `LogActions.kt` (Copy/Export of the settings),
  `Redaction.kt` (`redact` for every written text, signed storage links too, `isSecretHeader`),
  `CrashHandler.kt` (here, uncaught
  handler, crash log in `getExternalFilesDir/crashlogs`, `deleteExpired`), `CrashActivity.kt`
  (`:crash` process screen: Copy/Export/Close/Restart, no Koin), `NetworkLogger.kt` (Ktor
  `Logging`), `CoilLogger.kt` (Coil `Logger`), `WorkerLogging.kt` (`logged` for workers).
  `.claude/docs/common/logging.md`.
- `NetworkModule.kt` — moved to `:composeApp`, see `common/compose-app.md`; `KreateApplication`
  loads
  `networkModule(BuildConfig.DEBUG)`.
- backup/`Backup.kt` — zip export (one at a time, `Mutex`; `exportForBackup` drops the covers of
  files left out, like downloaded ones, the rollback keeps them; `cleanUp = true` for the cloud
  backup, removed playlists' pictures left out; `manifest.json`, `kreate.db` via VACUUM
  INTO, preference files;
  no secrets), `stage` (validate + unpack to `noBackupFilesDir/restore`, export current state to
  `cacheDir/rollback.zip`), `applyPendingRestore` (called in `KreateApplication.onCreate` before
  Koin; on failure stages the rollback for the next start, a failed rollback is dropped),
  `stageWithoutRollback` (setup wizard: no DB/prefs opened); restarting is `Context.restart()` in
  `KreateApplication.kt`. Wizard Import page stages a backup; `KreateActivity` then applies only the
  ToS checksum (wizard sends no profile/theme extras after an import).
- backup/`LegacyBackup.kt` — import of the old Kreate app's one-zip archive (`manifest.json` with
  `source: "kreate-legacy"`, `profiles/<n>/data.db`): `unpack` validates, `stage`/
  `stageWithoutRollback`
  build `kreate.db` with `LegacyImport` and a profile list, through `Backup.stageBuilt`. Not wired
  to any screen yet. Rules in `.claude/rules/android/backup.md`.

download/

- `LegacyDownloads.kt` — songs the old Kreate app had downloaded (Koin single): the id list kept in
  `noBackupFilesDir/legacy_downloads.json`, `load` (offers the ids some user has in `user_song`),
  `downloadAll` (items built from the library, nothing looked up: `SongDownloads.downloadUnmarked`,
  then `UserSongRepository.markDownloadedForEveryUser`), `details` (the picker's lookup, 100 ids a
  request), `download(items)`, `dismiss`;
  `parseLegacyDownloadIds`. Dialog and picker: `ui/screen/account/LegacyDownloads*.kt`.
- `SongDownloads.kt` — `SongStorage` (CACHED/DOWNLOADING/PAUSED/DOWNLOADED; `resume`),
  `overview()` (`DownloadsOverview`: the active user's whole files with size and quality, unfinished
  downloads as `UnfinishedDownload`/`DownloadStage`, `DownloadWait`, this user's and all users'
  bytes; polls the main-thread `currentDownloads` every second while one runs or waits),
  `pause`/`retry` (the notification's actions from the app); failure reasons kept per download for
  the app's run from the `DataSourceException` reason (`playbackReasonRes`),
  `progress()` (fraction of each downloading or paused download by key, every second while one of
  the user's runs), `DownloadPlan` (cached vs
  set quality, `movesCache`), `SongDownloads` (Koin single): `songs` map by song address (badges,
  menu), `plan`/`download(item)`/`item(id)`/`delete`/`deleteAll` (every user's, Media3 remove-all)/
  `removeCached`, listens to the
  `DownloadManager` (notifications, drops cache copies on completion), applies
  `DOWNLOAD_PARALLEL_COUNT`/`DOWNLOAD_RETRY_COUNT` live, `DOWNLOAD_WIFI_ONLY` as
  `Requirements.NETWORK_UNMETERED`, `DOWNLOAD_ON_LOW_BATTERY` off → `pauseDownloads()` while the
  battery-low broadcast holds (`pausedForBattery`; Media3 has no battery requirement), user pause =
  stop reason `STOP_REASON_PAUSED` (counts as DOWNLOADING), resumes unfinished downloads at start;
  per user: `songs` shows only the active user's marks, `download` stores + marks then shares an
  as-good file or (re)adds at the better quality (completion drops other download qualities),
  `leave(id)` unmarks the active user and removes the file once nobody wants it, startup `sweep`
  removes unwanted downloads and forgets marks without a download;
  request data = the song's MediaItem bundle (`toDownloadData`/`songItem`, with the Media3
  interface version).
- `DownloadedSongStore.kt` — what a download keeps in the DB: on start `SongStore.store` +
  `SongFormatRecorder.flush`; once whole the cover in both sizes (`CoverFiles.downloaded`, name =
  sha256 of the cover uri, JPEG q80), shared by songs of one cover, set as the active user's
  `user_song.thumbnail` (the 1440 file) unless a custom cover's file exists or it's another kind,
  and with `DOWNLOAD_LYRICS` the settings' source lyrics through `loadLyrics` (stored row →
  nothing, unless always-live, which fetches and replaces it); on removal `forgetThumbnail` for
  that song (every user), the files and every row's use of them gone once no download uses them.

ui/component/ (shared composables; each file that draws something ends with its own previews,
`.claude/rules/phone/previews.md`)

- `MediaItemDsl.kt` — model → `MediaItem` conversions (`toMediaItem`, `toLiveMediaItem`), `EXTRA_*`
  keys, `isExplicit`/`isBookmarked`/`hasBadges`.

ui/navigation/

- `Route.kt` — every screen as a `Route` (Tab routes, Local*/OpenSubsonic*/YouTube* detail routes,
  SearchResults, YouTubeMore, settings, Account and its pages). `albumRoute`/`artistRoute` also take
  `(origin, id)`; `artistRoute(item)`/`albumRoute(item)` carry the card's name and picture
  (`OPENED_NAME`/`OPENED_PICTURE`, read as `OpenedItem`).

- font/ (`FontFiles.kt` in `androidMain`, `Sfnt.kt` in `commonMain`) — `FontFiles.kt` (Koin single;
  `SavedFont` = the `<id>:<name>` a font preference stores,
  `FontSlot` APP/LYRICS; fonts picked by the user in `noBackupFilesDir/profiles/<id>/fonts/
  <slot>-<id>.font`: `stage` (copy + check), `keep`, `forget`, `backupFiles`/`restore`/
  `isBackupPath` for the zip), `Sfnt.kt` (reads a font's table directory: is it a font, is it
  variable).

export/ (a downloaded song written to a file; bound in `:android`'s `DownloadModule.kt`)

- `AudioTagger.kt` (`androidMain`) — interface reading and replacing a file's tags and pictures.
- `SongTagsReader.kt` (`androidMain`) — a song's stored values as `SongTags` (`songTags`; several
  artists as one `A, B`), lyrics as LRC or text (`taggedLyrics`; imported file → settings' source →
  any stored), the user's cover else the downloaded one; asks no source.
- `SongExporter.kt` (`androidMain`) — `plan` (file kind, suggested `Artists - Title.ext`) and
  `write`: copy out of the downloads, Opus in WebM/Matroska → Ogg on Android 10+, tag in
  `cacheDir/song_export/`, copy to the picked document, deleted when that fails.
- `OggRemux.kt` (`androidMain`) — `remuxToOgg` (`MediaExtractor` + `MediaMuxer`, no re-encoding).

scrobble/ (what is listened to, told to ListenBrainz and the OpenSubsonic server)

- `ScrobbleRecorder.kt` (`androidMain`) — `Player.Listener` telling the scrobblers; made by
  `SessionListeners` when there is any.
- `ScrobbleWorker.kt` (`androidMain`) — the retry of one `QueuedScrobbler` once there is a
  network, and its scheduler `ScrobbleRetries` (own unique work per service).
- `ScrobbleModules.kt` (`androidMain`) — `scrobbleModule` (what the internet services share),
  `listenBrainzModule(appVersion)` (`LISTENBRAINZ` qualifier), only `:android` includes both;
  `openSubsonicScrobbleModule` (`OPEN_SUBSONIC_PLAYS`, silent on failures, sends on any network),
  in `:android` and `:tv`; each `ServiceSignOut` lets a settings reset forget its own.

logging/ — `AppLog.kt`, `LogFiles.kt`, `WorkerLogging.kt` in
`androidMain`, `Redaction.kt`, `NetworkLogger.kt` and `CoilLogger.kt` in `commonMain`: what
`phone/app.md`
's logging entry
describes, except
`LogActions.kt`, `CrashHandler.kt` and `CrashActivity.kt`, which stay in `:android`.

- `playback/` but `PlaybackService.kt`, `SleepTimerNotification.kt`, `PlaybackModule.kt` and
  `PresenceReporter.kt` (they stay in `:android`) — `android/playback.md`. Two interfaces point back
  to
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
  download parts of `phone/app.md`. `DownloadNotifier.kt` is what `SongDownloads` tells the user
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
- `backup/` whole (`Backup.kt`, `LegacyBackup.kt`) and `musicbrainz/MusicBrainz.kt` —
  `phone/app.md`. The
  app's version name is a constructor parameter of `MusicBrainz` (`appVersion`), for its
  User-Agent; the app passes `BuildConfig.VERSION_NAME`.
- `ui/screen/home/` view models — `HomeSongsViewModel`, `HomeArtistsViewModel`,
  `HomeAlbumsViewModel`, `HomePlaylistsViewModel`, `CreatePlaylistViewModel`, with `LiveItems.kt`,
  `LibraryOrder.kt` (`mergeLive`: stored and live items as one sorted list, `SortedItems`) and
  `OriginFilter.kt` (their screens are in `:android`, see `phone/screens.md`). The albums and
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
- `CoverSeed.kt` (`androidMain`) — `rememberCoverSeed(models)` (most fitting color of the first
  cover that loads), `extractSeed` (memory hit if not hardware, else a 48 px software request),
  `rememberCoverShade(tint)` (HCT tone 30, animated; the album header pane's fill). Out of
  `:android`'s `ThumbnailSeed.kt` and `AlbumDetail.kt`, the TV detail pages use them too.

res/xml/ (`androidMain`)

- `network_security_config.xml` — what the phone and TV apps trust: the system's and the user's
  certificate authorities; both manifests name it.

ui/screen/settings/network/youtube/ (`androidMain`, used by the phone's and TV's sign in screens)

- `SignInProxy.kt` — moved from `:android` (see `phone/screens.md`); `Unavailable.reason` is a
  `StringResource`.
- `SignInWebView.kt` — `signInWebView(context, proxySignIn, onYouTubeMusic)` (Google's sign in
  page from cleared cookies, proxy sign in once, cookies on each YouTube Music page),
  `clearWebData()`, `hasWebView(context)`.

- `source/` whole — `android/source.md`. The device scan and loudness workers tell the user through
  `LocalScanNotifier` (`source/local/LocalScanNotifier.kt`, `LoudnessFailure`); `:android`'s
  `LocalScanNotifications` implements it and the app binds it.
- `playlist/` whole — `PlaylistCsv.kt`, `CreatedPlaylists.kt`, `PlaylistSong.kt` (`PlaylistSong` and
  `PlaylistToImport`), `PlaylistImporter.kt`, and `PlaylistImportNotifier.kt` (what an import tells
  the user; `PlaylistImportNotifications` implements it).

utils/ — `AndroidVersion.kt` (`IS_ANDROID_<n>_AND_UP` version checks lint reads as SDK_INT checks),
`PermUtil.kt` (audio/notification permission helpers).
