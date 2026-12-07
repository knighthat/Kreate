# File index: `:listenbrainz`

Paths are relative to `listenbrainz/src/commonMain/kotlin/me/knighthat/kreate3/listenbrainz/`;
checked against the tree on 2026-11-30, verify a path still exists before relying on it. Map of the
parts: `.claude/file-index.md`.

Kotlin Multiplatform, commonMain only. Depends only on libraries (Ktor core, kotlinx serialization
JSON, Kermit, coroutines); knows nothing of the app. The app side is `scrobble/` in `:composeApp`.

- `Listen.kt` — `Listen` (artist, track, release, duration, `listenedAt`; `EARLIEST`, the oldest
  time the server takes), `ListenType` (`PLAYING_NOW`, `SINGLE`, `IMPORT`), `toJson` (no
  `listened_at` for the song playing now; `additional_info` names Kreate and its version).
- `ListenBrainzClient.kt` — `validateToken` → `TokenCheck`, `submit` → `SubmitResult`; requests one
  at a time (a 401 about a missing verified email is `EmailNotVerified`), 1 s apart, none while the
  rate limit headers or a 429 ask to wait, the app client's
  retries turned off, a 200 counts only with `status: ok`.
