# File index

Where each source file lives and what it does, in parts under `.claude/file-index/`. Grep the
folder for a file or class name (`grep -rn 'SongCaches' .claude/file-index/`), or read only the
part for the folder you work in. Module shape and rules: `.claude/rules/common/modules.md`.

## `common/` — Every target

| Part              | Covers                                                                                      |
|-------------------|---------------------------------------------------------------------------------------------|
| `compose-app.md`  | `:composeApp` commonMain: logic, theme and texts every app shares                           |
| `model.md`        | `:model`: shared enums and small types                                                      |
| `database.md`     | `:database`: Room database, DAOs, repositories, paging, schema                              |
| `preferences.md`  | `:preferences`: settings, secrets, profiles, backups of preferences                         |
| `provider.md`     | `:provider`: OpenSubsonic and YouTube providers, plus the proxy files of every module       |
| `lyrics.md`       | `:lyrics`: lyrics sources, finder, parser                                                   |
| `shazam.md`       | `:shazam`: Shazam's signature from raw PCM and the lookup on its server                     |
| `discord.md`      | `:discord`: OAuth2 sign in, gateway client and presence of Discord's Rich Presence          |
| `listenbrainz.md` | `:listenbrainz`: checking a ListenBrainz user token and submitting listens                  |
| `lastfm.md`       | `:lastfm`: Last.fm's browser sign in, now playing and scrobbles (patreon only)               |
| `api.md`          | `:api`: the project's own API (Patreon sign in, token refresh), address given at build time |
| `tests.md`        | unit tests of every module                                                                  |

## `android/` — Android: the phone and TV apps share it

| Part                 | Covers                                                                                             |
|----------------------|----------------------------------------------------------------------------------------------------|
| `compose-app.md`     | `:composeApp` androidMain: backup, downloads, export, view models, Android helpers                 |
| `playback.md`        | `:composeApp` `playback/`: controller, data sources, caches, loudness, sleep timer                 |
| `source.md`          | `:composeApp` `source/`: local, OpenSubsonic and YouTube glue, covers                              |
| `baselineprofile.md` | `:android:baselineProfile`, `:tv:baselineProfile`: the baseline profile recorders (generator test) |

## `phone/` — Phone app (`:android`)

| Part          | Covers                                                                                                              |
|---------------|---------------------------------------------------------------------------------------------------------------------|
| `app.md`      | `:android` root (application, activities, profiles, Koin modules), `notification/`, `auto/`, `download/`, resources |
| `playback.md` | `:android` `playback/`: the playback service and its module                                                         |
| `ui.md`       | `:android` `ui/component/`, `ui/navigation/`, `ui/theme/`                                                           |
| `screens.md`  | `:android` `ui/screen/`: every screen                                                                               |

## `tv/` — TV app (`:tv`)

| Part    | Covers                                                          |
|---------|-----------------------------------------------------------------|
| `tv.md` | `:tv`: the Android TV app (application, activity, TV resources) |

## `desktop/` — Desktop app (`:desktop`)

| Part         | Covers                          |
|--------------|---------------------------------|
| `desktop.md` | `:desktop`: no source files yet |

A new file goes in the folder of the app or source set it is in, in the part for its package;
`commonMain` of a library module is `common/`.
