# AveFiles COMPASS

The owner says "read COMPASS.md". Read this, then only the docs your task points to, then start.

Current version: 1.78.32-alpha

## You are here

- An offline Android file manager: Kotlin and Compose. `app/` is Android, `core/` is plain Kotlin with tests.
- 1.78.10-alpha and older: checked on phone (owner, 31 December 2026).
- 1.78.11-alpha: File Galaxy removed; Show Mode and Scan to PDF added (`ui/screens/ShowScan.kt`). Not built or tested.

- 1.78.21-alpha: see CHANGELOG. Still open from the owner's 1.78.20 list: in-app overlay sync, vault design, check names of any other created files. Not built or tested.

- 1.78.23-alpha: overlay handover (`VideoSession.show`/`hide`). Test both directions, paused, screen off and closing. Password ZIP already exists in the ZIP screen.

- 1.78.27-alpha: PdfBox removed; PDFs open as plain text; Images to PDF and Scan to PDF removed (Show Mode is in `ui/screens/ShowViewer.kt`). Not built or tested.

- 1.78.28-alpha: video editor and network state permission removed. Not built or tested.

- 1.78.29-alpha: Markdown viewer, lyrics font removed; vault info sheet, setup needs phone unlock; video stays awake. Not built or tested.
- 1.78.30-alpha: fixed the .29 compile error (vault delete animation). Not yet built.
- 1.78.31-alpha: CI split into six jobs (`.github/`), APK limit `APK_LIMIT_MB` (10). Not run yet.
- 1.78.32-alpha: CI summaries, size change, stricter permission check, "All passed" job, release tag check. Not run yet.

## Always read first

`docs/HANDOFF.md`: how to deliver, version and date rules, design rules, credits, translations.

## Then pick your heading

| If the task touches | Read | Look in (under `app/src/main/kotlin/app/avefiles/`) |
|---|---|---|
| Looks, layout, motion | `docs/PRODUCT.md` "Design rules" | `ui/theme/`, `ui/Parts.kt` |
| Any visible text | `docs/TRANSLATING.md` | `app/src/main/res/values*/` |
| Settings, backup | HANDOFF "Settings page" | `ui/screens/SettingsPage.kt`, `data/Options.kt`, `BackupRun.kt` |
| Music player, lists | | `Player.kt`, `ui/actions/PlayerDock.kt`, `ui/actions/CollectionPage.kt` |
| Video player, audio editor | | `ui/video/`, `ui/screens/AudioEditor.kt` |
| Permissions, libraries | HANDOFF "Permissions" and "Credits", `docs/THIRD_PARTY.md` | `AndroidManifest.xml`, `gradle/checks.gradle.kts` |
| Where code belongs | `docs/ARCHITECTURE.md` | |
| Testing | `docs/QUALITY.md`, newest checklist only | |
| Building, signing | `docs/SETUP.md` | |
| Play Store text | `docs/play.md` | |
| What is planned | `ROADMAP.md` | |

## Rocks (do not hit these)

- No internet permission. No cards, gradients or emoji icons. No accent colours.
- The version line in About secretly opens the changelog: keep it looking like plain text.
- Change only what was asked. Never invent a date or claim something was tested.
- Do not merge and re-sign split apps into one .apk without a yes.

## What the build checks (CI fails otherwise)

- New version: `versionName` and `versionCode` in `app/build.gradle.kts`, `## [version] - date` at the top of `CHANGELOG.md`, and the line `Current version: <version>` in **`README.md`, `ROADMAP.md` and `COMPASS.md`**.
- `CHANGELOG.md` copied exactly to `app/src/main/assets/changelog.md`.
- A new permission goes in the list in `gradle/checks.gradle.kts`; `INTERNET` stays removed.
- No Android imports in `core/`, no emoji or symbol icons, no unfinished-work markers, `spring(` only in `Motion.kt`, no signing keys.
- CI then runs `tools/check_translations.py`, `:core:test`, lint and the debug build. Read `gradle/checks.gradle.kts` before delivering.

## Waiting on the owner

- Show Mode (1.78.11): ask how they feel.
- Later: storage history, password ZIP from the three-dots menu, delete-rule confirmation.

## Before you leave

Rewrite "Current version" (here, in README.md and in ROADMAP.md) and "You are here", keep this file to one screen or two, then follow the delivery list in HANDOFF.
