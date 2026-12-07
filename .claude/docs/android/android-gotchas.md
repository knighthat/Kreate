# Android platform gotchas

## Starting playback from the background (Android 16)

Seen on API 36, targetSdk 37, building the sleep timer's Restart button:

- `player.play()` from a service the user didn't bring to the front logs
  `AS.HardeningEnforcer: AudioHardening focus request … ignored` and ExoPlayer pauses itself.
- Media3's `MediaSessionService` goes foreground only after playback starts, too late. Its
  `onPlayRequested` foreground trick covers API 31–32 only.
- What works: `ServiceCompat.startForeground(service, ownId, notification,
  FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)` **before** `play()` (a notification-button PendingIntent
  grants a ~30 s foreground-start allowance), then let Media3 take over.
- Use a notification id of its own (sleep timer: 4001): when Media3 calls `startForeground(1001, …)`
  the system **removes** the previous foreground notification. If nothing plays, `stopForeground`
  it yourself.
- Implemented in `SleepTimerRunner.restart` + `PlaybackService.startForegroundWith`. Media3 sources
  for reading internals are in the Gradle cache (`media3-session-<version>-sources.jar`).

## Android Auto through a Media3 `MediaLibraryService`

Learned building `auto/` and `PlaybackService`'s library callback (media3 1.11.1, read from the
sources jar; not yet checked in Auto or the Desktop Head Unit):

- Auto is a **legacy** browser (`MediaBrowserCompat`): its taps arrive as `playFromMediaId`, which
  Media3 turns into `onSetMediaItems` with a single item holding only the media id. So the id must
  say how to find the item again (`AutoNode`), and the callback tells it apart from the app's own
  items (which carry `EXTRA_ORIGIN`).
- Voice requests ("play … on Kreate") reach the session as `playFromSearch`, which Media3 turns into
  `onSetMediaItems` with one item whose `requestMetadata` holds `searchQuery` (empty for
  "play music") and the Assistant's `MediaStore.EXTRA_MEDIA_*` extras. A failed future only logs;
  `sendError(controller, …)` is what puts a message on Auto's screen. The phone's Assistant sends
  `MEDIA_PLAY_FROM_SEARCH` to an activity instead (`KreateActivity` forwards it to the service).
- The default `onSubscribe` asks `onGetItem` for the parent and rejects it unless that returns a
  browsable item, and Auto subscribes to every list it opens. Either answer `onGetItem` for every
  parent or override `onSubscribe` (done: accept any parsable parent).
- Artwork must be a local `content://` or `android.resource://` URI, for browse rows (`iconUri`)
  **and** the playing item (`ART_URI`/`ALBUM_ART_URI`/`DISPLAY_ICON_URI`), per Google's "Display
  media artwork" page. Web, OpenSubsonic and MediaStore addresses show nothing, so covers go through
  `ArtworkProvider` (not exported; `grantUriPermission` with `FLAG_GRANT_PREFIX_URI_PERMISSION` to
  the browsing package).
- Media3 has no per-controller hook for metadata: the playing item's `artworkUri` goes to Auto
  as-is, and the app's own `MediaController` sees the same items. Anything Auto needs on the playing
  item lands in the shared queue items (hence `withServedArtwork` + `coverSource()`).
- Large browse results are cut by Media3 to fit the binder limit (`truncateListBySize`); Auto
  usually asks for page 0 with `Int.MAX_VALUE` items.
- Media3 decodes a bitmap for a browse row only when it carries `artworkData`; with only
  `artworkUri`, nothing is decoded in the service.
- Root children become Auto's tabs (up to 4); `EXTRAS_KEY_CONTENT_STYLE_BROWSABLE`/`_PLAYABLE` on
  a browsable item set its children's list or grid layout.

## Intents that ask the UI to do something

