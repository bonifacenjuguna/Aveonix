# Aveonix

**Manage, access and experience your files.** An Android file manager and multimedia app, built one small version at a time.

Current version: 0.1.0 · App shell and browsing

## What works today

- Browse internal storage and memory cards
- Folders unfold from the row you tap and fold back into it
- The back gesture moves the folder sheet with your finger and can be cancelled
- Light, black (AMOLED) and system themes
- Floating bar that shrinks while you scroll, and a tilting side drawer
- First launch, permission, empty, loading and error states
- Open any file with another app on the phone

Not yet: copy, move, rename, delete, search and previews. See [ROADMAP.md](ROADMAP.md). Version 0.1 never changes your files.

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
