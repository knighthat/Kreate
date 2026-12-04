# File index: `:android` playback/

Paths are relative to `android/src/main/kotlin/me/knighthat/kreate3/`; checked against the tree on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

playback/

- `PlaybackErrors.kt` — `PlaybackException.userMessage(item)`, `cantPlayMessage(item, reason)`;
  `PlaybackRecovery` posts them to `Notifier` (dismissable); `togglePlay` re-prepares after a
  failure.
- `PlaybackLogger.kt` — `AnalyticsListener` on the player: states, song changes, load errors,
  underruns, errors, never addresses with a query or headers.
- `PlaybackRecovery.kt` — service-side listener: on a player error, or loading longer than
  `PLAYBACK_STALL_SECONDS` while playWhenReady (stall → `player.stop()`), follows
  `PLAYBACK_FAILURE_ACTION`: retry once per song (`prepare()`, reset on transition), skip to the
  next (at most `MAX_SKIPS_IN_A_ROW` 3 until one plays; never onto the same song again, like a
  one-song queue on repeat), or stay idle; posts the reason unless it
  retries. With retry on, an `ERROR_CODE_UNAVAILABLE` failure runs `check` first (cancelled on
  transition): plays after all → retry, replaced → `replaceMediaItem` + `prepare()`, gone → skip or
  stop with the reason.
- `ReplacedSongs.kt` — `SongCheck` (`Playable`/`Replaced`/`Gone`) and
  `YouTubeProvider.checkUnavailable(item, queued)`: `isPlayable`, then `replacementOf` from the
  item's title, artist ids and length; then `store` (`RemoteCatalogRepository.replaceSong`) moves
  what the library keeps of the old id to it before it's queued.
- `PlaybackService.kt` — `MediaLibraryService`, owns the player + notification; `SessionCallback`
  adds `withSongUri` to queued items, answers Android Auto's browsing from `AutoLibrary`
  (`onGetLibraryRoot`/`onGetChildren`/`onSubscribe`, no recent root) and turns a tapped Auto node
  into its queue in `onSetMediaItems` (items without `EXTRA_ORIGIN` whose id parses); a voice
  request (Auto's playFromSearch = an item with `requestMetadata.searchQuery`, or
  `VOICE_SEARCH_ACTION` from the activity) plays `voiceQueue`: `VoiceSearch` for a query, else the
  player's/saved queue, else `VoiceSearch.anything()`; nothing → `sendError` / a message.
  `onPlaybackResumption` plays
  `PersistentQueue.saved()` again when play comes with nothing queued (headphones, system media
  controls; `MediaButtonReceiver` in the manifest), going foreground first under
  `RESUME_FOREGROUND_ID` 5000 (`AppChannel.OTHER`, silent); for System UI's card after a reboot only
  the
  playing song, cover as `artworkData`.
  `onStartCommand` also takes a downloaded song's notification buttons (`DownloadedSongAction`,
  data = download id): Play goes foreground first (5000, "Starting music"), then
  `PlaybackController.play`/`add` with the item `SongDownloads.item` decodes.
- `PlaybackController.kt` / `PlaybackControllerImpl.kt` — `PlaybackState` (incl.
  `repeatMode: RepeatMode` OFF/ONE/ALL, `isShuffled`) + interface screens use (`queue` in its own
  order, `shuffledOrder` = queue positions in play order while shuffled else `null`, walked from
  the controller's timeline by `Timeline.shuffledOrder()`; `toggleShuffle`,
  `cycleRepeat`, `sleepTimer` (read from session extras), `startSleepTimer`/`changeSleepTimer` (
  custom session commands), `audioSessionId()` from session extras); impl wraps a `MediaController`
  on the main thread.
