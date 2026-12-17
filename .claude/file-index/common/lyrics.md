# File index: `:lyrics`

Paths are relative to `lyrics/src/commonMain/kotlin/me/knighthat/kreate3/`; checked against the tree
on
2026-10-20, verify a path still exists before relying on it. Map of the parts:
`.claude/file-index.md`.

Kotlin Multiplatform, commonMain only. `MiniXml.kt` reads TTML (a small XML reader of elements,
attributes, text and entities, no SAX).

Depends only on `:model` (api) plus Ktor/serialization/Koin.

- `LyricsQuery.kt` — song id + `Origin` + title/artists/album/duration.
- `LyricsSource.kt` — interface (`provider: LyricsProvider`, `name`, main-safe `find`) and
  `FoundLyrics` (raw `text` as the source gave it — plain/LRC/TTML/LyricsPlus JSON, `sync`,
  `source: LyricsProvider`, `credit`). The DB stores that raw text; parsing happens when shown.
- `LyricsContent.kt` — parsed model: `PlainLyrics`, `SyncedLyrics` of `LyricsLine` (start, end?,
  text, `words`, `background`) / `LyricsWord`; `coarsenedTo(sync)`.
- `LyricsParser.kt` — main-safe `parseLyrics(text)` sniffs the format (`<` TTML, `{` LyricsPlus,
  LRC, else plain; unreadable → plain), `parseClock`, `withEnds`. `LrcParser.kt` (LRC + enhanced
  LRC with `<…>` or inline `[…]` word times, offset, multi-time lines), `TtmlParser.kt` (SAX,
  namespace-aware: p/span, x-bg backing lines,
  itunes:timing), `LyricsPlusParser.kt` (syllabus, isBackground).
- `LyricsFinder.kt` — asks sources in order, never in parallel; `find(query, wanted, exclude)` stops
  at `wanted` sync, else most finely timed; `LyricsException` when nothing found and a source
  failed.
- Sources: `BetterLyricsSource.kt` (TTML), `LyricsPlusSource.kt` (mirrors, JSON),
  `LrcLibSource.kt` (/api/search, LRC; `Lyricsfile.kt` turns its word-timed `lyricsfile` YAML into
  enhanced LRC) — see `.claude/rules/common/lyrics.md`. The YouTube one is
  `composeApp/.../source/youtube/YouTubeLyricsSource.kt` and `.../source/opensubsonic/
  OpenSubsonicLyricsSource.kt` (synced lyrics kept as LRC; both need `:provider`), bound in
  the phone's and the TV's `KreateApplication`.
- `LyricsModule.kt` — Koin `lyricsModule(appVersion)`: each source `bind LyricsSource::class`
  (BetterLyrics and LyricsPlus in `nonFreeLyricsModule`; not in foss or TV);
  `LyricsFinder(getAll<LyricsSource>().sortedBy { it.provider })`.
- App side: `ui/screen/player/SyncedLyricsList.kt` (LazyColumn, position every frame while playing,
  lit lines, word fill drawn with clipRect + drawText from the TextLayoutResult in the draw phase,
  auto-scroll to 1/3 unless dragged, tap line = seek); `ui/screen/player/LyricsPage.kt` (shows
  lyrics coarsened to the preferred timing; `loadLyrics` in `:composeApp`'s `LyricsLoading.kt`
  follows `.claude/rules/common/lyrics.md`),
  settings in `PlayerSettingsScreen` Lyrics section. DB `lyrics` table: `sync`, `source`
  (LyricsProvider by name), `credit` columns. Settings `LYRICS_SOURCE`/`LYRICS_SYNC` are enum prefs.
