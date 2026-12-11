# Playback pipeline

How a queued song turns into bytes for ExoPlayer. Not all of it is verified on a device yet; the
open items are at the end.

## Resolving

- MediaItems carry no URI. `PlaybackService`'s session callback (`onAddMediaItems`) gives each item
  `kreate://<ORIGIN>/<mediaId>` (`withSongUri`, origin from `EXTRA_ORIGIN`).
- `playback/DataSourceResolver.kt` asks `Providers.playbackUri` (local, OpenSubsonic) or
  `YouTubeProvider.stream` at read time.
- YouTube streams are cached per song until `expiresAt − 10 min`, with their headers. A CDN 403
  calls `refused()`, so ExoPlayer's retry asks again without that client. Streams with `rangeSize`
  (chunked-only clients) are refused up front.
- OpenSubsonic streams read through `OpenSubsonicProvider.streamClient()` (trusts the pinned
  self-signed cert). A server song's address is reused for seeks for 1 h (`SERVER_ADDRESS_LIFE`).
- Failures map to `ERROR_CODE_SOURCE_OFF` / `ERROR_CODE_NOT_PLAYABLE` (`PlaybackErrors.kt`), and
  to `ERROR_CODE_UNAVAILABLE` when innertubex says `UNAVAILABLE` (`YouTubeException.unavailable`,
  thrown by `YouTubeStreams.stream`); `PlaybackRecovery` then checks for a song published in its
  place, see `.claude/docs/common/youtube-song-lookup.md`. Media3 retries a failed load (a
  `DataSourceException` of any custom reason) until the stall limit, so the player error never
  came; `SongLoadErrorPolicy` makes that one code fail at once (seen on the emulator 2026-11-11).