- `SleepTimer.kt` — `SleepTimer` (Running endsAt elapsedRealtime / Paused remaining / EndOfSong(
  isPaused)), `SleepTimerAction` (TOGGLE_PAUSE/ADD/REMOVE/STOP), `changedBy(step, add)` (
  UNTIL_SONG_ENDS → EndOfSong either way, EndOfSong takes no minutes, remove can't take all),
  session-extras codec. `SleepTimerRunner.kt` — service-side timer per session (countdown on the
  player scope, EndOfSong via `pauseAtEndOfMediaItems`, dropped when the queue empties or it ended
  while nothing played), `SleepTimerCommands` (session commands, only the app's own controllers get
  them in `SessionCallback.onConnect`), notification button intents handled in
  `PlaybackService.onStartCommand`; running out → pause + `finished` notification whose Restart (
  `SleepTimerCommands.RESTART`, extras: duration + ended song) replays via `restart()` (foreground
  first, see `.claude/docs/android-gotchas.md`). `SleepTimerNotification.kt` — id 4000, channel
  SLEEP_TIMER, DecoratedCustomViewStyle + `res/layout/sleep_timer_notification.xml` (Chronometer
  countdown, −/pause/+/stop; icons tinted `@color/notification_icon` light/night —
  `setColorStateListAttr(textColorPrimary)` resolved in the app's light theme and turned them
  black); swiped away = timer goes on, every user change re-posts, the remove-button refresh only
  updates a showing one.
- `AudioEffectSession.kt` — per session: broadcasts OPEN/CLOSE_AUDIO_EFFECT_CONTROL_SESSION, puts
  the audio session id in the session extras (`EXTRA_AUDIO_SESSION_ID`).
- `KreatePlayer.kt` — `ExoPlayer` delegate wrapper; enforces repeat-one ⇄ shuffle exclusion for
  every controller (app and system media controls); `playNext` (songs after the current one, also
  next in the shuffled order while shuffling) and scrambling those on every shuffle toggle;
  `onRepeatChosen`/`onShuffleChosen` report changes, `applyModes`/`resetModes` don't.
- `PlayerModes.kt` — made by `SessionListeners`: gives a new player the default repeat and shuffle,
  saves chosen ones while `PLAYBACK_REMEMBER_MODES` is on.
- `DefaultModes.kt` — writes the default repeat/shuffle, keeping repeat one and shuffle apart.
- `ResetModesCommand.kt` — session command of the controller's `resetModes` (never saved).
- `PositionSmoother.kt` — runs the shown position on the clock and eases it toward the controller's
  (whose guess is corrected every 3 s), so the seek bars and the countdown neither jump nor stall;
  `PlaybackControllerImpl.position()` uses it.
- `KreateShuffleOrder.kt` — the player's `ShuffleOrder` (`NextPlacement.anchor` says where added
  items go: right after it, pinned, else random like `DefaultShuffleOrder`); `scrambled` moves the
  pinned ones to random upcoming spots.
- `SongClips.kt` — the users' custom song starts/ends in memory (Koin singleton, read from the
  first `get`; `await()` before queueing what may come first, `queued(item)` = `withSongUri` + the
  clip), `MediaItem.withClip`, `clippedPosition`. `KreatePlayer.applyClips` (collected by
  `SessionListeners`) gives queued songs a changed clip.
- `ClippingSourceFactory.kt` — wraps the `ProgressiveMediaSource.Factory`: an item with a clipping
  plays through a `ClippingMediaSource`, others through a source that refuses an in-place update
  to a clipped item.
- `PlayNextCommand.kt` — session command the app's controller queues songs next with (items as a
  `BundleListRetriever`); handled in `SessionCallback.playNext`.
- `DataSourceResolver.kt` — `QueuedSong` (`kreate://<ORIGIN>/<id>`, `quality`, `cacheKey` = uri
  `#QUALITY`), `MediaItem.withSongUri` (an item without origin queues its `content://`
  `requestMetadata.mediaUri`: an opened file), resolver: queued address → provider URL at read time
  in the
  copy's quality, YouTube stream cache/refusals, OpenSubsonic `ServerStream` reuse for seeks,
  `answered` (Content-Type) (`.claude/docs/playback-pipeline.md`).
- `SongFormatRecorder.kt` — stores YouTube/OpenSubsonic `SongFormat` (gain) before a song is read,
  called by the resolver; OpenSubsonic: `raw` row from getSong once + transcoded `{codec}-{kbps}`
  rows, `recordAnswered` tags from Content-Type; formats of unstored songs kept in memory
  (`pendingFormatsOf`/`pendingFormats`) until `flush`.
- `StreamQuality.kt` — `Context.streamQuality(origin, youTube)` (Wi-Fi/mobile by metered network,
  YouTube `_PREMIUM` pair while signed in, LOCAL = ORIGINAL), `Context.isMetered()`,
  `Context.isOnline()`.
- `CacheCopies.kt` — picks the per-quality cache copy at song start (best whole ≥ setting → part ≥
  setting → new copy → offline best), pins it for seeks, `readEnded` drops lower copies once the
  read one is whole.
