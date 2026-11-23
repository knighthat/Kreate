# :composeApp

- font/ (`FontFiles.kt` in `androidMain`, `Sfnt.kt` in `commonMain`) — `FontFiles.kt` (Koin single;
  `SavedFont` = the `<id>:<name>` a font preference stores,
  `FontSlot` APP/LYRICS; fonts picked by the user in `noBackupFilesDir/profiles/<id>/fonts/
  <slot>-<id>.font`: `stage` (copy + check), `keep`, `forget`, `backupFiles`/`restore`/
  `isBackupPath` for the zip), `Sfnt.kt` (reads a font's table directory: is it a font, is it
  variable).

recognition/ (`commonMain`)

- `SongRecognizer.kt` — `SongRecognizer` (start/cancel/`finish(heard)` → `RecognizedSong?`, Koin
  single) and `RecognizedSong` (title, artist, album, cover, `explicit`, `pageUrl`, `searchQuery`).

utils/ (`androidMain`) — `AndroidVersion.kt` (`IS_ANDROID_<n>_AND_UP` version checks lint reads as
SDK_INT checks).

logging/ — `AppLog.kt`, `LogFiles.kt`, `NetworkLogger.kt`, `CoilLogger.kt`, `WorkerLogging.kt` in
`androidMain`, `Redaction.kt` in `commonMain`: what `app.md`'s logging entry describes, except
`LogActions.kt`, `CrashHandler.kt` and `CrashActivity.kt`, which stay in `:android`.

utils/ (`androidMain`) — also `PermUtil.kt` (audio/notification permission helpers).

`AppRestart.kt` (`androidMain`) — see `app.md`.

All in `androidMain` (the descriptions are still in the `:android` parts named here):

- `source/` whole — `app-source.md`. The device scan and loudness workers tell the user through
  `LocalScanNotifier` (`source/local/LocalScanNotifier.kt`, `LoudnessFailure`); `:android`'s
  `LocalScanNotifications` implements it and the app binds it.
- `playback/` but `PlaybackService.kt`, `SleepTimerNotification.kt`, `PlaybackModule.kt` and
  `PresenceReporter.kt` (they stay in `:android`) — `app-playback.md`. Two interfaces point back to
  the app: `PlaybackHost.kt` (what `PlaybackLifecycle` asks of the service: `player`, `stop()`) and
  `SleepTimerNotifier.kt` (what `SleepTimerRunner` shows). `PlaybackControllerImpl` takes the
  service class as `serviceClass`.
- `playlist/` whole — `PlaylistCsv.kt`, `CreatedPlaylists.kt`, `PlaylistSong.kt` (`PlaylistSong` and
  `PlaylistToImport`), `PlaylistImporter.kt`, and `PlaylistImportNotifier.kt` (what an import tells
  the user; `PlaylistImportNotifications` implements it).
- `notification/` — `Notifier.kt` (`Message`, `MessageDuration`, `Notifier`, `undoMessage` and
  `SystemMessages`, which `:android`'s `SystemNotifications` implements) and `AppChannel.kt`; every
  other notification class stays in `:android`.
- `ui/component/` — `MediaItemDsl.kt` (`MediaItem` mapping, `origin`, `EXTRA_*`) and
  `SourceNames.kt`
  (`Origin.sourceRes`, `Resources.sourceName`, `Resources.openSubsonicName`).
- `ui/navigation/Route.kt` — the routes and `Tab`.
- `download/` but `SongDownloadService.kt` and `DownloadModule.kt` (they stay in `:android`) — the
  download parts of `app.md`. `DownloadNotifier.kt` is what `SongDownloads` tells the user
  (`DownloadNotifications` implements it); `SongDownloads` takes the service class as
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
