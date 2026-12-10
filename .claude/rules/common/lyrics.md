---
paths:
  - "lyrics/**"
  - "android/src/main/kotlin/**/ui/screen/player/Lyrics*"
  - "android/src/main/kotlin/**/ui/screen/player/SyncedLyrics*"
  - "composeApp/src/*/kotlin/**/*Lyrics*"
---

# Lyrics

The `lyrics` table has one row per (song_id, source). Lyrics are stored raw, compressed in a blob
(`LyricsText` in `:database`), and parsed when shown.

Loading rules (`loadLyrics` in `:composeApp`'s `LyricsLoading.kt`); don't change them without
asking:

0. Lyrics imported from a file (`LyricsProvider.FILE`, `LyricsImport.kt`) show before any source's,
   even with `LYRICS_ALWAYS_LIVE`, unless a source was picked from the bar or words were typed.
   `FILE` is never a `LyricsSource`, never in the settings' source list, and only ever stored.
   0b. A song on the device (`Origin.LOCAL`) with no source picked ignores the settings' source and
   `LYRICS_ALWAYS_LIVE`: stored rows in ask order, then the lyrics tag of its file
   (`EmbeddedLyrics`, TagLib; read each time, never saved, since scans don't read tags), then the
   fetch. Reload and typed searches skip the file. The phone only: the TV player passes no reader
   (maintainer, 2026-12-09, no setting for it).
1. Opening the page: if the DB has a row for any source, show it whatever its timing (maintainer,
   2026-12-05): the row of the source from settings (`LYRICS_SOURCE`) first, else the other
   sources' in ask order. The setting only decides what is fetched when none is stored.
2. Changing source from the bar: same check for the picked source.

- No lyrics from a source: "<source> has no lyrics for this song." + "Press Change source below to
  pick another source." + a **Reload** button that fetches that source again, skipping the DB.
- A search with typed words asks every source and saves under the one that answered.
- Every fetch is saved, replacing that source's row.
- `LYRICS_ALWAYS_LIVE` only stops source lyrics from being read from the DB (imported lyrics
  still show).
- Lyrics show no more finely timed than `LYRICS_SYNC`.
- Leaving the page resets the bar's choices (`player.md`).

`LyricsFinder` asks sources one at a time, never in parallel (LRCLIB rate-limits).

How the servers behind the `:lyrics` sources behaved when probed (re-probe before changing a
source, check it first if lyrics stop appearing): `.claude/docs/common/lyrics-servers.md`.
