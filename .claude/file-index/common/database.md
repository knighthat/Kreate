# File index: `:database`

Paths are relative to `database/src/commonMain/kotlin/me/knighthat/kreate3/`; checked against the
tree on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Kotlin Multiplatform (`androidMain`, `jvmMain`, commonMain): `DatabasePlatform.kt` (the file and how
Room builds it; `DatabasePlatform(context)` in `androidMain/`'s
`AndroidDatabasePlatform.kt`, `DatabasePlatform(file)` in `jvmMain/`'s
`DesktopDatabasePlatform.kt`), `Normalizing.kt` (`normalizeComposed`, expect; actuals
`Normalizing.android.kt`/`.jvm.kt`),
`Compression.kt` (actuals `Compression.android.kt`/`.jvm.kt`)
(`deflate`/`inflate`, zlib stream, expect/actual), `AppDatabase.kt` has the
`AppDatabaseConstructor` Room fills in per target.

Room schema: `database/schemas/me.knighthat.kreate3.database.AppDatabase/<version>.json`
(`.claude/scripts/schema.sh` reads it; rules in `.claude/rules/common/database.md`).

- `AppDatabase.kt` — Room DB (internal), entity/view/DAO list. `DatabaseModule.kt` — Koin,
  BundledSQLiteDriver (`.claude/rules/common/database.md`), repositories.
- `Migrations.kt` — migrations written by hand, added in `DatabaseModule.kt`: `CompressLyrics`
  (6→7).
