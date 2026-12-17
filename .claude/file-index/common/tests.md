# File index: tests

Paths are relative to `<module>/src/<commonMain|main>/kotlin/me/knighthat/kreate3/`; checked against
the tree on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Tests mirror the main paths under `src/test/` (`:android`) and `src/androidHostTest/` (the Kotlin
Multiplatform modules: JUnit on the JVM, plus Robolectric in `:database`). `TestFiles.kt` in the
app, database and preferences
tests holds okio shorthands (`tempDirectory`, `writeText`, ...).

- app: `ProfileUserSyncTest`, ui/screen/home/`KeepAtTopOnInsertTest` (the first Compose UI test,
  Robolectric
  with `GraphicsMode.NATIVE`, `v2.createComposeRule`), auto/`AutoNodeTest`, `VoiceSearchTest`,
  `SongSubtitleTest`,
  `ServedArtworkTest`, backup/
  `BackupTest`, download/`SongDownloadsTest` (song kept in a request), musicbrainz/
  `MusicBrainzTest` (MockEngine: best match, query fallback, recording parsing), playback/
  `DataSourceResolverTest`, `JellyfinHlsTest` (HLS addresses, playlist rewrite),
  `CacheCopiesTest` (Robolectric), `SongDataSourceTest` (read order, read-only downloads, the
  downloader's cache move), `LoudnessNormalizerTest`, `LoudnessGainProcessorTest`,
  `PlaybackErrorsTest`, `ShuffledOrderTest`, `KreateShuffleOrderTest`, `PositionSmootherTest`,
  `SongClipsTest` (Robolectric, a real `ExoPlayer`), source/`CoverCacheTest`,
  `LoudnessMeterTest`,
  `MediaStoreScannerTest`, `CoverFilesTest`, `PlaylistFilesTest` (CSV writer),
  ui/navigation/`TopLevelBackStackTest`, ui/screen/detail/`LiveDetailViewModelTest`,
  `YouTubeDetailViewModelTest`, `PlaylistReorderTest` (where a dropped song is saved, both
  orders), source/youtube/`PlaylistQueueTest` (what a playlist's queue actions take),
  `SourceToggleTest`, ui/screen/search/`SearchViewModelTest`,
  ui/screen/home/`OriginChoiceTest`, ui/screen/`SongFiltersTest`, ui/screen/`FuzzyIndexTest`,
  `SearchTextTest`, `ItemSearchTest`, ui/screen/home/`LiveItemsTest`, ui/screen/account/
  `HistoryBucketsTest`, `DownloadedOrderTest`,
  `TimeTicksTest`,
  `UndislikedMessageTest`,
  `UnlikedMessageTest`
  (Undislike all's and Unlike all's message), playlist/`PlaylistCsvTest` (old and new headers,
  durations, quoting, missing headers, grouping, `LocalMatcher`), update/`AppUpdateTest` (version
  order and channels, `releases/latest` answer → update of an ABI, release note formats).
- database: `DatabaseTest`, `DatabaseBackupTest` (cleaned copy too), `ConvertersTest`,
  `MigrationsTest` (hand-written ones, on a database made from the exported schema), paging/
  `SortingTest`,
  repository/ `CleanupRepositoryTest`, `HistoryRepositoryTest`, `StatisticsRepositoryTest`,
  `LocalCatalogRepositoryTest`,
  `MappersTest`,
  `PlaylistRepositoryTest`, `PlaylistImportRepositoryTest`, `RemoteCatalogRepositoryTest`,
  `SearchPatternTest`,
  `SongRepositoryTest`, `UserLibraryRepositoryTest`, `UserRepositoryTest`, `UserScopeTest`.
- preferences: `CodecTest`, `PreferencesBackupTest`, `DataStorePreferenceStorageTest`,
  `PreferenceEngineTest`, `ProfileManagerTest`, `SchemaMigrationTest`, `SecretStoreTest` (device
  secrets too).
- api: `PatreonFilesTest` (pages through the cursor with the token, 401 vs `tier_too_low` vs other
  errors, no address, upload link then PUT without the token and a retry on storage's 403, upload
  refusals, download link then content without the token, missing file, delete tells a file already
  gone), `PatreonAuthTest` (MockEngine: login URL and PKCE challenge, code trade,
  redirect and
  fragment results, refresh rotation, 401 vs other failures, no address, token claims and features,
  profile
  parsing and storing).
  `PatreonUpdatesTest` (latest release of a channel and its file links, no release yet, refusals
  told apart,
  no address).
- discord: `DiscordActivityTest` (text limits, gateway JSON of buttons and assets).
- listenbrainz: `ListenBrainzClientTest` (MockEngine: token check, payloads, refusals, rate
  limit). composeApp: scrobble/ `PlayTrackerTest`, `ListenBrainzScrobblerTest` (`QueuedScrobbler`:
  queue, retries, offline, rejected token, sign in and out), `OpenSubsonicScrobblerTest` (one
  play a request, dropped and kept refusals), `FirstArtistTest`,
  `ScrobbleRecorderTest` (Robolectric, a `SimpleBasePlayer`).
- lastfm: `LastFmClientTest` (MockEngine: sign in page, signed requests, scrobble numbering,
  errors). The patreon code around it has no tests.
- app: notification/`ListenFailureMessagesTest` (an unverified email told once, answers to a tap
  always).
- shazam: `ShazamTest` (signature equal to Metrolist's reference, silence has no peaks and isn't
  sent, resampling, MockEngine request/404/429/match parsing).
- lyrics: `LyricsFinderTest`, `LyricsSourcesTest` (MockEngine), `LyricsParserTest`. app:
  ui/screen/player/`LoadLyricsTest`, `LyricsImportTest` (decoding and reading lyrics files),
  ui/component/`UndoAddTest` (what Undo of Play next and Add to queue takes back),
  `TooltipPlacementTest` (where a tooltip's bubble goes, near a window's sides too).
- provider: jellyfin/ `JellyfinClientTest`, `JellyfinLibraryTest`; opensubsonic/ `OpenSubsonicLibraryTest`, `OpenSubsonicMappersTest`,
  `OpenSubsonicProviderTest`, `ServerStreamTest`, `SelfSignedTrustManagerTest`; youtube/
  `BotGuardTest`, `YouTubeStreamsTest`, `YouTubeLibraryTest`, `YouTubeLinksTest`,
  `YouTubeParserTest`, `YouTubeProviderTest`, `YouTubeSignInTest`.
- app: logging/ `RedactionTest`, `FileLogWriterTest` (level wait, rollover, keep, export of the
  newest file, tail, session
  filter, recent activity).
- Gotchas: `.claude/rules/common/testing.md`.
- more `:composeApp` tests: backup/`LegacyBackupTest` (reading the old app's archive),
  download/`LegacyDownloadsTest`, export/ `AudioContainerTest`, `FileTagsTest`, `SongTagsTest`,
  font/`FontFilesTest`, playback/ `DefaultModesTest`, `PersistentQueueTest`,
  `QueueContinuationTest`, `SleepTimerTest`, `SongFormatRecorderTest`, `SongLoadControlTest`,
  source/opensubsonic/`OpenSubsonicLyricsSourceTest`, ui/component/`PlaylistSongOrderTest`,
  ui/screen/detail/ `EditItemStateTest`, `YouTubePlaylistMovesTest`,
  ui/screen/home/`LibraryOrderTest`.
- more database tests: legacy/`LegacyImportTest`, paging/`KeysetPagingSourceTest`.
- more preferences tests: `GlobalPreferenceStorageTest`.
- provider: `ProxiesTest`, `TestLocales.kt` (a `Locale` as a `DeviceLocale`),
  opensubsonic/`ServerInfoTest`, youtube/ `PoTokenPageTest`, `YouTubeClientsTest`,
  `YouTubeSongDetailsTest`.
- `composeApp/.../download/SongDownloaderFactoryTest.kt`: HLS download of a converted song, its
  note, removal, quality drop, the download request
