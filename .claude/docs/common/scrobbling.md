<!--
  ~ Kreate
  ~ Copyright (C) 2026 KnightHat
  ~
  ~ This program is free software: you can redistribute it and/or modify
  ~ it under the terms of the GNU General Public License as published by
  ~ the Free Software Foundation, either version 3 of the License, or
  ~ (at your option) any later version.
  ~
  ~ This program is distributed in the hope that it will be useful,
  ~ but WITHOUT ANY WARRANTY; without even the implied warranty of
  ~ MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
  ~ GNU General Public License for more details.
  ~
  ~ You should have received a copy of the GNU General Public License
  ~ along with this program.  If not, see <https://www.gnu.org/licenses/>.
 -->

# Scrobbling services

How ListenBrainz (`:listenbrainz`) and an OpenSubsonic server behave, as tried on 2026-11-30.
Test accounts never go in the repo or in tests.

## OpenSubsonic (Navidrome 0.64.2)

- `scrobble` takes `id`, `time` (ms) and `submission`: `false` is "playing now", `true` counts a
  play. `getSong` shows `playCount` and `played` (the `time` sent); `getNowPlaying` names the
  client.
- **An unknown song id is answered `ok`**, so a play of a removed song just leaves the queue.
  Other servers may answer error 70, which drops it too.
- There's no call that takes a counted play back.

## ListenBrainz

- No application key: each user pastes their own token, sent as `Authorization: Token <token>`.
  Requests also carry a `User-Agent` naming the app.
- **A valid token isn't enough.** An account without a verified email passes `validate-token`, but
  `submit-listens` (`playing_now` too) answers 401:
  `{"code":401,"error":"The listens were rejected because your MetaBrainz account does not have a
  verified email address. …"}`. A bad token is a 401 too, so only the words "verified email" tell
  them apart. A reworded message would show as a rejected token.
- Listen types: `playing_now` (must have no `listened_at`), `single` (one listen) and `import`
  (several). `listened_at` can't be before 1033430400 (2002-10-01).
- The client caps a submission at 1000 listens and the app sends 100. A 400 won't get better on a
  retry, so the batch is dropped.
- A 200 counts only with `"status": "ok"` in the body: a captive portal answers 200 too.
- Rate limit: `X-RateLimit-Limit` (30 when seen), `X-RateLimit-Remaining` and
  `X-RateLimit-Reset-In` (seconds). The client waits when nothing remains or on a 429.