- `DatabaseBackup.kt` — `export` (VACUUM INTO), `exportForBackup` (same, then on the copy only:
  `user_song` covers of files the zip doesn't carry cleared, with `cleanUp`
  `CleanupRepositoryImpl`, returns removed playlists' pictures), `restore` (before the DB opens),
  `VERSION` (= `DATABASE_VERSION` in DatabaseModule.kt).
- `ActiveUser.kt` — interface the app provides to say whose data to use. `repository/UserScope.kt` —
  restarts queries on user change.
- `Transaction.kt` — write-transaction helper (no `withTransaction` with SQLite driver).
  `Converters.kt` — Instant/Duration/list/Uri/`LyricsText`.
  `FileUris.kt` — okio `Path` ↔ `file:` `Uri` (`toFileUri`, `toFilePathOrNull`) and `FileSystem`
  shorthands (`isFile`, `isDirectory`, `sizeOf`).
- entity/ — `LyricsText.kt` (the text of `lyrics.lyrics`, a blob: format byte 1 + the zlib stream);
  shared tables `Song`, `Album`, `Artist`, `SongFormat` (gain), `Lyrics`, `SongArtistMap`,
  `SongPlaylistMap` (`position` = playlist order, gaps left by removals); per-user `User`,
  `UserSong` (`album_position` = the user's album order over `song.album_position`, set for every
  song of the album by `UserSongRepository.moveInAlbum`, cleared by `resetAlbumOrder`;
  `UserSongRepository.disliked` reads a dislike's time from its negative `liked_at`,
  `DislikedSongRow` in `UserSongDao`; `downloaded` joins `user_song.downloaded_at` onto the view,
  disliked songs included,
  `DownloadedSongRow`; `music_brainz_id` = the recording the Details page last showed, set by
  `setMusicBrainzId` only on rows already there, not in the view),
  `UserAlbum`, `UserArtist`, `UserPlaylist`,
  `PlaybackHistory`, `SearchHistory`, `PersistentQueue`.
- legacy/ — import of the old app's databases (one per profile, schema ≤ 36): `LegacyLibrary.kt`
  (rows read by column name, so any old version works), `LegacyMapper.kt` (`mapLegacyLibrary`:
  what each old table becomes, what is left out), `LegacyImport.kt` (`LegacyImport.build` writes a
  fresh `kreate.db`, one user per profile, shared songs stored once).
- view/ — `UserSongViewEntity`, `UserAlbumViewEntity`, `UserArtistViewEntity` (user override ?:
  shared value; songs with `unavailable_since` hidden).
- dao/ — one DAO per table (internal). `UserPlaylistDao.kt` also has `UserPlaylistRow` (a
  playlist + its `covers` JSON, for `PlaylistRepository.all`). `CleanupDao.kt` has no table of its
  own: deletes unused rows of every user, duplicate plays and album artists repeating the title for
  `CleanupRepository` (`EmptyPlaylistRow`).
- model/ — public models mirroring entities/views (`Origin`/`LyricsSync` now come from `:model`);
  `UserSongView.kt`/`UserAlbumView.kt`/`UserArtistView.kt` (library items as the active user sees
  them), `DislikedSong.kt`/`DownloadedSong.kt` (a song and since when), `QueuedSongDetails.kt` (a
  saved-queue song with the user's values where set);
  `ReleaseType.kt` (album/EP/single, read from the source, never stored); `SongClip.kt` (the part of
  a song the user has it play, `user_song.clip_start_ms`/`clip_end_ms`,
  `UserSongRepository.clips`); `Requirement.kt` (what a
  list asks of one trait: neutral, must have, must not have; `next` for a chip's tap, `keeps`; the
  repositories' disliked/bookmarked/followed/monthly filters);
  `SourceSong.kt` (a song with its credited artists' ids and shared names in credit order
  (`SourceArtist`) and its album's name, year and cover, no user overrides:
  `SongRepository.sourceValues(ids)`, `SongDao.sourceValues`/`sourceArtists`, for playlist export);
  `LocalSong.kt` (+`LocalAlbum`/`LocalArtist` scan results), `QueuedSong.kt` (a saved-queue row; not
  the playback `QueuedSong` in `DataSourceResolver.kt`), `PeriodPlay.kt` (`PlayPeriod`,
  `PeriodPlay` = a play
  in a period with its song, `PeriodSummary`; `HistoryRepository.plays`/
  `periodSummaries` group plays by periods given as a `UNION ALL` of spans in SQL),
  `ListeningStats.kt` (`ListeningSummary`, `TopSong`/`TopAlbum`/`TopArtist` ranked by listens = time
  spent over length, `OriginTime`),
  `PlaylistCover.kt` (cover of one of a
  playlist's songs; `UserPlaylist.covers` = up to 4 different covers of its most played songs,
  filled by `PlaylistRepository.all` only).
- paging/ — `Paging.kt` (`RoomDatabase.pagedFlow(transform, tables…, pageSize)`, `LARGE_PAGE_SIZE`
  for bigger pages: also invalidates its sources
  on every change of the tables, because Room's paging source ignores changes made while its first
  page loads — the Songs tab missed the startup scan; PagingConfig; `keysetPagedFlow` +
  `KeysetPagingSource`
  for lists ordered by a key, a page is the rows after one: History's plays, no count or OFFSET),
  `Sorting.kt` (`SortOrder`,
  `*Sort` enums, `toOrderBy`).
- repository/ — public interface + internal `*Impl` pairs: `Song`, `Album`, `Artist`, `Playlist`,
  `History`, `Statistics` (summary, top songs/albums/artists, time by origin, a song's plays,
  `mostListened(likedOnly)` by total time spent; SQL in
  `StatisticsRepositoryImpl`, rows in `PlaybackHistoryDao`), `Queue`, `User`, `UserSong`
  (likes/tri-state — `.claude/rules/common/data-model.md`;
  `forgetThumbnail(uri, songId?)` takes a file cover off every user's rows: deleted when nothing
  else is kept, else `NULL`; `fileThumbnails()`; per-user downloads via `user_song.downloaded_at`:
  `downloadedIds()` (active), `downloadedByAnyone()`, `forgetDownload(songId, cover, everyUser)`,
  `updateDownloaders`),
  `UserAlbum`, `UserArtist`, `Cleanup` (Data settings' Clean up database: every user's unchanged,
  unplayed library rows outside their playlists, unchanged albums/artists, empty playlists (their
  pictures returned for the app to delete), then songs/albums/artists nobody keeps; device items
  left to the scan, songs with FILE lyrics kept; VACUUM after), `LocalCatalog` (sync scan results),
  `RemoteCatalog` (`RemoteSong`,
  `RemoteItem`; liked-song sync from servers; `replaceSong` moves an old id's rows to the song
  published in its place, `SongReplacement`), `PlaylistImport`
  (`ImportedPlaylist`, `ImportedCredits`; `importPlaylist` makes one local playlist from a file's
  songs in one transaction, stored songs kept as they are, new remote ones stored from the file
  with its album/artists (`ImportedCredits`, rows inserted only when missing) and a bare
  `user_song` row, `storedSongs(origin)` for matching). Helpers: `Mappers.kt`
  (entity↔model),
  `OriginFilter.kt` (SQL WHERE by origins, and excluded origins), `SearchPattern.kt` (escaped LIKE,
  `bindSearch`: binds the pattern only for a non-blank query). The library lists take a `query`
  (title/artists/album for songs, title/artists for albums, name for artists and playlists):
  `UserSongRepository.all/list/observeList/liked/listLiked/disliked/listDisliked/ofPlaylist/listOfPlaylist/
  observeListOfPlaylist` (the playlist ones also by origins and dislike; `playlistOrigins`)
  (`searchClause(index)`, `?3` after a playlist's id), albums/artists/playlists `all/count/random`.
