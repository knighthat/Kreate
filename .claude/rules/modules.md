---
paths:
  - "**/build.gradle.kts"
  - "settings.gradle.kts"
  - "model/**"
  - "app/src/foss/**"
  - "app/src/github/**"
  - "app/src/patreon/**"
  - "app/src/nonfree/**"
---

# Modules

Shape: `:model` (pure Kotlin/JVM, no deps) ← `:database`, `:preferences`, `:lyrics`, `:provider`,
`:app`. `:provider` → `:database`, `:preferences`; `:app` → everything. `:lyrics` sees only
`:model`; `:database` and `:preferences` don't know each other (`ProfileUserSync` in `:app` bridges
them). `:discord` (Discord's Rich Presence) depends on no module; `:app` keeps the tokens and hands
it a
client and the access token. `:shazam` (naming songs) depends on no module either; `:app` records
the microphone and hands it raw PCM.
`:api` (the project's own API: Patreon sign in, token refresh) depends on no module either; only
`patreon` has it (`patreonImplementation`, app code in `app/src/patreon/`; each platform registers
its own Koin `platformModule` in `app/src/<platform>/`, with its own screens as `PlatformEntries`
so `main` never names them; UI checks `BuildConfig.FLAVOR == "patreon"`);
`:app` hands it a client and stores the tokens. Its addresses are `KREATE_API_URL` and
`KREATE_FILES_URL`
(environment, else `local.properties`) at build time, never literals in code; a build without one
has no such API.

- Keep modules independent: a module depends only on `:model` plus libraries unless it truly can't
  work without another. Don't add `project(":x")` to reach one or two types.
- Shared **vocabulary** (enums, ids, tiny data classes; no I/O, Android, Room, Koin or logic) that
  two or more separated modules need goes to `:model`. Its rules are in the header of
  `model/build.gradle.kts`.
- Shared **behavior** doesn't: the consumer module declares an interface and `:app` implements it
  and registers it in Koin (`bind` + `getAll`), like `ActiveUser`/`ProfileUserSync` or
  `YouTubeLyricsSource`.
- Enums are stored by name (Room and `enumCodec`): moving one between packages is safe, renaming a
  value is not.

## `:app` flavors

`platform` (`github` default, `foss`, `patreon`), one dimension. Unflavored `:app` task names
don't exist: use `installGithubDebug`, `testGithubDebugUnitTest`, etc. Tests run only on `github`
(see `testing.md`). The architectures are ABI splits, not flavors: a build running a `*Release`
task makes the universal APK plus one per ABI (`armv7`, `arm64`, `x86`, `x86_64`) from a single
compile and R8 run, in every platform; debug builds stay one universal APK. versionCode = catalog
`versionCode` × 10 + ABI digit (universal 0, armv7 1, arm64 2, x86 3, x86_64 4), set per APK, so
`BuildConfig.VERSION_CODE` is always the universal one's: read the installed APK's from
`PackageInfo` (`BuildConfig.ABIS` names the digits). `foss` must meet
F-Droid standards: no telemetry, no proprietary libraries (`verifyFoss…Dependencies` fails
`preBuild` on a banned group, extend `proprietaryGroups` in
`app/build.gradle.kts`), no dependency blob in the APK. Don't add a library there without checking
its
license and what it phones home.

`foss` also leaves out non-free network services (F-Droid's NonFreeNet): `:discord` and `:shazam`
are `githubImplementation`/`patreonImplementation` only, and the app code using them sits in
`app/src/nonfree/`, a source dir of `github` and `patreon`. What `main` calls from there exists
in `app/src/foss/` too (same name, a stand-in); `main` checks `BuildConfig.NON_FREE_NET` for UI that
says "Not available in FOSS build"; foss turns their settings off in each profile at start
(`NonFreeNetOff`), so they read as off. `app/src/foss/AndroidManifest.xml` removes what only those
services need (the Discord callback, `RECORD_AUDIO`). A new non-free service follows the same
split. Any feature a build leaves out keeps its settings on screen there, dimmed and doing nothing,
with `status_not_available_in` (the platform, uppercase) as the summary, never hidden; its stored
values are written off at start and whenever they come back (after `Preferences.awaitProfile` for
a profile's, `Preferences.awaitLoaded` for `GlobalPreferences`). Only `github` updates itself
(`AppUpdater` in Koin; the others keep `AUTO_UPDATE_MODE` at OFF with `AutoUpdateOff`; its install
permissions are in `app/src/github/AndroidManifest.xml`): F-Droid forbids it in `foss`. Every
platform ships the merged translations of `app/src/crowdin/res/values-*` (a resource dir of `main`),
patreon's own texts' translations sit in `app/src/patreon/res/values-*`. APKs are
`app/build/outputs/apk/<platform>/<type>/kreate-<abi>.apk`, foss's `kreate-foss-<abi>.apk`
(`<abi>` is `universal` or an architecture; foss releases only its universal APK).
