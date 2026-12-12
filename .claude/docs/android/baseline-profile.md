# Baseline profile

`:android:baselineProfile` (the phone) and `:tv:baselineProfile` (KreateTV) (`com.android.test`
modules, plugin `androidx.baselineprofile`) records which
classes and methods the app runs at start and while moving around the home screens; the result is
kept in `android/src/main/generated/baselineProfiles/baseline-prof.txt` (one profile for every
platform, `mergeIntoMain`; KreateTV's is `tv/src/main/generated/baselineProfiles/baseline-prof.txt`)
and every release build compiles it into the APK (`profileinstaller`
installs it at the first launch, also before Android 9). `automaticGenerationDuringBuild` is off:
a release build never needs a device.

## What it walks

`BaselineProfileGenerator`: cold start, each home tab scrolled once (Songs, Albums, Artists,
Playlists), Search and Settings opened and closed. It looks only, nothing is played, liked or
changed. It finds screens by their English text, one it can't find is left out. It needs an app
that is set up (wizard done), a profile of the wizard's screens is useless. The player, lyrics and
the queue aren't in it, they need a song playing.

KreateTV's `TvBaselineProfileGenerator` uses the remote's keys: down the rail (Discover to
Playlists) with the cursor moved into each page and back, Settings (up, along the bar, Center) with
each page of its list named but never entered, then Search left open (Back from it leaves the app).
It presses no card and toggles nothing. About 3.5 minutes, 36 000 rules.

## Making it again

Never `:android:generateBaselineProfile` or `connected…AndroidTest` on a device with data: they
uninstall the app and wipe its sign-ins (`testing.md`). Record by hand on an emulator, one bare
command per call:

1. `build.sh :android:assembleGithubNonMinifiedRelease` and
   `build.sh :android:baselineProfile:assembleNonMinifiedRelease`.
2.

`adb -s <serial> install -r android/build/outputs/apk/github/nonMinifiedRelease/kreate-github-universal.apk`
(debug-signed like the debug build, data is kept) and
`adb -s <serial> install -r android/baselineProfile/build/outputs/apk/nonMinifiedRelease/baselineProfile-nonMinifiedRelease.apk`.

3.

`adb -s <serial> shell am instrument -w -e class me.knighthat.kreate3.baselineprofile.BaselineProfileGenerator me.knighthat.kreate3.baselineprofile/androidx.test.runner.AndroidJUnitRunner`
(about 3 minutes: 4 cold starts, each syncs the signed-in sources again). Android 13 or newer,
or a rooted image.

4.

`adb -s <serial> pull /storage/emulated/0/Android/media/me.knighthat.kreate3.baselineprofile/BaselineProfileGenerator_generate-baseline-prof.txt`
(about 5 MB, 48 000 rules).

5. Sort it like the plugin does (by class, then by method, the flags `H`, `S`, `P` in front don't
   count) and save it over `baseline-prof.txt`.
6. Put the debug build back, `adb uninstall me.knighthat.kreate3.baselineprofile` and delete the
   output folder on the device.

KreateTV: the same with `:tv:assembleNonMinifiedRelease` (APK
`tv/build/outputs/apk/nonMinifiedRelease/kreate-androidtv-universal.apk`),
`:tv:baselineProfile:assembleNonMinifiedRelease` (APK
`tv/baselineProfile/build/outputs/apk/nonMinifiedRelease/baselineProfile-nonMinifiedRelease.apk`),
the class `me.knighthat.kreate3.baselineprofile.tv.TvBaselineProfileGenerator` on the runner
`me.knighthat.kreate3.baselineprofile.tv/androidx.test.runner.AndroidJUnitRunner`, and the output
folder `…/Android/media/me.knighthat.kreate3.baselineprofile.tv/`. Television_HD works started with
`-no-snapshot-load -no-snapshot-save -read-only`, which also drops what the run writes. A real TV
can be on adb: every command takes `-s <emulator serial>`.

Make it again after a big change to what runs at start (a new screen on the home tabs, a new
startup task); the rules of removed code are dropped by R8, so an old file only gets less useful.

## Measuring it

`StartupBenchmark` (in each producer module) starts the app cold 8 times with nothing compiled
ahead of time and 8 times with the profile compiled (`BaselineProfileMode.Require`), and reports
the time to the first frame. It runs on the `benchmarkRelease` variant, which carries the profile
(`:android:assembleGithubBenchmarkRelease` and `:android:baselineProfile:assembleBenchmarkRelease`,
for KreateTV `:tv:assembleBenchmarkRelease` and `:tv:baselineProfile:assembleBenchmarkRelease`),
installed like the recording's APKs from `…/outputs/apk/github/benchmarkRelease/`
(`…/apk/benchmarkRelease/`
for `:tv`) and the test APK `baselineProfile-benchmarkRelease.apk`, then:
`adb -s <serial> shell am instrument -w -e class me.knighthat.kreate3.baselineprofile.StartupBenchmark -e androidx.benchmark.suppressErrors EMULATOR me.knighthat.kreate3.baselineprofile/androidx.test.runner.AndroidJUnitRunner`
(KreateTV: package and class under `….baselineprofile.tv`). The library refuses an emulator
without `suppressErrors`; an emulator's times show the difference, not what a real device gives.
It keeps the app's data and uses the benchmark variant's debug signature, so a debug build is put
back afterwards.

Time to first frame, 2026-12-07, on emulators: Pixel_6a_GPlay median 418 ms without the profile (401
to 470), 333 ms with it (307 to 343), about 20% less. Television_HD median 283 ms without (248 to
293), 271 ms with (233 to 303), within the noise (standard deviation about 20 ms): KreateTV
shows its first frame early, so what the profile saves is in what runs after it; this test
doesn't measure that.

