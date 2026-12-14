# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

Android app (Kotlin, Jetpack Compose, Material 3), built with the Gradle wrapper. Dependencies come from the version catalog at `gradle/libs.versions.toml` (`libs.*` aliases); repositories are declared only in `settings.gradle.kts` (`FAIL_ON_PROJECT_REPOS`), so don't add them to module build files.

- Build debug APK: `./gradlew assembleGithubDebug` (flavor: `platform`; release builds add ABI
  splits)
- Unit tests: `./gradlew test` (JVM, `android/src/test`), the Kotlin Multiplatform modules' tests
  (`src/androidHostTest`) with `./gradlew :<module>:testAndroidHostTest`
- Single unit test:
  `./gradlew :android:testGithubDebugUnitTest --tests "me.knighthat.kreate3.ExampleUnitTest"`
- Instrumented tests (needs device/emulator): `./gradlew connectedGithubDebugAndroidTest`;
  it uninstalls the app and wipes its data, read `.claude/rules/common/testing.md` before running it
- Lint: `./gradlew lint`

## Notes

- Package/namespace is `me.knighthat.kreate3`; minSdk 24, compileSdk 37.1
  (`release(37) { minorApiLevel = 1 }`), targetSdk 37, Java 21
  source/target.
- Release builds are minified and resource-shrunk by R8; obfuscation is off
  (`proguard-dontobfuscate.pro`) in every flavor but `patreon`.
- Enum values use SCREAMING_SNAKE_CASE (`NORMAL`, `AUTOMATIC_DYNAMIC`), not PascalCase.
- In a class or object, declare properties before functions.
- Time spans are `kotlin.time.Duration` (`delay(800.milliseconds)`, never `delay(800)`), in
  `withTimeout`, `debounce` and constants (a `val`, without `_MS`/`_MILLIS`) too. A `Long` or
  `Int` time is converted at the call; only APIs that take nothing else (`Handler`, Compose
  pointer and animation scopes, Java) get a number, and a constant that only feeds an
  animation may stay one.
- An `if` with an `else` puts each branch body on its own line, indented under its `if`/`else`
  (`else if` too); only a one-line `if (a) b else c` stays on one line, never `if (a) b` with
  `else c` on the next line (expression `if`s too). When any branch body spans
  more than one line, every branch gets braces (`} else {`).
- Work that must outlive a screen runs on the global `CoroutineScope` (Koin singleton,
  `SupervisorJob` + `Dispatchers.Default`); in UI code use `rememberCoroutineScope()` /
  `viewModelScope` instead.
- Keep the main thread free: suspend functions of providers are main-safe (they read and parse
  answers off the caller's thread); work a screen starts does its mapping and list building in
  `withContext(Dispatchers.Default)` (a custom `PagingSource.load` too, Paging calls it on the
  collector's thread); long CPU work in the background runs on threads at
  `THREAD_PRIORITY_BACKGROUND`.
- Android version checks use `IS_ANDROID_<n>_AND_UP` from `utils/AndroidVersion.kt` in `:composeApp`
  (`!` for
  below), not `Build.VERSION.SDK_INT`; add a missing version there.
- Rules load from `.claude/rules/` by the paths they cover; `.claude/rule-index.md` lists which
  rule or doc covers a topic (folders: `common`, `android`, `phone`, `tv`, `desktop`). Check it
  before work no loaded rule covers (builds, planning, a new area), and read only the rule or doc it
  names. Read `.claude/docs/` when a rule points there.

## License

The project is GPL-3.0-or-later (`LICENSE`). The copyright notice lives in `.idea/copyright/GPL3.xml` (the Android Studio copyright profile, applied automatically to new files). Start every new source file (`.kt`, `.kts`) with that notice as a `/* ... */` block comment above the `package` line, with `$today.year` replaced by the current year.