- A failed or stalled song is handled by `PlaybackRecovery` (Player settings → Queue: "When a song
  fails", default skip; "Give up loading after", default 15 s, 0 = off). Without the stall limit a
  slow server leaves the player buffering for minutes: OkHttp waits 15 s to connect and 30 s per
  read, Media3 retries a progressive load 3 more times with growing delays, and resets its error
  count whenever bytes arrive.
- Wake mode is NETWORK.
- The shared OkHttp client pings HTTP/2 connections every 15 s (`NetworkModule`): a proxy or
  router that drops a quiet connection without a word (3proxy after 180 s) otherwise gets every
  later request of that server sent down it, each waiting for the read timeout (seen on the
  emulator with a test proxy). An unanswered ping closes the connection.
- `StreamDataSource` reopens an http (s) stream left unread for 30 s at its read position before
  reading on (a pause): the test server's nginx cuts a stream left unread 60-90 s. Not covered by a
  unit test.
- No Media3 preload (`ExoPlayer.PreloadConfiguration` stays off; the "Load the next song ahead"
  setting is gone, its stored `playback_preload_seconds` is left unread). With it, the next song
  often stalled at the change until `PlaybackRecovery`'s retry: on the emulator (2026-11-19,
  Media3 1.11.1) the preloaded song's loader waited for Media3 to continue it
  (`ExtractingLoadable.load` in `ConditionVariable.block`) with the network idle, whether it
  preloaded early or only in the last 60 s. The next song loads as Media3's ordinary next period
  instead, once the playing one is fully loaded, "Load ahead" (30 s at least) before its end;
  that runs the resolver, so its format and gain are recorded before it starts. Songs use
  `ProgressiveMediaSource` with a 128 KiB check interval (Media3's 1 MiB would overshoot "Load
  ahead" by about a minute of a 128 kbps stream).
- A remote song not yet in the DB is stored when it starts playing (`PlayedSongRecorder`), then
  `SongFormatRecorder.flush` stores the format found while it loaded and `PersistentQueue.refresh`
  re-saves the queue. Queued remote songs are already in `song` (`QueueWriter`, no `user_song`), so
  a first play only adds them to the library (`addToLibrary`, no request); `refresh` matters only
  for songs the writer couldn't store.

## Data source chain (`SongDataSource.kt`)

- Local (and non-`kreate://` URIs) → Resolving → `StreamDataSource`.
- Remote → `CacheDataSource(downloads, read-only)` → `CacheDataSource(cache)` →
  `ResolvingDataSource` → `StreamDataSource`. The resolver only runs for cache holes, so formats
  are recorded only on network reads.
- OpenSubsonic and Jellyfin "Direct play" (`OPEN_SUBSONIC_DIRECT_PLAY`, `JELLYFIN_DIRECT_PLAY`, on
  by default) bypass the caches entirely.

- Jellyfin quality (`JELLYFIN_QUALITY_WIFI/_MOBILE`): ORIGINAL is the file (`static=true`, as
  above). Any other quality is HLS: the server converts to AAC at 64/128/320 kbps and sends 3 s
  MPEG-TS segments (`/Audio/<id>/main.m3u8`, probed on 12.4.0: VOD playlist with ENDLIST, so the
  length is exact and seeks ask one segment; progressive transcodes have `Accept-Ranges: none`
  and no length). `SongSources` makes an `HlsMediaSource` for such a song, its item address
  `kreate://JELLYFIN/<id>/<QUALITY>/index.m3u8` (`HlsAddress`); `DataSourceResolver.hlsPlaylist`
  fetches the server's playlist and rewrites each segment to `…/<QUALITY>/<n>.ts`, so the tokened
  addresses never reach Media3's loggers or the caches; a segment's real address is swapped in
  by the resolver at read time (`JellyfinHls.segment`, re-reading the playlist when the player's
  copy came from the cache). The cache key is the kreate address (no token or session id), so
  segments cache and replay offline like a file; direct play skips them like any song. A
  downloaded whole file is played as it is, the quality setting is ignored for it.

## Caches (`SongCaches.kt`)

- Two `SimpleCache`s sharing `exoplayer_internal.db` (excluded from backups):
  `cache` = `cacheDir/songs`, LRU sized by `Preferences.SONG_CACHE`;
  `downloads` = `noBackupFilesDir/exoplayer`, `NoOpCacheEvictor`, read-only in playback, written
  only by Media3's `DownloadManager` (`download/SongDownloads.kt`); `MEDIA3_DOWNLOAD_SIZE` refuses
  new downloads once reached, nothing is evicted.
- YouTube guard: with cached parts of length L, streams of another `contentLength` are skipped; if
  none match, the cached parts are dropped. OpenSubsonic has no such guard (length unknown).

## Quality and cache copies

- `Context.streamQuality(origin, youTube)` (`StreamQuality.kt`): Wi-Fi vs metered mobile settings
  per source; YouTube has a separate `_PREMIUM` pair used while signed in. LOCAL = ORIGINAL.
- innertubex mapping: LOW → 139, MEDIUM → 140 (falls back to HIGH), HIGH → 251, ORIGINAL → HIGH in
  the session + premium hint (141 if Premium).
- OpenSubsonic: ORIGINAL → `format=raw`; otherwise the transcode decision API when the server lists
  the `transcoding` extension (Navidrome 0.64+), else `stream?maxBitRate=64/128/320` +
  `estimateContentLength=true`.
- One cache copy per quality: `QueuedSong.cacheKey` = `kreate://ORIGIN/id#QUALITY`.
  `CacheCopies.pick` at song start: best whole copy ≥ setting, else (online) best partial ≥ setting,
  else (online) a new copy at the setting, else (offline) best whole, else best partial. Seeks reuse
  the pinned copy. Lower copies are dropped only once the read copy is whole (`readEnded`).
- Read order for a remote song: whole download copy (any quality) → `downloads` read-only layer →
  `cache` → stream; local songs are read where they are, no cache. Playback wraps `downloads` in
  `ReadOnlyCache` (writes throw); a read-only `CacheDataSource` also never writes (holes released,
  metadata only written while writing, `NoOpCacheEvictor` needs no span touches). Covered by
  `SongDataSourceTest`.
- Downloads store under the copy key (request id = song address, `customCacheKey` = copy key).
  `SongDataSource` reads a song's best whole download copy first, whatever the setting, even with
  direct play. The downloader reads through `downloadDataSourceFactory`: the whole `cache` copy of
  the same key if there (a move, no network), else streamed in that quality (not kept in `cache`).
  A completed download drops the song's `cache` copies.

## Formats and gain (`SongFormatRecorder.kt`)

- Runs from the resolver's `beforeRead`, so the gain is stored before playback starts.
- YouTube: `tag` = itag, gain = `loudnessDb`.
- OpenSubsonic: `raw` row (from `getSong`, holds the server's ReplayGain as given: trackGain,
  album gain as fallback; `LoudnessNormalizer` reads it against `OPEN_SUBSONIC_REPLAY_GAIN_LUFS`)
  and `{codec}-{kbps}` rows (e.g. `opus-96`) per transcoded output, without gain. Non-transcoding
  servers: tag from the response Content-Type (`recordAnswered`).
- Songs not in the DB can't hold rows (FK): their formats wait in memory (`pending`, 50 songs)
  until `flush` stores them. `LoudnessNormalizer` reads `pendingFormatsOf` at the song change and
  follows `pendingFormats` + the DB, keeping a found gain while the formats move to the DB.
- Cached, downloaded and device songs skip the resolver, so their gain is only in the DB, whose
  answer comes after such a song has started. `LoudnessNormalizer` follows the gains of the
  previous and next songs (`readAhead`, after shuffle and repeat, DB and `pending`) and gives them
  to `LoudnessGains` in advance; a song whose gain isn't there (a jump, the first song) is silent
  until the DB answers, and plays as it is when the DB has no gain.
- The gain is applied by `LoudnessGainProcessor` in `DefaultAudioSink`, which runs ahead of the
  speakers by the output's buffers (about 0.5 s on the emulator, more on optical/Bluetooth). The
  song of each buffer is the id on its `Format.customData` (`SongSources` puts it there in the
  extractors), set by `SongAudioRenderer.processOutputBuffer`. A volume change from
  `onMediaItemTransition` came that much late: measured on the maintainer's TV (optical to an
  amp) as 0.33 s of a loud song at the previous quiet song's level. Emulator log after the change:
  the processor's first sample of Feed the Wolf with −8.65 dB 0.53 s before the transition event.
  16, 24, 32-bit and float PCM are changed, other encodings pass untouched (a warning is logged).