- `SongDataSource.kt` — `songDataSourceFactory`: local → direct, remote → downloads (read-only) →
  cache → ResolvingDataSource → `StreamDataSource` (android/OpenSubsonic OkHttp, 403 → `refused`,
  server
  Content-Type → `answered`; a converting server's stream (`Accept-Ranges: none`) cut short of its
  guessed length is asked for the rest at once; a `Content-Range` size goes to
  `SongCaches.lengthen`; the downloader's upstream is told no guessed length (`tellsGuess`,
  `WholeSizesCache`); an http (s) stream unread for `REOPEN_AFTER_MS` 30 s
  is reopened at
  its read position before the next read); router sets the `CacheCopies` copy as DataSpec key +
  customData,
  OpenSubsonic direct play skips the cache.
- `SongCaches.kt` — the two SimpleCaches (streamed cache in cacheDir, downloads in noBackupFilesDir,
  no eviction); `caching` (size 0 = off: the router streams without the cache, what it kept is
  cleared at start), `clear()`; `copies(song)` (quality → whole?), `cached`, `cachedSongs`,
  `downloaded`, `drop`/`dropAll`, `cachedLength`, `lengthen` (raises a copy's kept length to the
  size the server says, past its guess), `changed` flow (copy whole/dropped, for badges).
  `SongDataSource.kt` also has `downloadDataSourceFactory` (the downloader's upstream).
- `ReadOnlyCache.kt` — `Cache` delegate whose writes/removals/release throw; playback reads
  `downloads` through it.
- `LoudnessNormalizer.kt` — dB per song from its gain (`normalizationDb`, `replayGainLoudness`),
  from the recorder's in-memory formats first, then the DB, for the song playing and the
  previous/next ones read ahead; published to `LoudnessGains` (a song whose gain isn't known is
  silent until it is); to `LOUDNESS_TARGET_LUFS`, OpenSubsonic `raw` gains read against
  `OPEN_SUBSONIC_REPLAY_GAIN_LUFS`, unchanged while `LOUDNESS_NORMALIZATION` is off (all followed
  live).
- `LoudnessGains.kt` — `LoudnessGains` (song id → dB, thread-safe, `KreatePlayer.gains`) and
  `LoudnessGainProcessor`, the audio processor in the player's sink that changes the samples of the
  song named by its `songId` (16, 24, 32-bit and float; soft limit on a boost, ramp on a gain
  changed
  during a song, a step at a song's first sample).
- `LoudnessRenderers.kt` — `LoudnessRenderersFactory`, the renderers factory that puts the
  processor in the sink and a `MediaCodecAudioRenderer` telling it each buffer's song (from
  `Format.customData`); `SongSources` (a `ProgressiveMediaSource` per song whose extractors put
  the song's id on the audio format).
- `PresenceReporter.kt` — listener created in `PlaybackService`: the current song, `playWhenReady`,
  position and length into `PresenceState` for Discord; idle/ended/empty = none, also on release.
- `PlaybackHistoryRecorder.kt` — AnalyticsListener created in `PlaybackService`:
  `PlaybackStatsListener` play time (no pauses/loading, wall-clock) → `recordPlay` per session ≥
  `Preferences.PLAYBACK_HISTORY_MIN_SECONDS` (Player settings → History, default 1 s), nothing while
  `PLAYBACK_HISTORY_PAUSED`; on STATE_IDLE/ENDED saves the ongoing session early and `updatePlay`s
  that row when it ends; writes in the global scope (last ones come after release). Items without
  origin (opened files) get no history.
- `OpenedFiles.kt` — `item(uri)` for an audio file another app opened with Kreate: with the audio
  permission, the library's `LOCAL` song of its MediaStore id (from a `content://media/…/audio/
  media/<id>` or `…/file/<id>` address, the media documents' `audio:<id>`, a `file://` path via
  `DATA`, else `DISPLAY_NAME` + `SIZE`); otherwise a `content://` file as a queue-only item (id =
  the uri, no origin, tags from `MediaMetadataRetriever`, embedded picture kept as
  `cacheDir/opened_covers/<sha1 of uri>`, last 20) never stored, left out of the saved queue; `null`
  for a `file://` that isn't a library song or a file it can't open.
- `PlayedSongRecorder.kt` — stores a YouTube/server song once it starts playing (catalog + library,
  no like), asking its source again; then `SongFormatRecorder.flush` and `onStored` (queue re-save).
- `Radio.kt` — songs like a song, per origin: local ones scored from the user's library (
  `UserSongRepository.similar`), others asked from their source; nothing stored. `RADIO_SIZE` (30).
  `start` gives a `QueuePart` (songs + the radio's `QueueContinuation`: YouTube's token or
  `Similar`), `more` asks a `Similar` again.
