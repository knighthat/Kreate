# File index: `:android` root, notification, auto, download, utils, res

Paths are relative to `android/src/main/kotlin/me/knighthat/kreate3/`; split by platform on
2026-12-07, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Root

- `KreateApplication.kt` — `startKoin` with every module; global `CoroutineScope` single;
  `ProfileUserSync` bound as `ActiveUser`; Coil `ImageLoader` factory (disk cache size 0 = none, its
  folder `imageCacheDir()` deleted); `restartAfterPlayback()` (restart inside
  `PlaybackLifecycle.restartAround`, so the player's writes finish first); member
  `internal fun restart(configure)` (clear task, relaunch via the enabled launcher alias,
  `exit(0)`; used by wizard done/skip and backup restore).
- `PictureInPictureWindow.kt` — picture-in-picture window (Android 11+,
  `Preferences.PICTURE_IN_PICTURE`):
  `Context.pictureInPictureParams` (1:1 cover / 16:9 lyrics, previous/play-pause/next
  `RemoteAction`s, auto-enter on 12+), `PictureInPictureReceiver` (buttons → `PlaybackController`).
  `KreateActivity` keeps the params current while shown and enters from `onUserLeaveHint` on 11.
- `KreateActivity.kt` — main activity: splash (waits on prefs), setup-wizard gate,
  `SETUP_WIZARD_SKIP_ACTION` handling, `OPEN_PLAYER_ACTION` (media notification tap, from onCreate
  or onNewIntent) → `KreateApp` expands the player sheet (unless `NOTIFICATION_OPENS_PLAYER` is
  off), starts `LocalMusicScheduler`, hosts `KreateApp`. `ACTION_VIEW` of an audio file ("Open
  with", manifest filter `audio/*` + ogg/flac, content/file) → `OpenedFiles.item` →
  `PlaybackController.play` + opens the player; `null` → `error_open_file` message. A
  `music.youtube.com` link (`ACTION_VIEW`, filter on /watch /playlist /browse/ /channel/, not
  verified) or text shared to it (`ACTION_SEND` text/plain) → `YouTubeLinks.find`: a song plays
  (`songDetails` → `toLiveMediaItem`) and the player opens, an album/artist/playlist goes to
  `KreateApp(openRoute)`, which collapses the player and pushes it; anything else →
  `error_open_link`.
- `ProfilesActivity.kt` — list/add/switch/delete profiles.
- `NonFreeNet.kt` — two copies, one per platform set: `android/src/nonfree/…` (github, patreon:
  `nonFreeNetModules(isSetup)` = `presenceModule` + `shazamModule` + `nonFreeLyricsModule` + the
  `SongRecognizer` binding)
  and `android/src/foss/…` (`NonFreeNetOff`, created at start: turns `DISCORD_ENABLED` and
  `SHAZAM_ENABLED` off, and moves `LYRICS_SOURCE` off the left-out sources, in each profile once
  it's active and loaded, and again whenever they come
  back on, like after a settings reset); `KreateApplication` adds them.
  `BuildConfig.NON_FREE_NET` says
  which build it is. `android/src/foss/AndroidManifest.xml` removes `DiscordCallbackActivity`,
  `DiscordSignInActivity` and
  `RECORD_AUDIO`.
- `PlatformModule.kt` — one per platform in `android/src/<platform>/…` (`platformModule`, what only
  that build has; patreon: `PatreonAuth` on the app's `HttpClient` with `PATREON_REDIRECT`,
  `PatreonSession` (at start), `PatreonAccount` (at start), `PatreonFiles`, `RemoteBackups`,
  `CloudBackups` (at start), `PatreonUpdates`, `PatreonUpdater` as `AppUpdater`,
  `RemoteBackupsViewModel`, the
  `RemoteBackupPage`, the Patreon page as `PlatformEntries`, `PatreonGate` as `AppGate`; github:
  `GitHubUpdater` as
  `AppUpdater`; foss: `AutoUpdateOff` (at start));
  `KreateApplication` adds it.
- update/ — `AppUpdater.kt` (in `main`: the interface a self-updating build registers in Koin,
  `UpdateState` (Idle, Checking, UpToDate, CheckFailed with an optional `UpdateRefusal` (why the
  account can't have updates + its button), Available, Downloading, Installing with the
  system's confirmation, Failed with `UpdateFailure`), `AppRelease`, `AppVersion` (tag/versionName
  parse, order and `channel`, betas before their release), `parseReleaseNotes` (`### Added`/`Added:`
  headings
  into a `Changelog`)); under `android/src/updater/` (github and patreon): `ApkUpdater.kt` (the
  shared updater: checks on screen once a day unless `AUTO_UPDATE_MODE` is OFF, `checkNow` from the
  settings; a refusal told once per run on its own; deletes `cacheDir/updates/` before each check,
  downloads the APK there (a 403 asks `renew` for another link once), checks size + sha256 when
  given, installs with a `PackageInstaller` session (no prompt on Android 12+ once it installed
  itself); `noBackupFilesDir/update_check_last` (epoch ms of the last answer) and
  `update_ignored_version`; reopens a confirmation left unanswered, fails when its session is
  gone), `ReleaseApk.kt` (`apkName(abi)`, `abiOf(versionCode)`, `UpdateRefusedException`),
  `UpdateInstallReceiver.kt` (session answers → `onInstallStatus`); under `android/src/github/`:
  `GitHubUpdater.kt` (`releases/latest` of knighthat/kreate), `GitHubRelease.kt` (answer model,
  `updateFor(versionName, abi)`); both platforms' `AndroidManifest.xml` have
  REQUEST_INSTALL_PACKAGES, UPDATE_PACKAGES_WITHOUT_USER_ACTION and the receiver;
  `AutoUpdateOff.kt` (in `main`, registered by foss: keeps `AUTO_UPDATE_MODE` at OFF once loaded).
- patreon/ (under `android/src/patreon/`, patreon build only; `:api` does the requests) —
  `PatreonSession.kt` (`member`: `PatreonMember(claims, profile)` decoded from the device
  secrets once per change, `null` signed out; `has(feature)` from the token's `features`;
  `PatreonMember.canUseApp` = the token has `PatreonFeature.APP`),
  `CloudBackups.kt` (at start: `start` enqueues `CloudBackupWorker.kt` now, network + battery not
  low; `run` skips while signed out, `CLOUD_BACKUP` off or no `backups` feature; backs up when
  `noBackupFilesDir/cloud_backup_last` (epoch ms) is a week old or more: cleaned `Backup.export` to
  `cacheDir/cloud_backup.zip`, `PatreonFiles.upload` as `kreate_backup_<date_time>.zip`, writes
  the time, `RemoteBackups.forget`; then a delayed `cloud_backup_next` worker for the rest of the
  week; offline → retry with backoff, too large / storage full → failure told on
  `AppChannel.BACKUP`, tried next week),
  `RemoteBackups.kt` (at start; `active`: signed in + `backups` feature + `CLOUD_BACKUP`;
  `list()` keeps the files in memory with the token they were asked with, asks again only once
  it changed, through `PatreonAccount.withToken`, and each time deletes downloaded copies no
  longer online; `download(file)` to `<external files>/cloud_backups/<name>` (`.part` until
  whole), a kept copy of the same size is used again; `delete(file)` deletes online; a deleted
  one, or one `download` finds gone (404), is taken off the kept list without asking for it
  again, and its copy deleted),
  `PatreonAccount.kt` (`PATREON_REDIRECT` = `kreate3://patreon/done`; device sign in in
  `Secrets.PATREON_*`, state from `PatreonSession`; `PatreonAccountState` (SignedOut, SigningIn,
  SignedIn (profile)); `start` →
  login URL (null + message without an API address), `finish(uri)` from the callback, `abandon`
  on resume without an answer, `signOut` forgets the three secrets; `withToken(request)` refreshes a
  token within 5 min of
  expiry or refused (401) once, one refresh at a time (`Mutex`, reads the token again after
  waiting), signs out on the refresh's 401; at start, refreshes a token without the `features`
  claim once; `checkMembership` + `checking` refresh on request, failures told),
  `PatreonCallbackActivity.kt` (exported, `kreate3://patreon/done` in
  `android/src/patreon/AndroidManifest.xml`, hands the answer over and brings the app back),
  `PatreonUpdater.kt` (the `ApkUpdater` of patreon: `PatreonUpdates.latest` through
  `withToken`, signed out / not a patron → `UpdateRefusal` (Sign in → Patreon page, Upgrade →
  `HOMEPAGE_URL`), a refused link asked for again).
- patreon/lastfm/ (under `android/src/patreon/`; `:lastfm` does the requests) — `LastFmModule.kt`
  (`lastFmModule`, included by `platformModule` with `BuildConfig.HAS_LASTFM`),
  `LastFmService.kt` (the `ScrobbleService`: first artist, only songs over 30 s), `LastFm.kt`
  (`LASTFM_REDIRECT` = `kreate3://lastfm/callback`, `start`, `abandon`, `finish(uri)` takes an
  answer only while waiting, sign out, send), `LastFmCallbackActivity.kt`.
- scrobble/`LastFmOff.kt` (in `main`, registered by github, foss and a patreon build without the
  API account: keeps `LASTFM_ENABLED` off).
- presence/ — Discord's Rich Presence on the app's side (`:discord` does the protocol). Only
  `Doing.kt` and `DiscordCovers.kt` are in `main`; the rest is under `android/src/nonfree/`, left
  out
  of foss. `PresenceState` is registered in `KreateApplication` for every build.
  `PresenceModule.kt` (`presenceModule(isSetup)`: a Ktor client without read timeout through the
  network proxy (named `discord`), `DiscordAuth`/`DiscordClient` with `BuildConfig.DISCORD_APP_ID` /
  `DISCORD_REDIRECT_URI`, `DiscordPresence` created at start once set up, a `ServiceSignOut` named
  `discord` calling
  `DiscordAccount.forget`), `DiscordAccount.kt`
  (tokens in `Secrets.DISCORD_*`; `access(profile, force)` refreshes a day ahead or when the gateway
  refused it, saves only while that profile is active, forgets them on `invalid_grant` and posts
  the signed-out notice;
  `DiscordAccountState`; `start` → URL to open,
  `finish(uri)` from the callback, `abandon` on resume without an answer, `refreshUser` once per
  profile, `signOut` revokes, `forget` = the same, returning once forgotten),
  `DiscordCallbackActivity.kt` (exported, `kreate3://discord/callback`,
  own task, hands the answer over and brings `KreateActivity` back),
  `DiscordSignInNotification.kt` (OTHER channel, id 8000: "Signed out of Discord" with a Sign in
  button, taken back on a finished sign in), `DiscordSignInActivity.kt` (not exported, the button's
  target: `start()` and opens the page; an activity because a receiver can't open another app from
  a notification on Android 12+), `Doing.kt` (`Doing.Listening`/
  `Browsing`/`Searching`, `BrowsedKind`, `PresenceState` (player's song + page on screen),
  `ShowOnDiscord`/`ShowBrowsingOnDiscord`/`ShowSearchingOnDiscord` composables, off in previews;
  called by the album/artist/playlist detail scaffolds and `SearchResultsScreen`),
  `DiscordPresence.kt` (picks the song over a page, pages shown for YouTube only, a page reads item
  name / creator / "Viewing …", per-source switches, English texts from `DiscordTexts.kt` (literals
  on purpose), YouTube covers as YouTube's URL at `DISCORD_COVER_SIZE`, others uploaded, the
  artist's
  picture through `ArtistPictures.pictureOf`, `app_logo` fallback, connection while enabled + signed
  in
    + something shown or shown in the last minute, per profile; `REJECTED` → forced refresh, a
      failed
      refresh retried after 1 min), `DiscordCovers.kt` (resolution stops, size stops by
      `BINARY_SIZES`, `snapSettings`, also used by UI settings), `CoverUploads.kt`
      (`CoverUploads.publicUrl(models)`:
      first cover that loads at the setting's size, MD5 of its pixels, JPEG shrunk to the network's
      limit,
      litterbox `1h`, reused 55 min, a failure waits 10 min).
- `AppLanguage.kt` — app language, per profile in `Preferences.LANGUAGE` (empty = the device's):
  `available` from `BuildConfig.LANGUAGES` (English + the
  `composeApp/src/commonMain/composeResources/values-*`
  folders with a `*.strings.xml`, listed by `android/build.gradle.kts`), `displayName` in the
  language itself,
  country/script only when two share a language; `select` (settings), `follow` (started by
  `KreateApplication`: shows each profile's language once it loads, a restored one too) and
  `takeFromSystem` (config change: a pick in the system's settings goes to the active profile). What
  is shown: Android 13+ `LocaleManager`, older the `app_language` SharedPreferences read by
  `wrap` in `attachBaseContext` of the application, both activities and both services (a change
  restarts the app there); that file also holds the last shown tag.
- `AppIcon.kt` — launcher icon choice (BLACK default, GRADIENT): enables one manifest
  `activity-alias` of `KreateActivity`, state lives in PackageManager, not Preferences.
- `ProfileSwitcher.kt` — switch/delete profile from `ProfilesActivity` (global scope):
  `PlaybackLifecycle.restartAround` (inside it `LocalMusicScheduler.cancelScans` first, instant +
  periodic), waits for `ActiveUser` + `Preferences.awaitProfile`, then in `finally` `scanNow` +
  `schedule` with the new profile's interval.
- `ViewModelModule.kt` — Koin: every `viewModel { }` declaration. Add new ViewModels here.

notification/

- `LocalScanNotifications.kt` — LOCAL_SCAN's two notifications (Koin single): scan (3000:
  indeterminate bar → "N songs scanned") and loudness (3001: `measured/total` bar, ≤1 update/s → "
  analyzed/total"; failed songs as group children 3100+, max 40, summary subText is the group
  header). `clearStale()` at app start drops ongoing progress left by a killed process. Called from
  `LocalMusicWorker`/`LoudnessWorker`.
- `PlaylistImportNotifications.kt` — PLAYLIST_IMPORT channel (low) (Koin single, fed by
  `ImportTask`): one ongoing progress notification per import (7000, tag per import id: the names,
  the step or "Searching x of y" with a determinate bar, ≤1 count update/s), then one result per
  playlist (7001, tag per placeholder key): "imported successfully" with "All N songs were found on
  YouTube Music" (every song looked up or searched) or "were imported", else "imported with
  errors"/"couldn't be imported" as a group summary whose subText (the only text shown) is that
  title, each song not imported a child (7002, max 20, playlist name as subText, reason as text);
  `clearStale()` at app start. The import's snackbar has no channel, so no OTHER notification.
- `DownloadNotifications.kt` — DOWNLOADS channel, three groups (downloading 6000 = the download
  service's foreground summary, downloaded 6001, failed 6002); one child per song tagged with its
  download id (6010/6011/6012) with its cover (`smallCover`, loaded on the global scope), max 12 per
  group; downloading child has Pause + Cancel (Resume + Cancel once stopped, "Waiting for Wi-Fi" /
  battery text), summary has no buttons (Android never shows a group summary's own buttons);
  paused/battery-waiting children in their own group (Android drops a group's children with the
  service's summary when it stops); summaries posted 1 s later (coalesced, Android sheds fast
  updates), count = listed + posted in the last 3 s; failed child has Retry (re-adds the request to
  `SongDownloadService`), downloaded child has
  Play/Next/Queue (`DownloadedSongAction` → `PlaybackService`, data = download id);
  `clearStale()` at app start.
- `SystemNotifications.kt` — internal helpers `Context.canPostNotifications()`,
  `notificationBuilder(channel)` (icon `ic_splash` like the media one, tap = launch intent),
  `notify(id, n)` (no-op without POST_NOTIFICATIONS); `SystemNotifications.post(Message)` (action
  button dropped unless it opens a web page, `Message.actionLink`).
- `ListenFailureMessages.kt` — a `ListenFailureReporter`, one per scrobbling service: "Couldn't
  send listens: reason" on SCROBBLER (snackbar on screen, else a notification); an unverified email
  has a
  Verify button and is told once per app run, and on every send the user asks for (snackbar only).

recognition/

- `ShazamSongRecognizer.kt` (under `android/src/nonfree/`, not in foss) — the bound
  `SongRecognizer`:
  records the microphone (`AudioRecord`,
  16 kHz mono 16-bit, 44.1 kHz when 16 kHz isn't offered, 20 s at most) on a thread of its own,
  `finish` hands the raw PCM and the app's locale to `:shazam`'s `Shazam` (the search query is
  the `q` of Shazam's YouTube Music search, else title + artist); a microphone that
  couldn't start throws on `finish`.

download/

- `SongDownloadService.kt` — Media3 `DownloadService`, dataSync foreground, no scheduler; re-applies
  the battery pause after `onCreate` (Media3 resumes all there), `ACTION_CANCEL` (data = id),
  `leave` for the active user only.
- `DownloadModule.kt` — Koin: `DownloadNotifications`, `DownloadManager` (no requirements),
  `SongDownloads`, and the song export (`AudioTagger`, `SongTagsReader`, `SongExporter`).

export/

- `TagLibTagger.kt` — `AudioTagger` over TagLib (`io.github.kyant0:taglib`, only this app carries
  it), a duplicated file descriptor for each call.
- `EmbeddedLyrics.kt` — reads the lyrics tag of a device song's file (TagLib, no pictures) for the
  lyrics page, `null` when there is none.

auto/ (Android Auto, browsed through `PlaybackService`)

- `AutoNode.kt` — media ids of the browse tree, `auto:`-prefixed: `Root`, `Section(Tab)`,
  `Collection(tab, origin, key)` (key = id at the origin, DB id for an app playlist),
  `Song(list, songId)`; `parse` returns `null` for anything else (source song ids).
- `AutoLibrary.kt` — root → the 4 home tabs (albums/artists as grids), same items and order as
  the home tabs with their `HOME_*_ORIGINS` / `HOME_*_EXCLUDED_ORIGINS` filters (DB `list()` +
  `live*` from `LiveLibrary.kt`);
  albums/artists/playlists browsable or playable by `AUTO_*_TAP`; `queue(id)`: collection songs
  (shuffled for PLAY_RANDOMLY) or a song + those below it (Songs tab: radio while
  `HOME_SONGS_TAP_RADIO`). Collection songs like the detail screens (YouTube artist = top songs,
  YouTube playlist = every continuation). Auto's song rows (only those, not the app's items or the
  queue) have the subtitle `{artists} • {album}` (`songSubtitle`, no dot when one part is missing);
  an album's songs show only the artists, an artist's only the album. `songsOf(tab, item)`: a
  collection's playable songs, unshuffled, for `VoiceSearch`.
- `VoiceSearch.kt` — "play … on Kreate": `queue(query, extras)` searches the origins of
  `AUTO_VOICE_SEARCH_ORDER` not in `AUTO_VOICE_SEARCH_SKIPPED` in turn (LOCAL = the library via the
  repos' `listSearch`, YouTube search + signed-in playlists, OpenSubsonic `searchLibrary` +
  playlists), first origin with a match wins; best match by `nameScore` (same 3 / starts 2 / holds
  1, case ignored, +1 for the heard artist), ties songs > artists > albums > playlists; a song plays
  with radio, a collection with all its songs. `VoiceRequest` reads the Assistant's
  `MediaStore.EXTRA_MEDIA_*` (focus narrows the kinds). `anything()`: liked song listened longest →
  song listened longest → random library song, + radio. `voiceSearchOrigins` decodes the prefs.
- `ArtworkProvider.kt` — non-exported `ContentProvider` (`<applicationId>.artwork`) serving covers
  as JPEG through the app's Coil loader (http/https/content and the player's cover files,
  `isServedSource`); `Context.autoArtworkUri` (`content://<pkg>.artwork/cover?source=…`, idempotent;
  Auto's browse items, `smallCover` at `SMALL_COVER`), `Context.grantArtwork(package)` (prefix read
  grant to the browser), `MediaItem.withServedArtwork` (queued songs, address also has
  `song`/`origin`/`album`: the player's `songThumbnailModels` at `HEADER_ARTWORK`; applied by
  `PlaybackService.queued` and `PersistentQueue`'s restore, so Auto's player, the notification and
  the lock screen load covers here), `Uri.coverSource()` (unwrap, `null` for a device song queued
  without a cover; used by `thumbnailModel`/`songThumbnailModels`), `Context.smallCoverJpeg`
  (`smallCover` as bytes, for the resumption card's `artworkData`). Manifest also declares Media3's
  `MediaButtonReceiver`.
  Manifest: service actions `MediaLibraryService` + `MediaBrowserService`,
  `com.google.android.gms.car.application` → `res/xml/automotive_app_desc.xml`; `KreateActivity`
  takes `MEDIA_PLAY_FROM_SEARCH` and starts `PlaybackService` with `VOICE_SEARCH_ACTION`.

preferences/ — (`PreferenceDsl.kt` is in `:composeApp`)

utils/ — (`PermUtil.kt`, the audio/notification permission helpers, is in `:composeApp`)
`ScrollbarModifier.kt` (
`Modifier.verticalScrollbar`).

English texts: none in this module but patreon's: the phone's texts live in `:composeApp`
(`commonMain/composeResources/values/` for what composables read, `androidMain/res/values/` for what
code reads as `R.string`: notifications, enum labels, services), by kind (`common` app name,
sources,
units; `statuses`; `settings`; `actions` buttons and menus; `screens` titles, tabs, section headers,
screen texts; `semantics` icon descriptions; `wizard`; `dialogs`; `messages` errors and snackbars;
`statistics`; `notifications`; `constants` enum values; `plurals.xml`); which prefix goes where:
`.claude/rules/common/strings.md`. Texts only the patreon build uses (sign in, cloud and remote
backups)
sit in `android/src/patreon/res/values/`, same file names.

res: `res/resources.properties` (default `en-US`, for the generated locale config),
`res/raw/terms_of_service.txt`, `res/raw/changelog.json` (empty release notes; each platform
flavor's own `android/src/<flavor>/res/raw/changelog.json`, written by `bump.sh` from
`android/changelogs.yml`, replaces it), `res/raw/keep.xml` (keeps AboutLibraries' generated
`raw/aboutlibraries` through resource shrinking; overrides for POMs lacking details in
`android/aboutlibraries/licenses/`), (Inter is in `:composeApp`'s `composeResources/font/`); source
SVGs for launcher/splash in
repo-root `assets/`. `android/src/debug/res/xml/network_security_config.xml`: debug builds' copy of
`:composeApp`'s, also allowing plain HTTP to `10.0.2.2` (local test servers).
