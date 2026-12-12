---
paths:
  - "**/src/test/**"
  - "**/src/androidHostTest/**"
  - "**/src/androidTest/**"
---

# Tests

- The Kotlin Multiplatform modules (`:model`, `:database`, `:preferences`, `:provider`, `:lyrics`,
  `:shazam`, `:discord`, `:listenbrainz`, `:lastfm`, `:api`, `:composeApp`) keep their tests in
  `src/androidHostTest/`
  (JUnit on the JVM, run
  by `./gradlew :<module>:testAndroidHostTest`); no module has common tests yet, so the JVM
  target (`jvmTest`) has nothing to run. `:android` keeps `src/test/`.

- `:android` tests run only on the `github` variants:
  `./gradlew :android:testGithubDebugUnitTest`.
  A root `testDebugUnitTest` silently skips `:android`.
- To force tests to run again, name the real tasks with `--rerun` (e.g.
  `testGithubDebugUnitTest --rerun`). `./gradlew test --rerun` and `cleanTest test` report
  success in under a second without running anything. `--rerun` covers only the task right before
  it: with several, put it after each test task (`taskA --rerun taskB --rerun`), or the others stay
  UP-TO-DATE while the build reports OK.
- No tests containing IP addresses, usernames or passwords (proxy/server credentials). A fake host
  name with empty credentials is fine. Say what stays untested instead. Older tests with fake
  credentials (`OpenSubsonicProviderTest`, `PreferencesBackupTest`) predate this; leave them unless
  asked.
- Never run `connectedGithubDebugAndroidTest` (nor `generateBaselineProfile`) against a device with
  real data: it uninstalls the app and wipes its sign-ins. Use `am instrument`
  (`.claude/docs/android/emulator.md`).
- A fresh git worktree has no `local.properties`: copy it from the main checkout or Gradle fails
  with "SDK location not found".

## Pitfalls

- `asSnapshot()` (paging-testing) hangs forever on `PagingData.empty()`, which repositories emit
  with no active user. Test those cases another way.
- Database tests (`:database:testAndroidHostTest`) use `AndroidSQLiteDriver` under Robolectric
  (`BundledSQLiteDriver` has no host
  library). The bundled driver is only testable on a device.
- The `--add-exports=java.base/jdk.internal.access=ALL-UNNAMED` and
  `--add-opens=java.base/java.io=ALL-UNNAMED` jvmArgs in `testOptions` are required for
  Robolectric on JDK 21. Don't remove them.
- `fun x() = runBlocking { … }` whose last expression isn't `Unit` makes JUnit reject the whole
  class: end it with `Unit`.
- A ViewModel test using `Dispatchers.setMain` must not leave work on `Dispatchers.Default` (it
  resumes after `resetMain()` and fails the next test). Inject the background dispatcher (like
  `LiveDetailViewModel(background)`).
- App tests run on a plain `Application` without Koin: code reading `Preferences` takes the value
  through an `internal` constructor/parameter instead (`SongCaches(context, cacheSize, …)`).
- Media3 `SimpleCache` allows one instance per folder per process: `release()` both caches of
  `SongCaches` in `@After`. Get a Context with `RuntimeEnvironment.getApplication()`.
- A preferences DataStore keeps its file for the rest of the process (its own `Dispatchers.IO`
  scope is never cancelled), so opening the same file again in a test fails quietly: the engine
  reports a load failure and serves defaults. For "the next launch", copy the folder to a new temp
  directory and open it there, like `GlobalPreferenceStorageTest`.
- `ProfileUserSyncTest` timing out in `start()` is a regression (a real race was fixed), not a
  flake.
- Provider tests lack Robolectric (`Uri` is stubbed). YouTube cipher paths (innertubex's
  Kotlin-only QuackJS) need YouTube's player script, so they only run against the real service.
- Turbine (`flow.test { awaitItem() }`) is available in `:android` and `:composeApp` tests for what
  a flow
  emits in order (`SourceToggleTest`).
