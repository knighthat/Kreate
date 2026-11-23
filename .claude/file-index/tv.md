# :tv

KreateTV, the Android TV app (`me.knighthat.kreate3.tv`). Dark window and splash whatever the
system's mode, a TV is watched in the dark. Nothing but the theme is shown yet.

- `KreateApplication.kt` — starts Koin: the global `CoroutineScope`, `AppDirectories` and
  `preferencesModule`. Nothing else of the phone's module list yet.
- `KreateActivity.kt` — the only activity (leanback launcher). Shows `SplashScreen` from the first
  frame until `Preferences.awaitLoaded()`, then `KreateTheme` (theme mode and contrast from
  `Preferences`) around an empty `Surface`. No `core-splashscreen`: the system splash didn't show on
  the TV, and holding the first frame with it left a transparent window.
- `ui/screen/SplashScreen.kt` — logo (`ic_splash`), "KreateTV" and a progress bar fading in on
  `window_background`; takes its colors from resources, the theme isn't there yet.
- `res/` — `Theme.Kreate` (dark window background; `ic_splash` is `:composeApp`'s),
  `window_background` and a `splash_icon` override (light logo in any mode), the launcher banner is
  still to be made from
  `assets/tv_banner.svg` (320×180, black: "Kreate" in white and "TV" in pink `#F468B9` on one line,
  no logo; Outfit and Space Grotesk, both OFL, as outlines; the manifest points at
  `@drawable/banner`). The launcher icons are `:composeApp`'s.
