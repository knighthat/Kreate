# Vendored: InnerTubeX

- Upstream: https://github.com/MetrolistGroup/innertubex
- Version: `v0.14.0` (commit 8d6cfd71e7342a3b6741a382d9fc6edf92a1fdde)
- License: GPL-3.0 (see `LICENSE`)

## Local changes
- `build.gradle.kts` rewritten to use Kreate's version catalog, AGP 8.x (`androidLibrary {}`) and compileSdk from the catalog.
- Only Android and JVM (`desktop`) targets are built; iOS/native sources, the harness, publishing, dokka, ktlint and API-validator setup were removed.
- `androidHostTest` (needs `withHostTest`) is not built; `jvmCommonTest` is wired to `desktopTest` only.
- `src/` is otherwise unmodified.

## Updating
Export the new tag (`git archive <tag> src`), replace `src/`, drop `nativeMain`/`nativeTest`/`androidHostTest`, update the version above.