## Navidrome observations

Once a transcode is in its cache the length is exact and ranges give 206. Cold (probed 2026-11-30,
Opus 73 kbps), the answer is 200 from the start whatever range was asked, `Accept-Ranges: none`,
and `Content-Length` is a guess: here 7 % short of the file (earlier seen ~4 % off, song ends
early), the stream cut just before it (HTTP/1.1 unexpected end, HTTP/2 reset `INTERNAL_ERROR`).
Asked again right after, the rest comes as 206.

Media3's Ogg reader asks for the last page first, near the guessed end. Left to its retries, it
asked from the middle of a page and through the song cache, which keeps to the first length,
failed every time. `StreamDataSource` asks for the rest of such a stream itself, once for each
stream that gave something. With it, cold Opus at Medium starts in about 5 s without an error,
direct or cached (emulator, 2026-11-30).

The cache keeps the first length it is told, the guess. The 206 that follows says the real size in
`Content-Range`: `StreamDataSource` passes it to `SongCaches.lengthen`, which only ever raises a
kept length (without it, a 4:53 song lost its last 12 s, replays too). The play already going
shows the guessed duration but plays to the end; replays show the real one (emulator,
2026-11-30: 4:24 shown for 4:27, then 4:27 from the cache with no request). Removing the guess
instead would leave a half-played copy without a length, which plays unseekable.

A download ends at the first length it is told, so it is told none that may be a guess:
`StreamDataSource` hides a guessed one (`tellsGuess`), and `WholeSizesCache` the size of a server
song's cache copy that isn't whole. Its percentage stays unknown until it is done. The guess can
also be longer than the file: the stream ends short of it, and the 416 to "the rest" is the end.
On the emulator (2026-11-30) cold downloads at Medium finished whole both ways (one 7 % past the
guess).

## Open

- Downloads and cache copies that ended at a guess before these fixes, whole up to it, are never
  asked about again.
- A server that never takes ranges for converted songs (inferred, e.g. Navidrome's transcode cache
  off) can't give the rest of a cut stream: a download fails instead of ending short.
- OpenSubsonic songs without ReplayGain have no gain, and a row stored without gain is never
  re-asked.
- Chunked (bounded-range) reading, if refusing `rangeSize` clients proves too strict.
- Proposed: keep innertubex's `AGE_RESTRICTED` reason as a `YouTubeException` flag.
- `PlaybackRecovery` not verified on a device (stall with a slow Navidrome, skip cap, retry).
- A new copy's stream failing while online errors out instead of falling back to a lower cached
  copy (offline is decided only by Android's VALIDATED flag).
- Not verified on a device: quality selection, cache copies, whether a cold OpenSubsonic estimate
  gets corrected so the copy counts as whole.
- The transcode decision path has no unit test.
- Offered, not taken up: an emulator check against Navidrome (play at Low, check `song_format`
  rows, seek in a cold transcode); lowering High's Opus cap to 256.

## Jellyfin downloads in segments

A Jellyfin song set to a quality below Original downloads as HLS (`SongDownloaderFactory`, Media3
`HlsDownloader`): the request is the playlist address (`HlsAddress`), with no custom cache key
(Media3 refuses one for a manifest), so the quality is read from the address
(`DownloadRequest.quality`). Segments and the playlist sit in `SongCaches.downloads` under their
`kreate://JELLYFIN/<id>/<QUALITY>/` addresses; once all are there a small note is written under
`QueuedSong.cacheKey`, which is what `SongCaches.downloaded` sees as whole. A downloaded converted
song plays by its playlist at the downloaded quality (`convertedJellyfin`); `SongDataSource` never
reads the note as a file. Dropping a quality (`dropDownload`, `dropAll`) also drops its segments.
Export refuses these downloads for now. Tests: `SongDownloaderFactoryTest`.

A Jellyfin song read in segments through the song cache counts as cached once every segment its
cached playlist lists is there (`SongCaches.copies`, `cachedSongs`); `SongDataSource` tells
`SongCaches.changed` when a segment read ends. The TV Network page has a Jellyfin quality row
(`JELLYFIN_QUALITY_WIFI`).
