---
paths:
  - "android/src/main/kotlin/**/backup/**"
  - "**/PreferencesBackup.kt"
  - "**/DatabaseBackup.kt"
  - "database/**/legacy/**"
  - "composeApp/src/*/kotlin/**/backup/**"
---

# Zip backup / restore (`backup/Backup.kt`)

- The patreon build's weekly cloud backup (`CloudBackups`) uploads this same zip, so whatever goes
  in it goes online too; its database is cleaned up first (`export(cleanUp = true)`, in the copy
  only) to send less. `Backup.export` runs one export at a time (they share the database
  snapshot).
- A backup's database keeps a `user_song.thumbnail` file only when the zip carries the file:
  downloaded covers are cleared in the copy (`DatabaseBackup.exportForBackup`; the rows stay). The
  rollback backup never leaves the device and keeps them. `CoverFiles.forgetMissing` still covers
  older zips.

- A zip carries no downloaded files. `Backup.stage` lists the YouTube Music songs (and OpenSubsonic
  ones unless signed out or refused then, an unreachable server counts as signed in; not during
  setup) its database marks
  as downloaded in `legacy_downloads.json` and unmarks them there (the start-up sweep would forget
  them and delete rows that keep nothing else), so the restart asks like after an old-app import
  (see below). Other songs' marks stay; rollbacks don't list.

- Contents: `manifest.json`, `kreate.db`, global prefs, `profiles/<id>/preferences.preferences_pb`,
  and the pictures users picked, `profiles/<id>/custom_thumbnails/<file>` (`CoverFiles.backupFiles`;
  they live in `noBackupFilesDir`, so only this zip carries them, never Android's own backup or
  device transfer) and the fonts users picked, `profiles/<id>/fonts/<app|lyrics>-<id>.font`
  (`FontFiles.backupFiles`, same rules). A restore replaces them with the zip's. Never secrets. An
  older app refuses a zip with
  them as "not a backup" (unknown paths are refused).
- Restore never overwrites in place: it's staged under `noBackupFilesDir/restore` and applied on
  the next start; current data is first exported to `cacheDir/rollback.zip`, which is staged
  instead if applying fails. `applyPendingRestore` always deletes the pending folder (crash-loop
  guard); keep that.
- The setup wizard signs in to the sources after its import page: secrets are kept at once (a
  restore
  leaves them) and a Kreate zip's server address is read from the staged files
  (`Backup.stagedOpenSubsonic`); the address, sign-in way, accepted self-signed certificate and
  "enabled" switches are written by
  `KreateActivity` after the restore, which replaces every preference.
- Only the default profile may back up or restore (a backup holds every profile).
- File name: `kreate_backup_{versionName}_{yyyy-MM-dd_HH-mm-ss}.zip`.
- A new per-profile file that belongs in backups needs `PreferencesBackup.files()`/`isBackupPath`
  updated.
- The manifest rejects only backups from newer versions. Bumping the DB version means Room must
  migrate a restored older DB; without migrations it fails after the restore is applied and the
  rollback is gone. Raise this whenever a DB version bump comes up.

## Import from the old Kreate app (`LegacyBackup`, `database/…/legacy/`)

- One zip: `manifest.json` (`format`, `source` = `kreate-legacy`, `profiles`: `name`, `database`,
  `default`) and `profiles/<number>/data.db`. Other entries are skipped, never extracted.
- It replaces everything like a restore: the archive's profiles become the only ones with default
  settings (old preferences are not imported); `default` keeps `Profile.DEFAULT_ID`, the others get
  new UUIDs, user and profile share the id. Secrets stay.
- `downloaded.json` (optional, a JSON array of YouTube Music ids) is kept as
  `noBackupFilesDir/legacy_downloads.json`, moved there by `applyPendingRestore` (every restore
  drops a
  list left from before). After the restart `KreateApp` asks: Download all / Select /
  Close (the only way out of the dialog; it forgets the list). In the picker a tap picks a song,
  picked ones go on top and drag into download order (top first); a floating button confirms in a
  dialog, then downloads them and forgets the rest. Back (arrow or system) leaves the picker,
  downloads nothing and forgets the list. Only songs some user has in `user_song` are offered:
  the files are shared, then each user who has the song is marked `downloaded_at`, never a new
  library row (`SongDownloads.downloadUnmarked` + `markDownloadedForEveryUser`; Download all builds
  its items from
  the library and asks YouTube for nothing, only the picker looks songs up), because a download
  no user marks is swept at the next start.
- Staged through `Backup.stageBuilt`, so the rollback and `applyPendingRestore` rules above apply.
- Old data is read by column name, not by version. Left out on purpose: device songs, albums and
  artists (the scan finds them; albums and artists by a numeric id, their `youtube` flag is
  unreliable), the saved queue (no order), lyrics (no source), downloads (the files can't be moved).
  Album artists equal to the album's title are left out (the old data repeats the title on most
  albums that have any) unless `modified:` or a song of the album credits an artist of that name
  (self-titled). Playlists become local. `modified:` texts become the
  user's overrides. A song gets a `user_song`
  row only when it has a `modified:` title, artists or thumbnail, a `liked_at`, a
  `total_playtime` above 0, or is on `downloaded.json` (every profile with the song keeps it);
  the rest are only in `song`.
- The bundled SQLite driver has no host library: the `:android` test covers the archive only, the
  database build is tested in `:database` with the framework driver.
