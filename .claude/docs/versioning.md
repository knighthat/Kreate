# Versioning and releases

One run of `.claude/scripts/bump.sh` is one release. The maintainer commits and tags.

## Which part to bump

The highest qualifying change wins; the parts below it reset to 0 (`3.0.4` + a feature = `3.1.0`).

| Change                                                                                                       | Bump  |
|--------------------------------------------------------------------------------------------------------------|-------|
| Bug fix, dependency bump with no user impact                                                                 | patch |
| Feature added, removed or changed (it does B now instead of A; a setting's default flipped)                  | minor |
| Dependency bump that changes something the app uses and users notice: count it as a changed feature          | minor |
| Support dropped (minSdk, a platform, an ABI)                                                                 | minor |
| Part of the app replaced by a new code base or service, and the old setup can't carry over (old DB unusable) | major |

- The test is what the user has to do, not how much code changed. Moving a screen to a new library
  with the same behavior is not a major (not even a bump on its own).
- A new service the user can switch to with little effort is a minor (changed feature).
- Once the app is in production, a schema change needs a DB version bump (see `rules/database.md`);
  the app version follows the user-visible change, and a schema change alone is not in the
  changelog.
- Translations ship with every release and are never in the changelog. Refactors and other changes
  that don't touch the front end aren't either.
- A release only for refactors or translations doesn't need cutting; if one rides along, patch.

## Changelog

`android/changelogs.yml` (not in git) holds the notes of the release being cut, covering every change
since the last stable release (betas between them don't start a new range), English only, never
translated: lists `adds`, `removes`, `changes`, `fixes`. An item only some platform flavors have
starts with
their names in brackets (`- "[github, patreon] Discord status"`, `- "[patreon] Weekly cloud
backup"`); an untagged item goes to every flavor, and the script refuses a name that isn't a
flavor. Describe the feature
change, not the library that changed. Entries are short phrases without a trailing period and
never start with Added/Removed/Changed/Fixed: the list name already says it. Write it before running
the script, which deletes it once the notes are written (not on `--dry-run`); it's never committed,
the release's notes live in the files made from it.

`.claude/scripts/changelog.sh [<from-ref>] [--write] [--max N]` drafts it with the local Ollama
model, one commit at a time, from the last stable tag. It keeps only what users directly see or
tap, lists the most important first, caps adds/removes/changes together at N (default 20) and never
drops a fix. It prints the draft (`--write` replaces the file). A
small model misjudges and can't see that a later commit fixes or reworks an earlier one of the same
release: read the draft and merge such lines by hand.

The script checks it against the bump from the last stable tag (any adds/removes/changes needs at
least a minor; a major is never inferred; no check before the first stable tag), writes each
flavor's notes to `android/src/<flavor>/res/raw/changelog.json` (the app
shows them when the version row in About is tapped, titled with the release's version; betas keep
the last stable's) and the shortened `foss` notes for the stores to
`fastlane/metadata/android/en-US/changelogs/<versionCode × 10>.txt` (500 bytes at most, labels
Added/Removed/Changed/Fixed). Stores get the universal APK, whose code is `versionCode × 10`. Each
release page shows its own flavor's notes: the GitHub release `github`'s (`release.yml`), the
GitLab (Patreon) release `patreon`'s (`.gitlab/ci/release.yml`; a beta's is the tag's annotation).

## Betas

`X.Y.Z-beta.N`, mainly for the `patreon` build. No changelog; the script prints the commit subjects
since the last stable tag. `versionCode` goes up unless `--keep-code` is given (installing over the
same code works). `bump.sh beta` raises N.

## Platforms

GitHub and Patreon ship the universal APK and the four ABI APKs; the `foss` flavor (F-Droid and
other
stores) ships the universal one only.

## Steps

1. Draft `changelogs.yml` with `changelog.sh`, then edit it (stable only).
2. `./gradlew test lint`, a release build on an emulator.
3. `.claude/scripts/bump.sh <minor|patch|major|beta|X.Y.Z> [--dry-run]`.
4. Commit `bump version to X.Y.Z` (with the new fastlane file and the flavors' `changelog.json`),
   tag `vX.Y.Z`.