`KreateActivity` calls `setContent` in `onStart`, and an intent to a running activity reaches
`onNewIntent` before `onRestart`/`onStart`. A one-shot event (a `Channel`, a consumed flag) that
the old content takes is lost when `onStart` replaces the content and cancels its effect, e.g.
mid-animation. Seen with the media notification's `OPEN_PLAYER_ACTION`: the app came back with the
player collapsed. Keep the request as state until the UI has acted on it, then clear it from the
UI (`KreateApp(openPlayer, onPlayerOpened)`).

`KreateActivity` is `singleTop`. In standard mode (until 2026-12-07) a link opened while the app
was up started a second copy of the activity, and the link that had started the app, sent again,
only brought it to the front: Android reported it delivered but neither `onNewIntent` nor
`onCreate` ran. `singleTask` was tried before and rejected: a launcher icon tap closed what sat
above (`ProfilesActivity`, file pickers). `singleTop` only reuses the copy on top, so an intent
arriving while another activity covers it, or sent into the caller's own task, still makes a copy.

## Media3 playback resumption

Learned adding `onPlaybackResumption` (media3 1.11.1, read from the sources jar; checked on an API
36
emulator 2026-11-16: after a reboot System UI shows the resume card and its play button resumes the
saved song at its position):

- The card shows only in fully expanded Quick Settings; the half-open shade shows active media only
  (System UI's design). On a slow emulator it fades in a few seconds after the panel opens, so a
  screenshot taken at once shows no card. Check `dumpsys activity service
  com.android.systemui/.SystemUIService dependency DumpController MediaDataManager`: an entry with
  `resumption=true` means System UI has the card.
- With nothing saved, `onPlaybackResumption` throws, System UI logs `ResumeMediaBrowser: Subscribe
  error … recent.root` and shows no card. That is expected, not a failure.
- System UI keeps an app on its resume list only after it saw the app's media notification and
  connected to its browser (`MediaResumeListener: Testing if we can connect`).

- It's on only while `androidx.media3.session.MediaButtonReceiver` is in the manifest
  (`MediaSessionLegacyStub.canResumePlaybackOnStart`). Without it, Media3 refuses System UI's
  recent root, so the system's media controls have no card to resume from.
- System UI's `isRecent` root and its children are answered by Media3 before the library
  callback's `onGetLibraryRoot`/`onGetChildren`, from `onPlaybackResumption(isForPlayback = false)`
  (first item at the start index). The callback's own `isRecent` answer only reaches other apps.
- Android Auto (phone projection, DHU 2026-10-30) never asked for the recent root. With "Start music
  automatically" on it sends a plain play on connect, which Media3 turns into
  `onPlaybackResumption(isForPlayback = true)`; with it off it shows a "Tap to open" card with a
  disabled play button and asks nothing.
- That item reaches System UI as a legacy `MediaDescription`: a cover in `artworkData` is decoded
  in the app and sent as a bitmap, while an `artworkUri` would have to be readable by System UI,
  whose package never reaches `grantArtwork`.
- The receiver accepts only play/play-pause/headset-hook keys on API 26+ and starts the service
  with `startForegroundService`, so the service must call `startForeground` in time even when
  nothing gets played. Media3 does so only once the player is buffering, after `play()`: too late
  for Android 16's audio focus rule (see the first section), so `PlaybackService` goes foreground
  itself first (`RESUME_FOREGROUND_ID`) and leaves it if Media3 hasn't taken over
  (`isPlaybackOngoing`).

## Custom (RemoteViews) notifications

Learned on `SleepTimerNotification` (DecoratedCustomViewStyle +
`res/layout/sleep_timer_notification.xml`):

- A standard notification shows at most 3 action buttons; 4+ need a custom layout.
- Icon tint: `android:tint="?android:attr/textColorPrimary"` and
  `RemoteViews.setColorStateListAttr(…, textColorPrimary)` both resolve in the app's light theme →
  black icons on a dark shade. Working: `@color/notification_icon` in `values` and `values-night`.
  `TextAppearance.Compat.Notification.*` text gets the right color by itself. Untested: a dark shade
  on a light system theme.
- Lint flags `UseAppTint` and `ContentDescription` (set from code) as false positives: suppressed
  with `tools:ignore` on the root.
- Countdown: `setChronometer(id, elapsedRealtime + left, null, running)` +
  `setChronometerCountDown`;
  no per-second updates needed.
- A channel's sound applies only when the channel is first created; changing it needs a new channel
  id. Silence per notification with `setSilent`.
- Android bundles an app's notifications when 2+ show; a custom view's buttons are then hidden until
  expanded.

## Notification groups and Media3 downloads

Seen on API 36 building downloads (`DownloadNotifications`, `SongDownloadService`, 2026-10-27):

- A group summary's own action buttons never show from Android 7 on, collapsed or expanded, with
  one child or many. Put buttons on the children.
- When the foreground service whose notification is the group summary stops, Android removes the
  summary **and every child of its group**. Children that must outlive the service (a paused
  download) need a group of their own.
- Android sheds notification updates past about 5 per second per app (`Package enqueue rate is
  5.38. Shedding …` in logcat): the dropped update is simply lost. Coalesce bursts (post the
  summary once, a moment later). `getActiveNotifications()` also lags a notification just posted.
- Media3's `DownloadService` calls `resumeDownloads()` in its first `onCreate` of the process:
  re-apply an app-level `pauseDownloads()` after `super.onCreate()`. With no scheduler and
  requirements unmet (Wi-Fi only) it stays foreground and waits; once nothing runs (all paused) it
  stops itself. Its `addDownload` on an existing id replaces the request (new `customCacheKey`
  wins) and queues it again; the old key's bytes stay in the cache.

Seen on API 36 building playlist import results (`PlaylistImportNotifications`, 2026-11-14):

- A group summary's title and text never show from Android 7 on, only its subText, in the
  group's header line next to the app name, cut with "…" when long. Put what the group is about (the
  playlist and how it went) in the subText.
