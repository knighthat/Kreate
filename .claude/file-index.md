# File index

Where each source file lives and what it does, in parts under `.claude/file-index/`. Grep the
folder for a file or class name (`grep -rn 'SongCaches' .claude/file-index/`), or read only the
part for the folder you work in. Module shape and rules: `.claude/rules/modules.md`.

| Part                 | Covers                                                                                                                                          |
|----------------------|-------------------------------------------------------------------------------------------------------------------------------------------------|
| `app.md`             | `:android` root (application, activities, profiles, Koin modules), `notification/`, `auto/` (Android Auto), `preferences/`, `utils/`, resources |
| `app-playback.md`    | `:android` `playback/`: service, controller, data sources, caches, loudness, sleep timer                                                        |
| `app-source.md`      | `:android` `source/`: app-side glue for local, OpenSubsonic and YouTube sources, covers, reactions                                              |
| `app-ui.md`          | `:android` `ui/component/`, `ui/navigation/`, `ui/theme/`                                                                                       |
| `app-screens.md`     | `:android` `ui/screen/`: every screen and its view model                                                                                        |
| `compose-app.md`     | `:composeApp`: the code `:android`, `:tv` and `:desktop` share                                                                                  |
| `tv.md`              | `:tv`: the Android TV app (application, activity, TV resources)                                                                                 |
| `model.md`           | `:model`: shared enums and small types                                                                                                          |
| `database.md`        | `:database`: Room database, DAOs, repositories, paging, schema                                                                                  |
| `preferences.md`     | `:preferences`: settings, secrets, profiles, backups of preferences                                                                             |
| `provider.md`        | `:provider`: OpenSubsonic and YouTube providers, plus the proxy files of every module                                                           |
| `lyrics.md`          | `:lyrics`: lyrics sources, finder, parser                                                                                                       |
| `shazam.md`          | `:shazam`: Shazam's signature from raw PCM and the lookup on its server                                                                         |
| `discord.md`         | `:discord`: OAuth2 sign in, gateway client and presence of Discord's Rich Presence                                                              |
| `listenbrainz.md`    | `:listenbrainz`: checking a ListenBrainz user token and submitting listens                                                                      |
| `api.md`             | `:api`: the project's own API (Patreon sign in, token refresh), address given at build time                                                     |
| `baselineprofile.md` | `:android:baselineProfile`, `:tv:baselineProfile`: the baseline profile recorders (generator test)                                              |
| `tests.md`           | unit tests of every module                                                                                                                      |

A new file goes in the part for its folder; a new folder of `:android` big enough to need its own
part
gets one, added to this table.
