---
paths:
  - "**/build.gradle.kts"
  - "settings.gradle.kts"
  - "model/**"
  - "android/src/foss/**"
  - "android/src/github/**"
  - "android/src/patreon/**"
  - "android/src/nonfree/**"
  - "android/src/updater/**"
  - "api/**"
  - "android/baselineProfile/**"
  - "tv/baselineProfile/**"
  - ".gitlab/ci/release.yml"
---

# Modules

Shape: `:model` (Kotlin Multiplatform, common code, no deps) ← `:database`, `:preferences`,
`:lyrics`, `:provider`,
`:android`. `:provider` → `:database`, `:preferences`; `:composeApp` → `:model`, `:database`,
`:preferences`, `:provider`, `:lyrics`, `:listenbrainz`; `:android` → everything. `:lyrics` sees
only
`:model`; `:database` and `:preferences` don't know each other (`ProfileUserSync` in `:composeApp`
bridges
them). `:discord` (Discord's Rich Presence) depends on no module; `:android` keeps the tokens and
hands
it a
client and the access token. `:shazam` (naming songs) depends on no module either; `:android`
records
the microphone and hands it raw PCM.
`:listenbrainz` (submitting listens) depends on no module; `:composeApp` queues the listens, keeps
the
sign in and hands it a client. It is a free service, so every flavor has it.
`:lastfm` (Last.fm scrobbling) depends on no module either and is `patreonImplementation` only,
its app code in `android/src/patreon/`.
`:api` (the project's own API: Patreon sign in, token refresh, backups, app updates) depends on no
module either; only
`patreon` has it (`patreonImplementation`, app code in `android/src/patreon/`; each platform
registers
its own Koin `platformModule` in `android/src/<platform>/`, with its own screens as
`PlatformEntries`
so `main` never names them; UI checks `BuildConfig.FLAVOR == "patreon"`);
`:android` hands it a client and stores the tokens. Its addresses are `KREATE_API_URL` and
`KREATE_FILES_URL`
(environment, else `local.properties`) at build time; a build without one has no such API. Neither
address is ever written anywhere in the repo, comments and docs included: name the variable instead
(links to the website's pages are fine).
Last.fm is `patreon`'s alone: `LASTFM_API_KEY` and `LASTFM_SECRET` (environment, else
`local.properties`) become its `BuildConfig` fields at build time, never literals in code or a file
of
the repo; a build without them has no Last.fm.
How ListenBrainz, Last.fm and an OpenSubsonic server's `scrobble` behave (errors, sign in,
terms): `.claude/docs/common/scrobbling.md`.

- Every library module (all but the apps `:android`, `:tv`, `:desktop` and the two baseline profile
  modules) is Kotlin Multiplatform (`kotlin.multiplatform` + the AGP plugin
  `com.android.kotlin.multiplatform.library`) with an `android` and a `jvm()` target; iOS
  isn't declared (it needs a Mac to check). Common code has no `java.*`, `javax.*`, `android.*` or
  OkHttp imports, and nothing checks it: with only JVM targets the compiler accepts them, so grep
  `src/commonMain` for those imports after a change. A platform need is an `expect` declaration
  (small leaf things) or an interface the app binds (`AppDirectories`, `DatabasePlatform`).
  An `expect` sits in a `commonMain` file named for what it declares (`<Name>.kt`); its actuals sit
  beside it in the same package as `<Name>.android.kt` (`androidMain`) and `<Name>.jvm.kt`
  (`jvmMain`), never a plain `<Name>.kt` in a platform source set. Don't park an `expect` in an
  unrelated file: give it its own, so the actuals can carry the same name.
  `:provider` keeps the OkHttp network (proxies, trust of self-signed servers) and the actuals of
  `Platform.android.kt` and `Platform.jvm.kt`: the files are identical, change both.
  `androidMain` also has the WebView and `Context`. Tests are JVM tests in
  `src/androidHostTest/` (see `testing.md`). `:api` has no `BuildConfig`: its build file writes
  `BuildConfig.kt` with the two addresses.
- `:android:baselineProfile` and `:tv:baselineProfile` (`com.android.test`, inside the module they
  target, not Kotlin Multiplatform) record the baseline profiles kept in
  `android/src/main/generated/baselineProfiles/`
  and `tv/src/main/generated/baselineProfiles/`; how to make them again, and why never through
  Gradle on a device with data: `.claude/docs/android/baseline-profile.md`.
- App-side modules: `:android` is the phone app (`me.knighthat.kreate3`, the old `:app`); `:tv`
  (Android TV app `me.knighthat.kreate3.tv`, name KreateTV, its own listing and data) has its
  own `KreateApplication` (its own Koin list: no `providerModule` or downloads) and
  `KreateActivity`
  (leanback launcher, system splash held until the preferences load, `KreateTheme`), no flavors
  (always foss: `verify<Variant>Dependencies` checks every variant, versionName ends `+foss`) and
  the same ABI splits as `:android` (`tv/build/outputs/apk/<type>/kreate-androidtv-<abi>.apk`);
  `:desktop` (JVM app) is empty so far. All three depend on `:composeApp`.
- `:composeApp` (KMP library, targets `android` and `jvm()`; `androidResources` on, `R` is
  `me.knighthat.kreate3.composeapp.R`, and `android.nonTransitiveRClass=false` lets `:android`
  reach its keys) holds what phone and TV share: the Android code behind the apps (source,
  playback, download, playlist import, backup, MusicBrainz, lyrics loading, routes, helpers) and
  the view models, with the texts they read in `src/commonMain/composeResources/values/` (new keys
  of
  shared code go there, see `strings.md`). Its tests are in
  `src/androidHostTest/`.
  `networkModule(debug)` is `expect`/`actual` there too: OkHttp engine on Android (the pooled
  `OkHttpClient`, `HttpClientFactory`, proxy, request log), CIO on the desktop (`desktop.md`). The
  snackbar (`Messages.kt`) and `Notifier`/
  `Message`
  are in `commonMain` too, an `AppChannel` is only a name there and its Android id, texts and
  importance are extensions in `androidMain`. Other components and screens stay per app. The theme
  is shared: `KreateTheme` and the palettes (`ColorPalettes`, plain ARGB numbers) are in
  `commonMain` on Compose Multiplatform (`org.jetbrains.compose`; the apps keep androidx Compose,
  the build merges them), what a platform
  decides is `expect`/`actual` (`SystemTheme.kt`: wallpaper colors, bar icons), and the bundled
  Inter
  is a Compose resource (`composeResources/font/inter.ttf`, `Res.font.inter`, read by
  `rememberInterFontFamily()`), not `R.font`.
  `res/values/colors.xml` keeps only what XML reads (`black`, `white`,
  `notification_icon`). The launcher icons (`ic_launcher*`, the mipmaps) and `ic_splash` with its
  `splash_icon` color live in `:composeApp`'s `res/`, so `:tv` and `:android` share them.
- What `:composeApp` needs from an app that it can't contain (notifications, the playback service,
  Android Auto, `KreateApplication`, `AppLanguage`) is an interface in `:composeApp` that `:android`
  implements and binds in Koin: `PlaybackHost`, `SleepTimerNotifier`, `SystemMessages`,
  `DownloadNotifier`, `PlaylistImportNotifier`, `CollectionSongs`, `KeptSongs`, `AppRestarter`,
  `LanguageSelector`. Values like the version or a raw resource id are constructor parameters, not
  `BuildConfig` or `R` of the app. Moving code across modules drops `internal`.
