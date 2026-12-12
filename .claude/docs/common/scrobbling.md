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

How ListenBrainz (`:listenbrainz`), Last.fm (`:lastfm`, patreon only) and an OpenSubsonic server
behave, as tried on 2026-11-30. Test accounts and keys never go in the repo or in tests.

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

## Last.fm

### Signing in

- The app has one API key and shared secret, both shipped in the APK.
- Browser sign in: `https://www.last.fm/api/auth/?api_key=…&cb=kreate3://lastfm/callback`, then
  the callback gets a `token` for `auth.getSession`.
- **The custom scheme works although the account form refuses it** as the callback URL ("isn't a
  valid URL"): `cb` in each request is enough. A desktop browser couldn't open it; Chrome on the
  emulator returned to the app.
- Without `cb`: `auth.getToken`, approve it in a browser, `auth.getSession`. Handy for a test
  session.
- A session key doesn't run out. Error 9 means it no longer works.

### Requests

- All are form `POST`s. `api_sig` is the MD5 of every parameter's name and value joined in name
  order, followed by the secret; `format` and `api_sig` stay out of it.
- Errors: 6 and 7 can't be fixed by sending again, 9 needs a new sign in, 29 is the rate limit.
- `track.scrobble` takes up to 50 songs and can accept a request while ignoring songs in it
  (`scrobbles.@attr.ignored`). Songs of 30 seconds or less don't count.
- A song is sent under one artist. Last.fm may show its own spelling ("Yena" for "YENA").
- `www.last.fm` refuses automated fetches.

### Pro requirement from 2026-12-01

From secondary sources (Last.fm's own posts weren't read); check again on or after that date.

- A new API key needs a Pro account (owner only, not the app's users).
- Existing keys of free accounts keep scrobbling: reporting played tracks, now playing and the two
  sign-in calls (the article doesn't name the methods). Every other method needs Pro, including
  `user.getRecentTracks`, which reads a test scrobble back.
- An announcement that such keys would stop entirely was reversed around 11-26, so older pages
  say otherwise.
- Sources: [Navidrome's docs](https://www.navidrome.org/docs/usage/integration/external-services/),
  [linuxundich](https://linuxundich.de/en/lastfm-scrobbling-without-pro-api/),
  [a pull request listing read methods](https://github.com/thomasbnt/lastfmprofile/pull/173).

### Commercial use

The terms (<https://www.last.fm/api/tos>) weren't read directly. Clause 3.1, as
[quoted elsewhere](https://github.com/liverty-music/backend/issues/953): "You are permitted to use
the Last.fm Data solely for non-commercial purposes and for no other purpose". Commercial use needs
Last.fm's agreement, asked for at partners@last.fm. Nothing read says whether an app for paying
supporters is commercial.
