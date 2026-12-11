---
paths:
  - "provider/**"
  - "android/src/main/kotlin/**/playback/**"
  - "android/src/main/kotlin/**/ui/screen/settings/network/**"
  - "android/src/main/kotlin/**/ui/screen/detail/**"
  - "composeApp/src/*/kotlin/**/source/**"
  - "composeApp/src/*/kotlin/**/playback/**"
  - "composeApp/src/*/kotlin/**/ui/screen/settings/network/**"
  - "composeApp/src/*/kotlin/**/ui/screen/detail/**"
---

# External sources (YouTube, OpenSubsonic, Jellyfin)

Per source: `youtube.md`, `opensubsonic.md`; sync: `sync.md`.

## Gates

- Nothing contacts the OpenSubsonic server while `Preferences.OPEN_SUBSONIC_ENABLED` is off, saved
  credentials or not: check it before every request, stream and cover URL included, and treat off
  as "no source". `OPEN_SUBSONIC_AUTH` picks password or API key; the other is kept, unused.
  One exception (maintainer, 2026-11-24): the TV sign-in screen, which has no on/off switch (Sign in
  turns the server on), pings the typed `https://` address without credentials
  (`stagedOpenSubsonicProvider`) to find a self-signed certificate before anything is saved.
- Jellyfin is gated the same way by `Preferences.JELLYFIN_ENABLED`. Only a token is kept, never the
  password, and a new server address forgets it before anything is sent there. Stream addresses
  carry the token (`ApiKey`): never store or log them, and read none (kept, paused or seeked) once
  the source is off (`DataSourceResolver.requireOn`, OpenSubsonic too). Radio is the instant mix. Liked songs sync with the server's favorites
  (`JellyfinLibrary`, `JELLYFIN_SYNC_SONGS`); albums and artists show live on the home tabs and
  their favorites are bookmark and follow (`JELLYFIN_SYNC_ALBUMS`/`_ARTISTS`, `SyncMode`). The server's playlists show live (`JELLYFIN_SYNC_PLAYLISTS`), songs can be added to them and
  they can be made in the app; they are not edited, renamed or deleted there. Plays are reported to the server
  (`JELLYFIN_REPORT_PLAYS`, `JellyfinScrobbleService`: now playing and a counted play). Direct play
  (`JELLYFIN_DIRECT_PLAY`, on) streams its songs without the song cache, like OpenSubsonic's. Volume
  levelling uses the
  server's normalization gain (`SongFormatRecorder`, kept as a loudness against -18 LUFS). ListenBrainz
  (`LISTENBRAINZ_JELLYFIN`, off) and Discord (`DISCORD_JELLYFIN`, on) take Jellyfin songs like
  OpenSubsonic ones; the setup wizard signs in with `stagedJellyfinProvider`, TV has the sign in,
  library, search and album, artist and playlist pages. Quality below Original is HLS from the
  server, played, cached and downloaded in segments (`playback-pipeline.md`); TV streams it, no
  downloads. Not offered yet: exporting a segment download, Android Auto,
  voice search.
- A Coil 3 `Fetcher` that returns `null` hands the data to the next fetcher (the Ktor network one),
  which would request the URL unsigned while the server is off. Fetchers guarding a gate **throw**
  (`IOException`), never return `null` (see `OpenSubsonicCoverFetcher`).
- `YOUTUBE_ACCOUNT_ENABLED` off: YouTube requests carry no cookies (signed out; search still
  works, no library or like sync). The saved session is kept.

## Who is signed in

`YouTubeAccountStore` and `OpenSubsonicServer` (`:provider`) hold the account and server state of
each source, asked when the app starts and again when its settings change. Read them (`isLoggedOut`,
`user`, `state`, `server`) instead of asking the server again; a new check that
only tells who is signed in belongs in them. YouTube's `Checking` and OpenSubsonic's `UNKNOWN`
mean not known yet, which is neither signed in nor out.

## Proxies

The app proxy (`NETWORK_PROXY_*`, Network page) covers every request; a source whose own proxy is
on uses that instead. A proxy that's on but has no host or port blocks the requests it covers, it
never falls through. A new source reads its proxy through `sourceProxy()` (`SourceProxy.kt`); the
shared Ktor client gets `networkProxy()` for free. Library pitfalls:
`.claude/docs/android/proxies.md`.

## Settings pages

Each source has its own settings page behind a "Configure X" row on the Network page (summary: a
short status such as "Off", the account, or the server's name and version without its build tag). A
`MainSwitch` sits at
the top; when off, nothing else shows and saved values are kept. New options go on the source's
page under a section heading, never back on the Network page.
