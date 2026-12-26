# Aveonix

**Manage, access and experience your files.** An Android file manager and multimedia app, built one small version at a time.

Current version: 1.51.0 · File operations

## What works today

- Browse internal storage and memory cards; folders unfold from the row you tap
- Long-press to lift and select; select all
- Copy and move: drag the carry stack onto a folder, or open one and press Drop here
- New folder and rename, typed in place
- Share files to other apps
- Delete with a held press (goes to the trash)
- Light, black (AMOLED) and system themes, reduce motion

**Safety:** nothing is ever overwritten; taken names get a number. A move removes the original only after the copy is complete. Keep Aveonix open during long copies.

Also: trash and undo, search, previews, and an audio player with playlists and an equalizer. See [ROADMAP.md](ROADMAP.md).

## Get it on your phone

1. Push this project to GitHub.
2. Open **Actions**, then the latest **CI** run.
3. Download **Aveonix-debug-apk**, unzip it and install the APK.

Each CI run signs with a new debug key, so uninstall the old debug build before installing a newer one.

## Build it yourself

Needs JDK 17 and the Android SDK (easiest through Android Studio). Details in [docs/SETUP.md](docs/SETUP.md).

```powershell
.\gradlew.bat projectChecks :core:test :app:lintDebug :app:assembleDebug
```

The APK appears in `app\build\outputs\apk\debug\`.

## Layout

| Path | Contents |
|---|---|
| `core/` | Plain Kotlin: listing, ordering, folder stack, formatting, tests |
| `app/` | Android app in Jetpack Compose |
| `docs/` | Product, architecture, setup, quality, hand-off |
| `.github/` | CI, release and dependency updates |

## Privacy

No internet permission, no analytics, no ads. A project check fails the build if a new permission appears without being allowed on purpose.

No licence has been chosen yet, so all rights are reserved by the author.