- A group with one child shows only that child, no header: the child must name what it belongs to
  itself (the playlist's name as its subText).
- Separate notifications of the app (not in a group) are bundled by the system on its own once
  two or more show, under "Kreate" with a count.
- A progress notification collapsed shows its title and bar, not its text; the text shows once
  expanded.
- Starting a non-exported service from a notification button works from the background (the tap
  grants a short allowance); use `PendingIntent.getForegroundService` (API 26+) when the service
  must go foreground, `getService` otherwise. A `run-as … kill -9` keeps the app's notifications,
  `am force-stop` clears them.
- On a cold start through a notification button, a `MediaController` command can race
  `PersistentQueue`'s restore: an item added to an empty player is only there once the session
  handled it, so the restore still sees it empty. Wait for the restore first (`awaitRestored`).

## Android Studio Database Inspector

With App Inspection attached, the inspector hooks `BundledSQLiteConnection` and uses it from its own
thread (`Studio:ins_io0`): native SIGSEGV in `prepare` (the DB got recreated) and later
`SQLException: Error code: 26, file is not a database` on a valid file. Without the inspector the
same steps never crash. On such a report, check logcat for `StudioInspectors`/`Studio:ins_io0`
before suspecting app code. Workarounds: close the inspector while testing, or use
`AndroidSQLiteDriver` in debug builds (not applied).

## Opening links

Compose's `UriHandler.openUri` throws `IllegalArgumentException` ("Can't open …"), not
`ActivityNotFoundException`, when no app can open the link; uncaught it crashes the app, on any
device without a browser. Open links through
`rememberOpenLink()` (`ui/component/OpenLink.kt`), which catches it and posts `error_no_browser`.

## The device's locale while the app has its own language

With a language picked in the app, `Locale.getDefault()` (and `LocaleList.getDefault()`, the app's
`Resources`) give the app's language, not the device's: Android 13+ sets it from the per-app locale,
older versions get it from `AppLanguage.wrap` (`Locale.setDefault`). For the device's own language
or region read `Resources.getSystem().configuration.locales[0]`, which keeps the system
configuration (`youTubeRegion()` in `YouTubeRegion.kt` does this for System). Only checked by
reading the code, not on a device.

## `enableEdgeToEdge` resets the system bar icons

`enableEdgeToEdge` adds a hidden view to the window that runs its setup again on every
configuration change (activity 1.13.0, read from the sources jar), setting the status and
navigation bar icons by the **system's** theme. `KreateActivity` handles rotation itself
(`configChanges`), so a rotation overrode what the app had set (seen on an API 36 emulator,
2026-12-07, with light status icons over a picture in the light theme).

- Bar icons are set by `SystemBarIcons` (`SystemTheme.kt`) alone, which reads `LocalConfiguration`
  to set them again after each change.
- A screen that needs light status icons whatever the theme calls `LightStatusBarIcons()`, never
  the insets controller itself.

## The keyboard: pan vs `imePadding()`

`KreateActivity` sets no `windowSoftInputMode`, and Android resolves the unspecified mode to **pan**
(`dumpsys window windows`: `sim={adjust=pan}`). A screen that lifts a bar with
`imePadding()` is then moved twice whenever the keyboard opens before the bar has moved (coming back
to a screen that asks for focus at once): the bar sits a keyboard's height above the keyboard and
the top of the screen goes out of sight. `SearchScreen` switches the window to
`SOFT_INPUT_ADJUST_RESIZE` while it is shown. Setting the old mode back needs care:
`setSoftInputMode(0)` is ignored, and the window keeps the last adjust while the mode is
unspecified, so an unspecified mode is set back as `SOFT_INPUT_ADJUST_PAN` by name. The app-wide
mode stays pan because the other screens with text fields have no `imePadding()`.

## Key presses faster than a redraw

A key handler that builds the new text from a value read at composition
(`onQueryChange(query + it)`) sees that value until the next recomposition. Keys that arrive
before it (fast typing, key repeat, `adb shell input text`) each start from the same old text, and
only the last one counts: on KreateTV's search, `input text 'Red%sVelvet?x'` left "?" in the box.
Locals derived from state at composition (`val shown = typed.url ?: url`) go stale the same way.

- Pass the change, not the result: `onQueryChange { it + char }`, applied by whoever holds the
  state (`searchQuery = it(searchQuery)`), or read the `State` itself inside the handler.
- An action a key runs with what was typed (Enter → Sign in) waits for the redraw: the key sets a
  pending flag, and `if (pending) LaunchedEffect(Unit) { pending = false; act() }` runs it with the
  values of the composition that shows every earlier key (`OpenSubsonicSignInScreen`).
- Test typing with `adb shell input text`, which sends a whole string faster than a frame.

## A derived `StateFlow` lags behind its source

A `StateFlow` made with `flowOn(…).stateIn(…)` catches up after its source changed: the new value
is computed on another thread and delivered later. Code that updates the source and reads the
derived flow's `.value` without suspending in between gets the old one: editing a long YouTube
playlist left out the part just fetched, `startEditing` read `songs.value` right after `add()`.

- Right after updating the source, read the source and derive on the spot
  (`PlaylistEdit(shown = { _songs.value.withoutDisliked(disliked.value) })`).
- `.value` of the derived flow is for what the user sees now, like a tap on the list.
- A test shows it with `Dispatchers.setMain(StandardTestDispatcher())`
  (`editingAPlaylistStartsWithTheSongsJustFetched`).

## Gradients with many color stops

A `Brush.verticalGradient` with many stops (33 were tried) is drawn from a texture, and its last
pixel row can come out as the first color: a one pixel line of the top color at the bottom edge,
seen only while the thing moved (the album header shrinking on a fractional pixel). Few stops
(three) are fine. A fade that follows a curve is drawn as many pieces of two-stop gradients, each on
whole pixels (`drawEasedFade`, `EasedFade.kt`). Check any new gradient with more than a handful of
stops by scrolling a bit on the emulator and looking for a row at its end.

## Compose animations that shrink a box

Found animating the description under the artist, album and playlist headers (`DetailDescription`,
`DetailHeader.kt`, 2026-11-04):

- `Modifier.animateContentSize` animates only what the content's size does. Cutting `maxLines` at
  once makes the text smaller in the same frame, so a collapse shows nothing to shrink and the
  list below jumps. Keep the content whole and animate a height limit down instead: a `layout`
  modifier that reports `minOf(placeable.height, limit)`.
- Order matters: `Modifier.clipToBounds().layout { … }`. A clip placed after the `layout` clips to
  the child's full size, so the text stays visible and the list draws over it.
- Turn `animateContentSize` off while the limit runs, or it chases the changing size and lags
  behind the text.
- State that starts an animation goes in the tap handler, not in a `LaunchedEffect`: the effect
  runs after the first composition, which draws one frame in the end state (the text cut to its
  collapsed lines with nothing below). The effect only drives the animation.
- Judge it by screen recording and tiling the frames (`emulator.md`), not by reading the code:
  two fixes that looked right were wrong.

## `NoSuchFieldError: $stable` after an incremental build

Seen 2026-11-13, cause not confirmed. `PendingImport` (`HomePlaylistsViewModel.kt`) held an
`inner class ImportTask` of `PlaylistImporter` (another file). After an incremental build that
recompiled only `PlaylistImporter.kt`, the first use of `PendingImport` crashed with
`NoSuchFieldError: No field $stable … in class PlaylistImporter$ImportTask`; `$stable` is the
field the Compose compiler adds for stability. It happened twice; a `--rerun-tasks` compile of
`:android` before the second time didn't help.

- Made a top-level class (state passed in), an incremental build of the same kind ran fine.
- A class held by a class of another file, in `:android`, is better top-level than `inner`.
- Seen that crash anyway: a clean build is the first thing to try, before suspecting the code.

## Unresolved references after moving files between source folders

Seen 2026-11-15. Moving files from `android/src/main/` to `android/src/nonfree/` (a source dir of
`github` and `patreon` only), the next `compileGithubDebugKotlin` failed with
"Unresolved reference 'DiscordPresence'" and "Cannot infer type for type parameter 'T'" in a file
that moved with it, while `compilePatreonDebugKotlin` passed on the same files. Kotlin's
incremental compile still had the old paths; `build.sh <task> --rerun` built it.

- When a task fails right after files moved but another variant compiling the same files passes,
  rerun the task before suspecting the code.

## Text files of unknown encoding

`android.icu.text.CharsetDetector` (and the rest of ICU's charset detection) isn't in the public
SDK: code using it doesn't compile. A user's text file (lyrics, playlists) is read as: byte order
mark → UTF-8/UTF-16; else a strict UTF-8 decode (`CodingErrorAction.REPORT`); else the legacy
encoding of the device's language (`legacyCharset` in `LyricsImport.kt`), else Windows-1252, which
reads any byte. Guessing from the bytes alone mixes up Chinese, Japanese and Korean.

## Tags and Ogg files of exported songs

Seen on Android 16 with `MediaMetadataRetriever` and the media library (`export/` in
`:composeApp`).

- Of several separate artist values Android shows one: the first in MP3 and M4A, the last in Ogg
  Opus and FLAC. Write them as one value (`A, B`).
- A tagged WebM keeps its tags and cover (TagLib reads them back), Android reads none of them.
- Moving Opus from WebM into Ogg (`MediaExtractor` + `MediaMuxer`) keeps every audio packet as it
  is, but not the tags, pictures or WebM's end trimming: the Ogg file plays about 27 ms longer.
- `MediaMuxer` logs `W OggWriter: failed to read next buffer` for a file that came out whole (every
  packet there): not a sign of a failed remux.
