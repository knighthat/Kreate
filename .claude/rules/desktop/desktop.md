---
paths:
  - "desktop/**"
  - "**/src/jvmMain/**"
---

# Desktop (JVM)

- `:desktop` is a JVM app with no source files yet. It depends on `:composeApp` and, like the other
  apps, holds UI and start-up wiring only (`modules.md`).
- `networkModule(debug)`'s desktop `actual` (`:composeApp` `jvmMain`) uses the CIO engine: request
  log, the app proxy read at start, plain HTTP proxies only (SOCKS and proxies with a sign in block
  requests).
- `:provider`'s OkHttp files and `Platform.android.kt`/`Platform.jvm.kt` actuals are the same in
  `jvmMain` and
  `androidMain`: change both.
- No module has `jvmTest` sources, so the desktop target is only checked by compiling it
  (`testing.md`).
