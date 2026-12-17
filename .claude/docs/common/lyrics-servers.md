# Lyrics servers

How the servers behind the `:lyrics` sources behaved when probed. These explain choices in the
source classes that the code alone doesn't justify; re-probe before changing a source, and check
here first if lyrics stop appearing.

- **BetterLyrics** (`lyrics-api.boidu.dev/getLyrics?s&a&d&al`): answers `{"ttml":…}` only for songs
  already cached on its server. Anything else is 401 "Uncached queries require a valid API key via
  X-API-Key header". Kreate has no key, so 401 means "no lyrics". TTML carries
  `itunes:timing="Word|Line|None"`. With `al` it can answer with another song: Breaking Benjamin's
  "Give Me a Sign" with `al=Dear Agony` and `d` gave the title track "Dear Agony" (2026-12-07),
  without `al` the right song. Another song of that album ("I Will Not Bow") was only cached with
  `al`, so the source asks without it first, then with it. The answer names no title to check
  against. `x-ratelimit-remaining` ran out after a handful of requests.
- **LyricsPlus** (`<mirror>/v2/lyrics/get?title&artist&duration(s)&album`): JSON with `type`
  (Word/Line/…), `metadata.source` (e.g. "Apple"), `lyrics[]` with `syllabus`. Mirrors are flaky:
  `lyricsplus.prjktla.my.id` works but sometimes 502s; `lyricsplus.binimum.org` answers 404 when its
  upstreams time out, so its 404 isn't reliable; `lyricsplus.atomix.one` didn't answer;
  `lyricsplus-seven.vercel.app` is disabled (402).
- **LRCLIB** (`/api/search`): entries have `duration`, `instrumental`, `plainLyrics`,
  `syncedLyrics`, plus newer `hasWordSync` and `lyricsfile`. Word timing is only in `lyricsfile`
  (YAML: `lines` of `text`/`start_ms`/`end_ms`/`words`; `syncedLyrics` stays per line; example:
  id 27172886, Breaking Benjamin - Defeated), which `Lyricsfile.kt` converts to enhanced LRC.
  `<mm:ss.xx>` tags in `syncedLyrics` still count as word timing. It rate-limits and dislikes
  parallel requests, which is why `LyricsFinder` asks sources one at a time. Limits per IP (docs,
  2026-12-17, "may change"): ~45 requests/min for a generic client, ~90 with a `User-Agent`
  naming the app, ~180 (plus ~6,000 app-wide) with a registered `Lrclib-App-Id` (public, safe to
  ship, a constant in `LrcLibSource`; developer portal
  `lrclib.net/developers`,
  optional). An unknown ID answers 401, so
  `LrcLibSource` drops it for the rest of the run. A 429 carries `Retry-After`; it waits up to 5 s
  (+ up to 30% jitter) and asks once more, longer waits fail the source so the next one is asked.
  Docs: `lrclib.net/docs.md`.
- Not checked yet: whether BetterLyrics or LyricsPlus send translations or romanization.
