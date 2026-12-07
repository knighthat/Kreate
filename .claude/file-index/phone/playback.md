# File index: `:android` playback/

Paths are relative to `android/src/main/kotlin/me/knighthat/kreate3/`; split by platform on
2026-12-07, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

The rest of playback is shared with TV: `android/playback.md`.

playback/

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
- `PresenceReporter.kt` — listener created in `PlaybackService`: the current song, `playWhenReady`,
  position and length into `PresenceState` for Discord; idle/ended/empty = none, also on release.
- `PlaybackModule.kt` — includes `:composeApp`'s `playbackCoreModule` (player factory,
  controller, resolver, `SongLoadErrorPolicy`: no Media3 load retries for
  `ERROR_CODE_UNAVAILABLE`; `ProgressiveMediaSource` 128 KiB check interval; `SongLoadControl`
  back buffer from the `PlayerBuild` parameter) and binds `SongCaches`, `OpenedFiles`,
  `AutoLibrary` and `VoiceSearch`. `PlaybackService` runs `SessionListeners` (`:composeApp`) for
  the normalizer, recovery, history, persistent queue, extender and played songs.
