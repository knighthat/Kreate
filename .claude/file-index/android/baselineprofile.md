# File index: baselineprofile

`:android:baselineProfile` and `:tv:baselineProfile`, Android test modules (`com.android.test`,
plugin `androidx.baselineprofile`)
that record the baseline profiles of `:android` and `:tv` on a device. How to run it:
`.claude/docs/android/baseline-profile.md`.

- `android/baselineProfile/build.gradle.kts` — targets `:android`, `minSdk` 28, github's flavor for
  every platform (`missingDimensionStrategy`), uses a connected device.
-

`android/baselineProfile/src/main/kotlin/me/knighthat/kreate3/baselineprofile/BaselineProfileGenerator.kt` —
the
recorded journey: cold start, the four home tabs, Search and Settings; looks only.

-

`android/baselineProfile/src/main/kotlin/me/knighthat/kreate3/baselineprofile/StartupBenchmark.kt` —
cold
start time without and with the profile (`tv/baselineProfile/…/tv/StartupBenchmark.kt` for `:tv`).

- `tv/baselineProfile/` — the same for `:tv`: `build.gradle.kts` (targets `:tv`, no flavors) and
  `src/main/kotlin/me/knighthat/kreate3/baselineprofile/tv/TvBaselineProfileGenerator.kt`, the
  remote's keys: rail, Settings pages, Search; looks only. Its profile is
  `tv/src/main/generated/baselineProfiles/baseline-prof.txt`.
- The profile itself is `android/src/main/generated/baselineProfiles/baseline-prof.txt`, in
  `:android`.
