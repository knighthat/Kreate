# YouTube streams

## Current setup

- `:provider` depends on innertubex (pinning and bumping: `.claude/rules/common/youtube.md`).
- `YouTubeStreams.kt` wraps `InnerTubeExtractor` (`PlayerConfigRepository.disabled()`, HLS/SABR
  off) behind `InnerTube.stream`. A signed-out instance serves every quality except ORIGINAL; a
  second instance with the session cookie + `ContentHints.withPremium()` serves ORIGINAL.
- Live, the fastest automatic client is usually VISIONOS 0.1 (~100 ms warm). It needs visitorData
  and no bounded ranges, chunks or media headers.
- PO tokens: `WebPoTokenProvider` (innertubex `TokenProvider`, WEB_BOTGUARD, 8 s cap, one WebView
  per visitor id) + `PoTokenWebView` (hidden WebView, BotGuard Create/GenerateIT over the app's Ktor
  client) + `BotGuard.kt` + `provider/src/androidMain/resources/po_token.html`, ported from
  Metrolist/NewPipe.
  With VISIONOS refused, `WEB_REMIX__po` URLs seek and download whole (≈5 s cold, 0.4–1 s warm).
- `stream(songId, refused)` + `YouTubeStream.client`: on a CDN 403 the player asks again with that
  client refused.
- R8: `provider/consumer-rules.pro` keeps the `@JavascriptInterface` methods. Re-check the release
  dex when the stream chain changes.

## SABR (songs in parts)

Added 2026-12-10, debug build only (`YouTubeSabr.enabled`, set in `KreateApplication`), signed out,
every quality but ORIGINAL (the session); that and any song after a SABR client was refused takes
the clients with addresses as before.

- `YouTubeStreams.extractParts` asks innertubex with `sabrFirst`, through its own extractor that
  asks for no PO token, so the song starts at once. `YouTubeStream.sabr` (`SabrSource`) replaces
  `url` (`sabr://<id>`); the player reads it with `SabrDataSource`.
- Probed 2026-12-10 (one song, `WEB_REMIX_SABR__nopo`, no token): extraction 1.7–3.5 s cold, first
  audio 0.5 s after the first POST, about 340 kB (20 s) per POST. The parts are the file's bytes in
  order from byte 0 (init chunk 613 bytes starting `1A 45 DF A3`, then 10 s clusters, contiguous).
  Without a PO token YouTube stops after about 1 MB (60 s) with "stream protection requires
  attestation". innertubex's late token (`tokenSupplier`, 30 s, waits at 80 s of media) is meant for
  this: `SabrSource` is given `WebPoTokenProvider`'s `streamingDataToken`. NOT tested with a token.
- Device log 2026-12-10 (High, Wi-Fi or mobile unknown): `VISIONOS_SABR__nopo` was the client, the
  direct VISIONOS answered "no playable clients"; tap to audio 0.8-3.2 s, seeks 0.4 s, PO token made
  0.4-2.7 s after the start (64 ms for the same song's next read); a 192 s song played start to end
  in one stream with no warning.
- MP4 (itag 140 AAC, 139 HE-AAC, LOW and MEDIUM) probed the same day: the same layout, the first
  chunk is `ftyp` + `moov` + `sidx` (1043 bytes for itag 140), then one `moof`+`mdat` per ~10 s,
  contiguous from byte 0 (the first `moof` starts right where the `sidx` ends). `Mp4Index` reads the
  `sidx`. The MP4 seek itself isn't tried on a device or against YouTube.
- A seek reads the header's index (`ClusterIndex`: `WebmIndex` Cues or `Mp4Index` sidx, a first
  request at time 0 when no read of the song
  did), starts the stream 1 ms before the cluster and skips the bytes before the wanted one. Probed:
  `read(400000)` gave bytes identical to the same bytes of a read from 0, first piece in 0.4 s.
- Checked on the emulator (2026-12-10): the byte cache serves replays and a seek into a hole opens a
  new stream at the right byte (cue index, 0.05–0.5 s); a download over SABR ends at exactly
  `contentLength` and plays offline; `SabrDataSource` reopens after 30 s unread. A foss release
  build with the switch forced on (signed with the debug key) streams and seeks over SABR, so R8
  keeps what it needs. The switch (`YouTubeSabr.enabled`) is on in every build since 2026-12-10;
  SABR is tried first and the direct clients are the fallback (a refused SABR profile id goes into
  `refused`).
- Not done: Original and the session (they skip SABR), a test on mobile data where direct
  addresses answer 403.
- innertubex's catalog marks only `WEB_REMIX_SABR`, `WEB_SABR` and `TVHTML5_SIMPLY_SABR` as
  automatic; VISIONOS, Android and iOS SABR profiles are broken or probe-only.

## Signed-out vs session

- Streams stay signed out except ORIGINAL and what `YOUTUBE_PLAYBACK_LOGIN` says. Signed out, an
  age-restricted song answers `LOGIN_REQUIRED` "Sign in to confirm your age" with
  `desktopLegacyAgeGateReason` 1 (probed 2026-11-05 on WEB_REMIX with `contentCheckOk` and
  `racyCheckOk` sent, which innertubex always does), so `null` comes back. With the default
  `ON_FAILURE`, `YouTubeStreams.stream` asks again in the session when the library says
  `AGE_RESTRICTED`; `ALWAYS` asks in it first; `NEVER` keeps it signed out. Without a signed in
  account the setting does nothing.
- Verified 2026-11-05 with a Premium account, Wi-Fi quality ORIGINAL on the emulator:
  `WEB_REMIX__nopo`,
  itag 774, Opus, 281808 bps (about 256 kbps), `session: true`.
- Premium isn't detected: a non-Premium account on ORIGINAL gets 251 (High), possibly after a 403 →
  refused retry.
- Even a non-null signed-out stream can be refused (a `WEB_EMBEDDED_PLAYER__nopo` URL that 403s on
  every range was seen), which is why the 403 → refused retry exists.

## Client behavior (probed without sign-in or PO token)

- ANDROID_VR, IOS and ANDROID return direct `url`s (no `n`, no signatureCipher).
- Without a PO token, GVS URLs serve only the first ~1 MB: any range starting past it, any request
  asking for 1 MB+, and a request with no range return 403.
- Regular music videos streamed whole on some of those clients; YTM Topic tracks stopped at 1 MB on
  all of them, so the main YTM catalog needs a PO token or another route.
- Without visitorData, ANDROID_VR answered "Sign in to confirm you're not a bot" for Topic tracks;
  visitorData from a WEB_REMIX answer fixed it.
- TVHTML5 and WEB/WEB_REMIX need signatureTimestamp from the player JS plus decipher;
  ANDROID_MUSIC/IOS_MUSIC need sign-in.
- VISIONOS (id 101) has no PO token policy and needs no JS player; "made for kids" and age-limited
  videos don't play with it. Version 1.02 "can stall" on clean sessions and once 403'd on fresh
  mid-file seeks while 0.1 worked; 0.1 once answered HTTP 400. Both are intermittent, hence the
  fallback.

## References

- yt-dlp `yt_dlp/extractor/youtube/_base.py` `INNERTUBE_CLIENTS` (Unlicense).
- innertubex (GPL-3.0): client catalog in `extraction/strategy/PlaybackClientCatalog.kt`, fallback
  in `ContentAwareFallbackStrategy.kt`. Metrolist (GPL-3.0) uses it and re-resolves with another
  client when the CDN refuses a URL (`markStreamClientFailed`).
- Local copies may exist under the git-ignored `.ignore.d/` and can be behind: ask once whether to
  `git pull --rebase` them yourself before reading.
