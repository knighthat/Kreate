# File index: `:composeApp` commonMain

Paths are relative to `composeApp/src/commonMain/kotlin/me/knighthat/kreate3/`; split by platform on
2026-12-07, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Code every target shares. Android-only code: `android/compose-app.md`, `android/playback.md`,
`android/source.md`.

Root

- `AppRestart.kt` (in `:composeApp`) — `readOnce(preference)` for settings read once by app-wide
  singletons (network
  timeouts/retries, song cache + downloads sizes, image caches); `needed` = one of them changed
  since, lights the settings pages' restart-app button.
- `ServiceSignOut.kt` — sign out of a service that must be told first; every Koin one runs before
  a settings reset deletes the profile's secrets (Discord's in nonfree).
- musicbrainz/`MusicBrainz.kt` — MusicBrainz web service client (Koin single in
  `KreateApplication`): recording `search` (phrase, then loose words), `identify` (`best`: top
  scores, length within 5 s, not live, most releases, earliest), `recording` lookup (credits, ISRCs,
  genres + tags, releases); artist `searchArtists`, `identifyArtist` (top scores, same name, then
  other case), `artist` lookup (area, life span and places, aliases, genres, ISNIs, url links); one
  request a second across callers, named User-Agent.
- playlist/`PlaylistCsv.kt` — `ExportifyCsvColumns` (Spotify playlists exported by Exportify: a
  header with its four `REQUIRED` columns makes the file one, other columns ignored, artists split
  by `;`, rows are `matchOnYouTube` tracks without a playlist name; `exportifyPlaylistName` from
  the file name), `PlaylistCsvColumns` (this app's snake_case columns, `HEADER` the
  export writes; unlike the old app's on purpose so it rejects these files), `LegacyCsvColumns`
  (old Kreate's, import only); reads both kinds (`parsePlaylistCsv`: the kind whose columns the
  header has more of, this app's on a tie; columns in any order, case ignored; a missing,
  repeated or unknown column fails with `InvalidHeaderException`; new rows without a known
  `origin` get none (skipped); old rows: id of digits = device song, else YouTube; `Duration` in
  seconds or `m:ss`), `groupPlaylistRows` (one playlist per playlist name, unnamed rows →
  the file's name, else
  `Playlist-<n>`), `readCsv` (RFC 4180 records via kotlin-csv).
  `CreatedPlaylists.kt` — `CreatedPlaylists` (Koin single): YouTube playlists just made by
  `CreatePlaylistViewModel`, placeholders (`CreatedPlaylist`) on the Playlists tab until
  `libraryPlaylists` lists them, checked every 1 s up to `NETWORK_MAX_RETRIES` times; `settled`
  makes `HomePlaylistsViewModel` reload the live list.
  `PlaylistImporter.kt` — `PlaylistImporter` (Koin single in `KreateApplication`): `readCsv(uri)`
  and the shared entry point `importPlaylists(List<PlaylistToImport>, lookUp)` (any file format's
  rows → new local playlists; YouTube stored from the row (album/artists when it has their ids,
  `credits`), or with `lookUp` looked up again (`lookUpSongs`; dead ones go in from the file, ones
  missing from the answer searched with
  `replacementOf` through `BatchSearches` and replaced (`replaceSong` moves the old rows), else left
  out as `GONE`);
  device songs matched by
  `LocalMatcher` (id + title, else unique title / closest length), OpenSubsonic only stored ones
  or covers of the server set now), Exportify tracks matched by `matchTracks` (one per ISRC, else
  title/artists/length: the
  only stored YouTube song of that folded title within 2 s, else `songMatching` through
  `BatchSearches` with a `SearchCount` on the placeholders; stops on unreachable, 429 or 5 refusals
  in a row → `NOT_SEARCHED`, no match → `NO_MATCH`), `tracksToMatch` (the dialog's count),
  `PlaylistImportReport` with `ImportSkip` reasons,
  `importMessage`/`importFailedMessage`; `importing` (`ImportingPlaylist`s not made yet with their
  `ImportStep`, the Playlists tab's pinned placeholders; `PlaylistImportReport.outcomes` =
  per-playlist `PlaylistOutcome` with `FailedSong`s for the notifications), `startImport(uri)` →
  `ImportTask`
  (one import's placeholders: file name while reading, then one per playlist; steps, done, close).
  Used by the home Playlists tab sheet's "Import from file"
  entry.

notification/

- `Notifier.kt` — message bus (Koin single): `Message` (text, `MessageDuration`, dismissable,
  action, `channel`), `post()` from any code. With no collector (app not started) a message with a
  channel goes to `SystemNotifications`, one without is dropped.
- `AppChannel.kt` — notification channels (PLAYBACK default importance, OTHER default (one-off
  notices only, e.g. a failed restore — not every backup), LOCAL_SCAN low, PLAYLIST_IMPORT low,
  BACKUP default (every build; for now only the cloud backup's failures and the Remote tab's
  restore/save/delete failures, later the local backup too),
  SCROBBLER low (messages about the scrobbler),
  SLEEP_TIMER low +
  `isSilent` (no sound/vibration, `notificationBuilder` sets `setSilent`); the brief foreground
  notification of playback resumption goes to OTHER with `setSilent(true)`, the old `resume` channel
  is deleted at start; message ids 2000+ordinal,
  newest replaces), `Context.createNotificationChannels()` called in `KreateApplication.onCreate`.

source/ (app-side glue for sources)

- `SongDetails.kt` — `songDetails(origin, songId, youTube, openSubsonic)`: a remote song as its
  source has it now, to store it (`PlayedSongRecorder`, `SongStore`).
- `KmpUriMapper.kt` (`commonMain`) — Coil mapper that lets the image loader load a uri-kmp `Uri` (to
  Coil's own
  address).
- `SongStore.kt` — `SongStore.store(songId, origin)` (Koin single): makes sure a song is in the
  `song` table before the user keeps something about it (playlist, reaction); one fetched live is
  fetched with `songDetails` and stored with `savePlayedSong` (added to the library).
  `storeListed(songs)` does the same from the `RemoteSong`s a list gave, asking nothing again.
- `ArtistPictures.kt` — `ArtistPictures.fillMissing` (Koin single; `pictureOf(id, origin)` for one
  artist, the stored picture or the source's, once per run, Discord's presence uses it): asks each
  shown stored artist
  without a picture (not device ones) its source's `Provider.artist` once per run, in the
  background, and stores the picture; artists stored from song credits come without one. Statistics
  uses it.
- `DeviceReactions.kt` — `DeviceReactions`/`DeviceReactionsImpl` (Koin single): album bookmarks
  and artist follows kept on the device for live items, storing the album/artist first when it
  isn't and removing the library entry again when taken back with nothing else kept
  (`removeIfEmpty`); YouTube detail screens use it while signed out.
- youtube/`BatchSearches.kt` — `BatchSearches` (Koin single): paces searches of many songs
  (`searchAll`: a worker on the app scope, batches take turns, one at a time, at most
  `YOUTUBE_SEARCHES_PER_SECOND` starting a second); single searches skip it; batches queue in call
  order. `searchTime` (the
  look-up dialog's estimate), `searchesPerSecond`.

ui/component/ (shared composables; each file that draws something ends with its own previews,
`.claude/rules/phone/previews.md`)

- `Messages.kt` — `MessageSnackbar` and the rest below; its preview is `MessagesPreview.kt` in
  `:android`. `LocalNotifier`/`LocalMessageHost` (provided in
  `KreateApp`), `ShowMessages` (collects only while STARTED, read from `currentStateFlow` — not
  repeatOnLifecycle, lint flags it
  since `KreateActivity` calls setContent in onStart; newest replaces current), `MessageHost` (the
  app scaffold shows it except on Search/SearchResults, which put it above their own bottom bar).
  Screens have no SnackbarHostState of their own.

- `ProfileUserSync.kt` (its test is in `android/src/test`) —
  keeps DB `user` table in step with `ProfileManager` ids; implements `ActiveUser`. Both apps
  bind it.

export/ (a downloaded song written to a file; bound in `:android`'s `DownloadModule.kt`)

- `FileTags.kt` (`commonMain`) — `TagKeys` (the tags an export writes; never loudness or the
  source's
  address), `TagPicture`, `FileTags`, `SongTags` (edits replace, known values only fill, same for
  the cover) and `FileTags.with`.
- `AudioContainer.kt` (`commonMain`) — the kind of file told by its first bytes (`audioContainerOf`,
  `holdsOpus`).

scrobble/ (what is listened to, told to ListenBrainz, the OpenSubsonic server and, in patreon,
Last.fm)

- `Scrobbler.kt` (`commonMain`) — `ScrobbleTrack` and the interface the playback service tells
  (`nowPlaying`, `listened`), every one Koin has.
- `PlayTracker.kt` (`commonMain`) — `listenThreshold` (half the song or 4 minutes) and
  `PlayTracker`, the played time of one play in the song's time.
- `ScrobbleService.kt` (`commonMain`) — what one service differs in (`batchSize`, `artistOf`,
  `accepts`, `nowPlaying`, `submit` → `SendResult`).
- `QueuedScrobbler.kt` (`commonMain`) — one per service: queues then sends, sign in and out,
  `FlushResult`, a rejected sign in isn't tried again until a sign in or `sendNow`;
  `ListenRetryScheduler`, `ListenFailureReporter` (`:android`'s `ListenFailureMessages`),
  `NetworkStatus` (nothing is sent offline).
- `ListenQueue.kt` (`commonMain`) — `QueuedListen`s waiting to be sent, one JSON file per service
  and profile in `noBackupFilesDir/profiles/<id>/` (`listenbrainz_queue.json`,
  `lastfm_queue.json`, `opensubsonic_queue.json`), 10,000 at most.
- `ScrobblerSettings.kt` (`commonMain`) — interface over a service's switches and account, and
  `PreferencesScrobblerSettings`.
- `ListenBrainz.kt` (`commonMain`) — `ListenBrainzService` (through `:listenbrainz`, batches of
    100) and `ListenBrainz` (token sign in).
- `OpenSubsonicScrobble.kt` (`commonMain`) — `OpenSubsonicScrobbleService` (plays reported by
  song id, one a request, error mapping) and `OpenSubsonicScrobblerSettings`
  (`OPEN_SUBSONIC_REPORT_PLAYS`; the account is the server's address and user).
- `FirstArtist.kt` (`commonMain`) — the one artist Last.fm gets: the user's own first, else the
  first credit (`SongRepository.sourceValues`, credit order) under the user's name for it.

recognition/ (`commonMain`)

- `SongRecognizer.kt` — `SongRecognizer` (start/cancel/`finish(heard)` → `RecognizedSong?`, Koin
  single) and `RecognizedSong` (title, artist, album, cover, `explicit`, `pageUrl`, `searchQuery`).

utils/ (`androidMain`) — also `DeviceKind.kt` (`Context.isTelevision`: TV UI mode or the
leanback feature; F-Droid page addresses of both apps).

`NetworkModule.kt` — `expect` `networkModule(debug)`, the Koin module of the app's Ktor client:
`androidMain` OkHttp (shared `OkHttpClient` with timeouts/retries from Preferences and HTTP/2 pings
every 15 s, `HttpClientFactory`, proxy variant, request log), `jvmMain` CIO (timeouts from
Preferences, request log, the app proxy read at start: plain HTTP proxies only, SOCKS and
proxies with a sign in block requests). `HttpClientDefaults.kt` (`commonMain`) — `appJson()` and
`HttpClientConfig.appDefaults` (JSON bodies, retries on server errors).

- `notification/` — `commonMain`: `Notifier.kt` (`Message`, `MessageDuration`, `Notifier` and
  `SystemMessages`, which `:android`'s `SystemNotifications` implements) and `AppChannel.kt` (the
  channel names and `notificationId` only); `androidMain`: `NotificationChannels.kt` (`id`,
  `titleRes`, `descriptionRes`, `importance`, `isSilent` of an `AppChannel`,
  `createNotificationChannels`) and `UndoMessage.kt` (`undoMessage`); every other notification
  class stays in `:android`.
- `ui/component/Messages.kt` (`commonMain`) — snackbar messages: `LocalNotifier`,
  `LocalMessageHost`, `MessageHost`, `MessageSnackbar`, `ShowMessages` (details in `phone/ui.md`).
- `ui/screen/SearchText.kt` (`commonMain`) — what a screen's search bar holds, in its view model:
  `text` for the bar, `query` (trimmed, distinct) for the list, `current`, `type`, `clear`, the
  bar's `fuzzy` toggle (starts as the General setting says, kept by the view model, `setFuzzy`) and
  `request`
  (`SearchRequest`: the query, empty while a fuzzy one is under the minimum characters).
- `ui/screen/FuzzyIndex.kt` (`commonMain`) — `FuzzyIndex`: a list's searchable text read and folded
  once (kmatch's `Fuzz.ratio`), `search(query, cutoff)`: items containing the whole text first, then
  those where every typed word resembles a word of any field (score ≥ the cutoff), best first.
- `ui/component/SourceNames.kt` also has `LyricsProvider.sourceRes`.

ui/theme/ (`commonMain`)

- `ColorPalette.kt` — one Material 3 scheme as ARGB `Long`s, no UI toolkit (each frontend makes
  its own color type: Compose `Color(value)`).
- `ColorPalettes.kt` — `ColorPalettes.of(isDark, contrastLevel)`: the six static schemes (light and
  dark × normal, medium, high), what `colors.xml` held before.
- `Theme.kt` — `KreateTheme(themeMode, contrastLevel, colorSeed, fontFamily)`, `kreateColorScheme`
  (its colors, for previews), `LocalColorSeed`: palette → Material 3
  scheme, thumbnail seed (material-kolor), the black and white schemes, dynamic color through
  `SystemTheme.kt`;
  `ColorFamily`, `seedContrast`.
- `ThemePresetColors.kt` — each `ThemePreset`'s hand-picked light and dark colors and the scheme
  mixed from them
- `SystemTheme.kt` — `expect` `dynamicColorScheme(darkTheme)` (Android 12+ wallpaper colors, `null`
  elsewhere) and `SystemBarIcons(darkTheme)`; actuals in `androidMain` and `jvmMain`.
- `ChartColors.kt` — fixed chart palette per light/dark, `MaterialTheme.chartColors`,
  `Color.onChart()`. `Type.kt` — `appTypography(family)`.
- `InterFont.kt` — `rememberInterFontFamily()` (bundled variable Inter, one entry per weight of
  `weights`, from `composeResources/font/inter.ttf`), `INTER_NAME`.

preferences/ (`commonMain`, actuals in `androidMain` and `jvmMain`)

- `PreferenceDsl.kt` — `Preference<T>`/`Secret` `.collectAsStateWithLifecycle()` as Compose state:
  `expect`,
  Android (phone and TV) uses the lifecycle-aware collector, JVM plain `collectAsState`.

Texts (`commonMain/composeResources/values/`, see `strings.md`): the shared code's strings and
plurals,
read as `Res.string.x`; `androidMain/res/values/` holds the texts code reads as `R.string`
(notifications, enum labels, services, `MediaItem` subtitles) and copies of the ones `R.string`
readers still need, in the files of the same names (`*.strings.xml`, `plurals.xml`). New
in `commonMain` for them: `ui/component/UiText.kt` (`UiText`
`Res`/`Plural`/`Plain`/`Join`, `asString()` in a composition, `get()` in a coroutine),
`ui/component/DecimalText.kt` (`decimalText`, `expect`, actuals in `androidMain` and `jvmMain`).
With them: `notification/UndoMessage.kt` (suspend `undoMessage(text, undo)`),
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

Also in `commonMain`: `AppRestart.kt`, `AppRestarter.kt`, `ServiceSignOut.kt`,
`playlist/PlaylistSong.kt`, `source/DeviceReactions.kt`, `source/SongDetails.kt`,
`source/SongStore.kt`, `source/local/LocalScanNotifier.kt`, `source/local/LoudnessMeter.kt`,
`source/youtube/BatchSearches.kt`, `ui/component/CoverEditMode.kt`,
`ui/screen/detail/ShareLinks.kt`, `ui/screen/settings/data/DeviceStorage.kt`,
`ui/screen/settings/network/opensubsonic/OpenSubsonicSettingsViewModel.kt`,
`ui/screen/settings/network/youtube/YouTubeAccountViewModel.kt`. And `LanguageSelector.kt` (takes a
BCP 47 tag, not a `Locale`), `musicbrainz/MusicBrainz.kt`, `playlist/PlaylistCsv.kt`
(`parsePlaylistCsv` and `readCsv` take the file's text, not a `Reader`),
`playlist/CreatedPlaylists.kt`, `source/ArtistPictures.kt`.
