# Changelog

Format follows [Keep a Changelog](https://keepachangelog.com/). Versions follow the roadmap.

## [1.1.1]

- Collection pages with folder tabs, date sections, sort, zoomable grid and selection actions.

## [1.1.0]

- Collections open as real pages and load from one shared scan. In-app audio player with queue, speed and morphing shape.

## [1.0.0]

- Text preview, double-tap image zoom, accent colors, new drawer, round orb, cards animate on touch.

## [0.6.0]

- Batch rename with preview. Particle orb, floating category cards, drawer fix.

## [0.5.0]

- Favorites, recent files, hidden file toggle, details. Swipe-away messages, storage orb, layered drawer.

## [0.4.0]

- Search, sort, filters, grid view, thumbnails, image, video and audio preview. New Home gauge and compact rows.

## [0.3.0]

- Trash with restore, undo for delete and move, pause, name-clash prompt, liquid progress and ember burst.

## [0.2.0] - 2026-12-24

File operations.

### Added
- Long-press selection, select all and a selection action bar
- Copy and move with a draggable carry stack or a Drop here button
- New folder and rename in place
- Share through Android, permanent delete with a held press
- Progress pill with cancel; media apps are told about changes
- Home place tiles with item counts, storage percentage, folder summaries
- Tests for every file operation

### Fixed
- Titles, file names and icons were invisible on the black theme

## [0.1.0] - 2026-12-24

First build: app shell and browsing. Read only; nothing on the phone is modified.

### Added
- Kotlin and Jetpack Compose project with `app` and `core` modules
- System, light and AMOLED black themes; adaptive and themed launcher icon
- Floating bottom bar (Home, Browse, Tools) that shrinks on scroll, with a stretching indicator
- Side drawer that tilts the screen back, follows a drag and lists storage and theme settings
- Storage access flow for Android 8 to the latest, with a denied state
- Folder listing with folders first and natural name order, breadcrumbs and memory card roots
- Folder unfold transition, tab transitions and predictive back on folder sheets
- Three shared motion springs, reduced motion support and a Deck launch animation
- Loading placeholders, empty and error states
- Open with another app
- Unit tests for the core module, `projectChecks` rules, CI and release workflows, Dependabot
