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
