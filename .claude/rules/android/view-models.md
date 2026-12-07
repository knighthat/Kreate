---
paths:
  - "android/src/main/kotlin/**/ui/**"
  - "composeApp/src/*/kotlin/**/ui/screen/**"
---

# View models and screen messages

- `Notifier` drops a message without a channel while no screen listens (one with a channel goes
  to the system instead), and `ShowMessages` starts listening a moment after the screen starts.
  Code that posts as the app opens (a failure found at startup) or right after another activity
  closes (a file picker's result) calls `notifier.awaitScreen()` first, like
  `ShowPreferenceFailures`, `rememberPlaylistExport` and `HomePlaylistsViewModel.importFile`.
- A view model's `Context` and how it reads strings: `strings.md` ("In code").
