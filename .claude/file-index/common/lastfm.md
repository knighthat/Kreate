# File index: `:lastfm`

Paths are relative to `lastfm/src/commonMain/kotlin/me/knighthat/kreate3/lastfm/`; checked against
the tree on 2026-11-30, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Kotlin Multiplatform, commonMain only, a `patreon`-only dependency of `:android`. Depends only on
libraries (Ktor core, kotlinx serialization JSON, Okio for MD5, Kermit, coroutines); knows nothing
of the app. The app side is `android/src/patreon/…/patreon/lastfm/`.

- `LastFmClient.kt` — `authorizeUrl(callback)`, `session(token)` → `SessionResult`,
  `updateNowPlaying` and `scrobble` (50 at most) → `LastFmResult`; every call a signed form `POST`
  (error 9 = sign in again, 6/7 = dropped, 29 = rate limit, others kept), one at a time 1 s apart,
  the app client's retries off; `LastFmTrack`.
