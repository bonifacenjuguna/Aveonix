# Hand-off rules

One roadmap version at a time. Each must work on its own.

A follow-up that refines the last release raises the last number (1.76.0 to 1.76.1), as the owner expects.

Every delivery includes:

1. Full project zip (and a patch zip from 0.2-beta on).
2. Commit subject, commit description and tag, each in its own separate text block, plain text only, never as git or PowerShell commands.
3. ROADMAP.md ticked, CHANGELOG.md updated, "Current version" in README.md, ROADMAP.md and COMPASS.md, version raised (ending in -beta unless the owner names another suffix) in `app/build.gradle.kts` (`versionName` and `versionCode`).
4. COMPASS.md (project root) updated: it is the one file the owner points a new chat to.
5. An honest note of what was tested and what was not.

## Dates (exact days, never "today" or "5 days ago")

- Work started on **Thursday 24 December 2026** (first commit).
- Releases by day: 24 Dec 0.1.0 to 1.25.0; 25 Dec 1.26.0 to 1.41.0; 26 Dec 1.48.0 to 1.54.6; 27 Dec 1.55.0 to 1.63.3; 28 Dec 1.64.0 to 1.74.0; **Tuesday 29 December 2026** 1.75.0 to 1.75.19; 30 Dec 1.75.20 to 1.76.6, then 1.75.23 and 1.75.24 (1.75.24 joins both; versionCode 159), then 1.75.25 (versionCode 160). **Wednesday 30 December 2026** 1.77.4-alpha (versionCode 165) and 1.77.5-alpha (versionCode 166), 1.77.6-alpha (versionCode 167). **Thursday 31 December 2026** 1.78.0-alpha (versionCode 168), 1.78.1-alpha (versionCode 169), 1.78.2-alpha (versionCode 170), 1.78.3-alpha (versionCode 171), 1.78.4-alpha (versionCode 172), 1.78.5-alpha (versionCode 173), 1.78.6-alpha (versionCode 174), 1.78.7-alpha (versionCode 175), 1.78.8-alpha (versionCode 176), 1.78.9-alpha (versionCode 177), 1.78.10-alpha (versionCode 178). **Saturday 2 January 2027** 1.78.27-alpha (versionCode 195), 1.78.28-alpha (versionCode 196), 1.78.29-alpha (versionCode 197), 1.78.30-alpha (versionCode 198), 1.78.31-alpha (versionCode 199), 1.78.32-alpha (versionCode 200).
- The owner gave the start day and asked for the releases to be spread over these days, so days not already logged are an agreed split, not Git history.
- Every new release heading in CHANGELOG.md is `## [version] - YYYY-MM-DD` with the real day. If unsure of the day, ask.

## The secret version line (never lose this)

- The "Version ..." line in About opens the offline changelog. It is deliberately hidden.
- It must look like ordinary version text: no button, pill, border, icon, arrow, colour or ripple.
- In the changelog only the newest release starts open. Closed rows show only the version, with no expand arrow; the day stands once in the left margin and stays while scrolling.
- The owner rejected timeline dots and a per-day chart: never bring them back. Keep the app's scroll handle (`fastScroll`).
- The owner approved this margin-date look. Open notes use the full width under the version; the search button opens a pill with fuzzy search (`core/Fuzzy.kt`).
- The app reads `app/src/main/assets/changelog.md`, an exact copy of CHANGELOG.md. Copy it after every change (`projectChecks` fails if they differ).

## Testing marks

- "Checked on phone." under a release shows "Tested on a phone" in the app. The owner confirmed everything up to 1.75.22-alpha on 30 December 2026, and everything up to 1.78.8-alpha on 31 December 2026.
- A new release says "Not yet built or tested." until the owner confirms it.

## Design rules (always)

- No cards (Home's existing cards are the only exception), no gradients, no emoji as icons.
- Change only the pages that were asked for.
- The full list is in docs/PRODUCT.md, "Design rules".

## Settings page

- Opened from the drawer (`ui/screens/SettingsPage.kt`). New choices live in `data/Options.kt`.
- One page that goes deep (owner): large groups open as pages, small ones as docked windows. Add a new setting to a group and to `index` for search; do not lengthen the front page.
- The owner asked for new settings only: do not move items from the drawer or other pages into it unless asked.

- Accent colours were removed by the owner: do not bring them back.
- AMOLED Black is a switch in Look and feel. The drawer shows only Light and Dark.

- The front page of Settings shows only an icon and a name on each row, with no line under it (owner).

## Permissions

- No internet permission. A library can add it by itself, so the manifest removes it (`tools:node="remove"`) and `projectChecks` requires that line. After a library update, check the built APK's permissions.

## Credits (always)

Anything from outside that ships in the app (library, including what a library brings with it, font, icon, sound, image, data or copied code) is credited in the same change:

1. A line in `ui/screens/Licenses.kt`, in its category, or a new category if none fits.
2. Its licence text in `app/src/main/assets/licenses/`.
3. A note in `docs/THIRD_PARTY.md`.

## Translation rule (applies to every change)

Any new or changed UI, tool, message or feature must add its text to `values/strings.xml` and to **every** full translation in the same change. Never type visible text into Kotlin. Run `python3 tools/check_translations.py` before finishing. See `docs/TRANSLATING.md`.