- `PersistentQueue.kt` — saves the player queue to `persistent_queue` (songs only, no continuation;
  changes as they happen:
  `onTimelineChanged` diffs window uids with `diffQueue` into insert/remove/move writes that touch
  only those songs, whole queue on start, on enabling, after a failed change write and after an
  arbitrary reorder; position on transition/pause/seek and every `PERSISTENT_QUEUE_SAVE_INTERVAL` s
  while
  playing) when `PERSISTENT_QUEUE_ENABLED`; restores it unprepared in `PlaybackService.onCreate` if
  the player is empty; `saved()` (also for playback resumption) gives the queue as items;
  `release()` before the player's. `awaitRestored()`: done once the saved queue was put back (or
  wasn't), a downloaded song's notification button waits for it on a cold start. Table: PK (user_id,
  ordinal), `position` =
  ms of the one playing row (single-statement CASE update keeps it unique), songs missing from
  `song` skipped on insert. Ordinal = player index, gaps where a song couldn't be stored; the DAO
  shifts neighbours through negative ordinals to avoid key clashes.
- `QueueContinuation.kt` — `QueueContinuation` (sealed: `YouTubeNext`, `YouTubePlaylist`,
  `YouTubeRadio`, `Similar`; kotlinx JSON for the session command), `QueuePart` (songs + the
  continuation after them), `QueueContinuationState` (Koin singleton holding the queue's one
  continuation, never saved; `KreatePlayer` clears it when the queue is replaced).
- `SetContinuationCommand.kt` — session command the controller gives a just-started queue its
  continuation with (a command so it lands after the queue's `setMediaItems`).
- `QueueExtender.kt` — service-side listener: while `playWhenReady` and the state holds a
  continuation, `QUEUE_FETCH_AHEAD_SONGS` or fewer songs left in play order get the next part
  fetched and added at the end, the continuation moves on (dropped when the queue was replaced
  meanwhile; `Similar` skips songs already queued and ends when nothing is new); a failure retries
  on the next change. Created in `PlaybackService.createSession`.
- `QueueWriter.kt` — `PersistentQueue`'s ordered write channel (`QueueWrite` kinds, `QueueEntry`);
  stores unstored remote songs in `song` only (`SongStore.storeInCatalog`, one request each, stops
  at the first network failure)
  before writes that need them; asks for a full re-save when a change write fails.
- `QueueDiff.kt` — `diffQueue(old, new)`: removes, one rotation (a moved block) and inserts, or
  `Replace` for anything else; pure, tested by `QueueDiffTest`.
- `PlaybackLifecycle.kt` — `restartAround { }`: disconnects the controller,
  `PlaybackService.stop()` (session released, its write job joined, 5 s cap then cancelled), runs
  the block, reconnects; service makes no session while `isStopped`. `restartPlayer()` (global
  scope) does the same with no block, handing the queue to the next player as a `CarriedQueue`;
  `restartNeeded` = the session's player was made with another `PlayerBuild` than now (Player
  settings' top bar restart button).
- `PlayerBuild.kt` — the settings a player is made with (`keepPlayed`, default `repeat`/`shuffle`),
  `now()` / `changes`.
- `CarriedQueue.kt` — a player's queue, shuffled order, song + position, prepared and
  playWhenReady, applied to the next player in `createSession` before `PersistentQueue` restores.
- `PlaybackModule.kt` — includes `:composeApp`'s `playbackCoreModule` (player factory,
  controller, resolver, `SongLoadErrorPolicy`: no Media3 load retries for
  `ERROR_CODE_UNAVAILABLE`; `ProgressiveMediaSource` 128 KiB check interval; `SongLoadControl`
  back buffer from the `PlayerBuild` parameter) and binds `SongCaches`, `OpenedFiles`,
  `AutoLibrary` and `VoiceSearch`. `PlaybackService` runs `SessionListeners` (`:composeApp`) for
  the normalizer, recovery, history, persistent queue, extender and played songs.
- `SongLoadControl.kt` — `DefaultLoadControl` buffering by time: min = max = 60 s ceiling, the
  buffer handed to the parent scaled to `PLAYBACK_BUFFER_AHEAD_SECONDS` (read each call; kept within
  `MIN_AHEAD_SECONDS`..`MAX_AHEAD_SECONDS` = 30..300, the old whole-song `0` loads 300);
  `shouldStartPlayback` own: `PLAYBACK_BUFFER_TO_START_SECONDS` (≤ ahead), ≥ 2 s after running out;
  `KEPT_PLAYED_MS` 60 s back buffer.