- A file in `:composeApp` and one in an app must not have the same name in the same package: both
  compile to one facade class (`EnumLabelsKt`), the APK keeps one of them and the other's
  functions fail at run time with `NoSuchMethodError`, which no build catches. Rename a file or
  give one `@file:JvmName("Shared…")` (`SharedEnumLabels`, `SharedLiveDetail` do). Check with a
  search for equal file names under both `src` folders after moving files.
- View models are platform agnostic: they live in `:composeApp` (`androidMain` for now, while they
  use Android types), unless only one platform uses it (then it stays in that app:
  `SongRecognitionViewModel`). `ViewModelModule` stays in `:android`. Screens and
  components stay per app.
- The platform modules (`:android`, `:tv`, `:desktop`) hold UI code only: screens, components,
  and the wiring that starts the app. Logic (sources, playback, repositories, view models, helpers)
  lives in `:composeApp`, in `commonMain` when it can be, else in the platform's source set there.
  The one exception is a feature that exists on that platform alone (Android Auto, picture in
  picture, the patreon flavor's sign in): its logic stays in that module. Don't put logic in an
  app because the platform type it needs is awkward to abstract; make an interface in
  `:composeApp` and bind it there, like the ones above.
- Keep modules independent: a module depends only on `:model` plus libraries unless it truly can't
  work without another. Don't add `project(":x")` to reach one or two types.
- Shared **vocabulary** (enums, ids, tiny data classes; no I/O, Android, Room, Koin or logic) that
  two or more separated modules need goes to `:model`. Its rules are in the header of
  `model/build.gradle.kts`.
- Shared **behavior** doesn't: the consumer module declares an interface and `:android` implements
  it
  and registers it in Koin (`bind` + `getAll`), like `ActiveUser`/`ProfileUserSync` or
  `YouTubeLyricsSource`.
- Enums are stored by name (Room and `enumCodec`): moving one between packages is safe, renaming a
  value is not.

## `:android` flavors

`platform` (`github` default, `foss`, `patreon`), one dimension. Unflavored `:android` task names
don't exist: use `installGithubDebug`, `testGithubDebugUnitTest`, etc. Tests run only on `github`
(see `testing.md`). The architectures are ABI splits, not flavors: a build running a `*Release`
task makes the universal APK plus one per ABI (`armv7`, `arm64`, `x86`, `x86_64`) from a single
compile and R8 run, in every platform; debug builds stay one universal APK. versionCode = catalog
`versionCode` × 10 + ABI digit (universal 0, armv7 1, arm64 2, x86 3, x86_64 4), set per APK, so
`BuildConfig.VERSION_CODE` is always the universal one's: read the installed APK's from
`PackageInfo` (`BuildConfig.ABIS` names the digits). `foss` must meet
F-Droid standards: no telemetry, no proprietary libraries (`verifyFoss…Dependencies` fails
`preBuild` on a banned group, extend `proprietaryGroups` in
the root `build.gradle.kts`, shared with `:tv`), no dependency blob in the APK. Don't add a library
there without
checking
its
license and what it phones home.

`foss` also leaves out non-free network services (F-Droid's NonFreeNet), strictly: one that only
fronts proprietary services counts (BetterLyrics, LyricsPlus: `:lyrics`' `nonFreeLyricsModule`,
which `:tv` leaves out too; YouTube Music's lyrics stay). `:discord` and `:shazam`
are `githubImplementation`/`patreonImplementation` only, and the app code using them sits in
`android/src/nonfree/`, a source dir of `github` and `patreon`. What `main` calls from there exists
in `android/src/foss/` too (same name, a stand-in); `main` checks `BuildConfig.NON_FREE_NET` for UI
that
says "Not available in FOSS build"; foss turns their settings off in each profile at start
(`NonFreeNetOff`), so they read as off. `android/src/foss/AndroidManifest.xml` removes what only
those
services need (the Discord callback, `RECORD_AUDIO`). A new non-free service follows the same
split. Any feature a build leaves out keeps its settings on screen there, dimmed and doing nothing,
with `status_not_available_in` (the platform, uppercase) as the summary, never hidden; its stored
values are written off at start and whenever they come back (after `Preferences.awaitProfile` for
a profile's, `Preferences.awaitLoaded` for `GlobalPreferences`). `github` and `patreon` update
themselves (`AppUpdater` in Koin; the shared download and install is `android/src/updater/`, a
source dir of both, each says where releases come from: GitHub's, or Kreate's API for patrons; the
install permissions and receiver are in each one's `AndroidManifest.xml`). `foss` doesn't, F-Droid
forbids it: it keeps `AUTO_UPDATE_MODE` at OFF with `AutoUpdateOff`. The Update channel setting is
the exception to dimming: only `patreon`'s releases have channels (`AppUpdater.installedChannel`),
and the other builds don't show it at all (maintainer). Every
platform ships the merged translations of `composeApp` (`composeResources/values-*` and
`androidMain/res/values-*`),
patreon's own texts' translations sit in `android/src/patreon/res/values-*`. APKs are
`android/build/outputs/apk/<platform>/<type>/kreate-<abi>.apk` (patreon), github's
`kreate-github-<abi>.apk`, foss's `kreate-foss-<abi>.apk`
(`<abi>` is `universal` or an architecture; every one is released).
