# File index: `:model`

Paths are relative to `model/src/commonMain/kotlin/me/knighthat/kreate3/`; checked against the tree
on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Kotlin Multiplatform (Android and JVM targets), common code only, package
`me.knighthat.kreate3.model`, rules in its
`build.gradle.kts` header (see `.claude/rules/common/modules.md`).

- `LibrarySort.kt` (`AlbumListSort`, `ArtistListSort`, `PlaylistListSort`: what the home tabs sort
  by; `readsHistory` for play time), `PlaylistSongSort.kt` (the fields an app playlist's songs are
  sorted by, in order of priority;
  `readsHistory` for the play time ones), `Origin.kt` (moved from database/model 2026-10-19),
  `LyricsSync.kt` (NONE/LINE/WORD),
  `LyricsProvider.kt` (BETTER_LYRICS, LYRICS_PLUS, LRCLIB, YOUTUBE, OPEN_SUBSONIC — declaration
  order = ask order).
  All stored by name: never rename.
