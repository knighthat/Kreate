# File index: `:preferences`

Paths are relative to `preferences/src/commonMain/kotlin/me/knighthat/kreate3/`; checked against the
tree
on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Kotlin Multiplatform, commonMain only. `PreferencesModule.kt` also holds `AppDirectories` (files and
no-backup folder, the app binds one), `Concurrent.kt` (`ConcurrentMap`/`ConcurrentSet` over an
atomicfu lock).

- `preferences/Preferences.kt` — every setting (`object Preferences`), keys on disk never renamed;
  `reset()` takes the profile's settings back to defaults, keeping only the ToS checksum
  (`PreferenceEngine.reset`).
  `Preference.kt` — single setting following the active profile.
- `preferences/GlobalPreferences.kt` — settings shared by every profile (cache/download sizes, image
  memory cache, log level/rollover/keep, crash log retention, `CLOUD_BACKUP` (patreon build, nothing
  reads it yet), `AUTO_UPDATE_MODE` (github build, default OFF)), default profile edits them.
  `GlobalPreferenceStorage.kt` — `global.preferences_pb`
  (these + the profile list), its engine, damaged file rebuilt from profile folders.
- `preferences/Secrets.kt` + `Secret.kt` + `SecretStore.kt` — passwords/tokens (Discord's OAuth2
  ones too) in
  `noBackupFilesDir/profiles/<id>/secrets.preferences_pb` (`.claude/rules/android/storage.md`);
  `Secrets.clearAll` deletes the active profile's (settings reset). Device secrets
  (`secret(name, device = true)`: `PATREON_TOKEN`, `PATREON_REFRESH`, `PATREON_PROFILE`) are in
  `noBackupFilesDir/device_secrets.preferences_pb`, the same for every profile, kept through resets
  and profile deletion.
- `android/src/main/res/xml/backup_rules.xml` (API ≤30) + `data_extraction_rules.xml` (API 31+) —
  backup/transfer
  exclusions (`.claude/rules/android/storage.md`).
- `preferences/PreferencesBackup.kt` — preference files for a backup (global + profiles/<id>
  /preferences), path check, `restore`, schema versions.; `stagedOpenSubsonic` reads the
  OpenSubsonic address/sign-in way of a staged backup from a copy (setup wizard prefill)
- `preferences/ProfileManager.kt` — profile ids, active profile (settings of the global file), file
  layout. `Profile.kt` —
  constants.
- `preferences/PreferenceEngine.kt` (active-profile snapshot, write retries/revert),
  `PreferenceFailure.kt` (load/save failure + reason, `FailureReports` owned by `ProfileManager`,
  `retrying` for every store; `Preferences.failures`, shown by `KreateApp`),
  `PreferenceStorage.kt` +
  `FileSystems.kt` (`FileSystem.isFile`),
  `DataStorePreferenceStorage.kt` (per-profile DataStore), `PreferencesDataStore.kt`, `Codec.kt`,
  `SchemaMigration.kt` (GLOBAL/PROFILE/SECRET steps), `PreferencesModule.kt`.
- constant/ — `ThemeMode`, `ThemePreset`, `PresetBrightness`, `ContrastLevel`, `OpenSubsonicAuth`,
  `StreamQuality` (LOW/MEDIUM/HIGH/ORIGINAL, order = ordinal), `SyncMode` (OFF/LIKED/ALL),
  `SleepTimerStep` (sleep
  timer add/remove amounts), `ProxyType` (HTTP/SOCKS), `AutoTapAction`
  (OPEN/PLAY_FROM_START/PLAY_RANDOMLY, Android Auto), `PlaybackFailureAction`
  (SKIP/RETRY_THEN_SKIP/RETRY_THEN_STOP/STOP, `retries`/`skips`), `PlaybackLogin`
  (NEVER/ON_FAILURE/ALWAYS, YouTube streams in the session), `DefaultRepeat` (OFF/ALL/ONE),
  `QueueAction`
  (PLAY/SHUFFLE/ENQUEUE/PLAY_NEXT, quick actions of lists and the album/artist page button),
  `LogLevel` (VERBOSE/DEBUG/INFO/WARNING/ERROR), `AutoUpdateMode` (OFF/AUTOMATIC/ASK),
  `UpdateChannel`
  (STABLE/BETA/ALPHA, patreon's releases), `PlaylistButton` (what the two buttons under a
  playlist's header do) enums.
