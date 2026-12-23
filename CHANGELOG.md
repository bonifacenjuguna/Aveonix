# Changelog

Format follows [Keep a Changelog](https://keepachangelog.com/). Versions follow the roadmap.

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
