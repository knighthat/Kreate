---
paths:
  - "android/src/main/kotlin/**/playback/**"
  - "android/src/main/kotlin/**/notification/**"
  - "android/src/main/kotlin/**/ui/screen/player/**"
  - "android/src/main/res/layout/**"
  - "composeApp/src/*/kotlin/**/playback/**"
  - "composeApp/src/*/kotlin/**/notification/**"
  - "composeApp/src/*/kotlin/**/ui/screen/player/**"
---

# Playback and notifications

- How a queued song becomes bytes (resolver, caches, quality copies, formats):
  `.claude/docs/android/playback-pipeline.md`. Check it before changing playback resolution.
- Media3 preload (`ExoPlayer.PreloadConfiguration`) stays off: a preloaded song stalled at the song
  change (maintainer's choice, 2026-11-19, see that doc).
- `PlaybackController` calls are fine from any thread; the `MediaController` stays on main.
- `play()` from the background (notification button, widget) on Android 16 is refused audio focus
  unless the service is already foreground: `startForeground` with an id of its own **before**
  `play()`. Details: `.claude/docs/android/android-gotchas.md`.
- `PlaybackController.add(items, index)` at the item after the current one (play next) goes
  through `PlayNextCommand` to `KreatePlayer.playNext`, never a plain `addMediaItems(index)` from
  a controller: only the player can place the songs in the shuffled
  order. Pinned songs lose their spot on every shuffle toggle (a one-shot "next", maintainer's
  design).
- Player calls and session commands reach the service in no fixed order: a custom command
  overtakes the `addMediaItems`/`setMediaItems` sent before it (those wait on
  `onAddMediaItems`/`onSetMediaItems`), and the `MediaController`'s own item count is optimistic,
  so waiting on it proves nothing. Whatever judges the queue after a command has to wait for the
  songs that came with it: `SetContinuationCommand` carries `readyAt` (the queue size it applies
  to), `QueueExtender` doesn't count the songs left before the queue is that long, and
  `QueueContinuationState.replaced(size)` keeps a continuation given for exactly that queue.
- Loudness is changed in the sound itself, not with `player.volume` or a `LoudnessEnhancer`:
  `LoudnessNormalizer` fills `LoudnessGains` and `LoudnessGainProcessor` (in the sink) applies it
  from each song's first sample, `MAX_BOOST_DB = 6`. A volume set at the song change came after
  the output's buffers and played the first moments of a loud song at the quiet one's level (heard
  on an optical TV output, 0.3 s). Don't change it unasked.
- A dislike, wherever it's made (player, song menu), takes every copy of the song out of the
  queue (`PlaybackController.remove(items)`, the maintainer's default). The current one moves to
  the next song before it's removed: removing the current item while repeat-one is on makes
  ExoPlayer end
  the queue even with items after it. With no next song the player stops first.

- A song with a custom start or end is clipped: the player's `position`, `duration` and `seekTo`
  count from its start. Anything timed against the whole song (lyrics) adds
  `PlaybackController.clipStart()`. Items get their clip when queued (`SongClips.queued`, after
  `SongClips.await()` on a path that may queue first), never in the lists screens build.
  Scrobblers get the whole song's length (maintainer, 2026-11-30).

## Sleep timer

- Notification buttons (play/pause, stop, add, remove) act on the **timer**, not the music.
- Add/remove amounts are settings (Player settings → Sleep timer), including "until the song ends".
- Swiping the notification away keeps the timer; it's posted again only on a user action, never on
  a timer-driven refresh.
- Nothing about the timer may wake a sleeping listener: every notification is silent (LOW channel,
  `setSilent`, `setOnlyAlertOnce`).
- When it runs out: pause, and replace the notification with a silent, swipeable "Sleep timer
  finished" one with a Restart button (same timer as started, past the song an end-of-song timer
  ended on). Restart goes foreground first under `FOREGROUND_ID` 4001, never 4000.
