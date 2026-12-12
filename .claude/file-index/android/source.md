# File index: `:composeApp` androidMain source/

Paths are relative to `composeApp/src/androidMain/kotlin/me/knighthat/kreate3/`; split by platform
on
2026-12-07, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Shared by the phone and TV apps.

source/ (app-side glue for sources)

- `LiveLibrary.kt` — `liveAlbums`/`liveArtists`/`livePlaylists`: fetch every external source live,
  merged in order, de-duplicated.
- `CoverFiles.kt` — covers kept as files under `noBackupFilesDir`: `download_covers` (2 sizes,
  `downloaded(address, size)`, `sizedLike`) and `custom(profileId)` =
  `profiles/<id>/custom_thumbnails` (`backupFiles`/`restore` for the zip backup; `newPicked`/
  `isPickedBy`: pictures the user picked,
  `<owner>-<millis>.<ext>`, e.g. `playlist-3-…`); `kindOf` → `CoverKind`
  (NONE/DOWNLOADED/CUSTOM/OTHER); `Mapper` (Coil, 1440 → 512 file when drawn small);
  `forgetMissing` (app start, gone files off every user's songs). Koin single in
  `KreateApplication`.
- `PickedCovers.kt` — `PickedCovers` (Koin single): copies a picture picked from the device into
  `CoverFiles.custom` (`keep`), deletes a replaced one (`discard`); `ownerOf` names the files
  (`playlist-<id>`, `song|album|artist-<hash of origin:id>`). Used by the edit screens.
- `PlaylistFiles.kt` — `ExportedSong` (a song as it goes in an exported file: `song` row values),
  `PlaylistFiles.writeCsv` (`PlaylistCsvColumns.HEADER`, `origin` = enum name, empty
  `playlist_remote_id`, RFC 4180 quoting, CRLF, leaves out unchecked origins).
- `PlaylistExportSongs.kt` — `PlaylistExportSongs.of(playlistId)`: an app playlist's songs to
  export, disliked left out, via `listOfPlaylist` + `SongRepository.sourceValues` (no user
  overrides).
- `DislikedSongs.kt` — `withoutDisliked`/`withoutDislikedSongs` (lists) and `hidingDisliked`
  (paged, after `cachedIn`): leave out songs whose id is in `UserSongRepository.dislikedIds`;
  `markedDisliked` puts the dislike on a live song a Disliked chip shows.
- local/`MediaStoreScanner.kt` — reads device music from MediaStore → `LocalSong`.
- local/`LocalMusicWorker.kt` + `LocalMusicScheduler.kt` — WorkManager scan of device music, then
  loudness.
- local/`LoudnessWorker.kt` → `LoudnessAnalyzer.kt` (decode whole file) → `LoudnessMeter.kt` (LUFS
  measurement, reference loudness). Decodes on its own `Loudness-N` threads at
  THREAD_PRIORITY_BACKGROUND (see `CLAUDE.md`); posts `LocalScanNotifications` progress.
- `CoverCache.kt` — shared cover sizes (`SMALL_COVER` 512 / `LARGE_COVER` 1440, `coverSize`), JPEG
  re-encode (`encodeCover`), Coil disk-cache read/save helpers (see
  `.claude/docs/android/cover-cache.md`).
- local/`LocalCover.kt` — album-art content URI (`albumArtUri`), Coil `LocalCoverFetcher`/`Keyer`,
  disk-cached in two sizes keyed by DATE_MODIFIED (see `.claude/docs/android/cover-cache.md`).
- jellyfin/`JellyfinCoverFetcher.kt` (Coil fetcher for the server's pictures, throws while off),
  jellyfin/`JellyfinSearch.kt` (`searchJellyfin` paging, suggestions).
- opensubsonic/`OpenSubsonicCoverFetcher.kt` — Coil fetcher signing `getCoverArt` requests via the
  provider, disk-cached in two sizes; throws (never returns null) while the server is off.
- opensubsonic/`OpenSubsonicSearch.kt` — `searchOpenSubsonic` paging (search3 by offset, one kind
  per tab; playlists = server playlists filtered by name, one page) and
  `OpenSubsonicProvider.suggestions` (3 per kind) for the search screen.
- youtube/`YouTubeSearch.kt` — `searchYouTube` paging, `YouTubeItem.toMediaItem`, `.tab`, artwork
  sizing.
- youtube/`YouTubeBrowse.kt` — `browseYouTube` paging for "See more" pages.
- youtube/`YouTubeQueues.kt` — `YouTubeProvider.shuffledQueue` (first part of a playlist's
  "Shuffle play" from `next`), `queuePart(continuation)` (the part after a `QueueContinuation`:
  `next` ~25, the
  playlist page ~100 or the radio), all as `QueuePart`s of playable, not disliked songs with the
  next continuation, up to 3 empty parts in a row; `List.continuedBy(playlistId, continuation)`
  (the shown songs with the page's continuation); `playlistQueue` (what a queue action takes of a
  playlist, for its page and its card menu).
