# Aveonix Roadmap

Current version: 1.1.0

`[x]` built  ·  `[ ]` not started. A version is **confirmed** only after CI is green and the phone checklist in [docs/QUALITY.md](docs/QUALITY.md) passes.

| Version | Theme | Status |
|---|---|---|
| 0.1 | App shell and browsing | ✅ Done (runs on a phone; text visibility fixed in 0.2) |
| 0.2 | File operations | Runs on a phone; checklist not confirmed |
| 0.3 | Safety | Runs on a phone; storage-full handling open |
| 0.4 | Finding files | Runs on a phone |
| 0.5 | Quick access | Runs on a phone |
| 0.6 | Power browsing | Runs on a phone; folder sheets and OTG open |
| 1.0 | First release | Runs on a phone; multi-device testing open |
| 1.1 | Audio | Partly built, not compiled; background notification, playlists, equalizer open |
| 0.6 to 3.2 | Later features to smart tools | Planned |

## Version 0.1 App shell and browsing ✅

- [x] Create the project with Kotlin and Compose.
- [x] Add light and AMOLED themes, bottom navigation and side drawer.
- [x] Ask for storage access.
- [x] List folders and files, and open folders.
- [x] Folder unfold and tab transitions.
- [x] Three shared motion springs.
- [x] First launch, permission, empty, loading and error states.

Delivered beyond the plan in 0.1:

- [x] Folder sheet follows the Android back gesture and can be cancelled halfway
- [x] Breadcrumbs, natural name order, memory card roots
- [x] Open a file with another app until previews arrive
- [x] Reduce motion switch and saved theme choice
- [x] Unit tests, project rules, GitHub Actions for checks and releases

## Version 0.2 File operations

- [x] Create folders and rename.
- [x] Delete with confirmation.
- [x] Copy and move.
- [x] Multi-select and share.
- [x] Long-press lift, Carry and rename transitions.

Also delivered in 0.2:

- [x] Fix: titles, names and icons were black on black
- [x] Draggable carry stack, hold-to-delete, progress with cancel
- [x] Home tiles with item counts, folder summaries, New folder button

## Version 0.3 Safety

- [x] Trash bin with restore.
- [x] Undo.
- [x] Transfer progress and pause.
- [x] Name-clash prompts.
- [x] Delete, undo and progress animations.
- [ ] Storage-full handling.

## Version 0.4 Finding files

- [x] Search by name.
- [x] Sort and filter.
- [x] Grid and list layouts.
- [x] File-type recognition and thumbnails.
- [x] Search, sort and layout transitions.

## Version 0.5 Quick access

- [x] Favorites.
- [x] Recent files.
- [x] Hidden file toggle.
- [x] File properties and metadata.

## Version 0.6 Power browsing

- [ ] Deck sheets for open folders, with two panes on wide screens.
- [ ] USB OTG drives.
- [x] Batch rename with preview.

## Version 1.0 First release

- [x] Image preview.
- [x] Text preview.
- [ ] Accent colors and polish.
- [ ] Test on several devices and release.
- [ ] Image and text preview transitions; performance check.

## Version 1.1 Audio

- [x] Basic playback.
- [ ] Background playback and notification.
- [ ] Queues, playlists and history.
- [ ] Equalizer, amplification, speed and sleep timer.
- [x] Morphing audio player.

## Version 1.2 Video

- [ ] Basic playback with resume.
- [ ] Gestures and orientation.
- [ ] Subtitles and audio tracks.
- [ ] Display modes and zoom.
- [ ] Picture-in-Picture.
- [ ] Video shrink-to-window transition.

## Version 1.3 Image viewer

- [ ] Zoom, pan and rotate.
- [ ] Fit, fill and crop modes.
- [ ] Slideshow and animated images.
- [ ] Image metadata.

## Version 1.4 Everyday extras

- [ ] Home screen shortcuts.
- [ ] Widgets.
- [ ] Settings and playlist backup.

## Version 2.0 Documents and archives

- [ ] PDF preview.
- [ ] Markdown, JSON, XML, CSV and HTML previews.
- [ ] Browse archives.
- [ ] Compress and extract.

## Version 2.1 Storage care

- [ ] Storage analysis dashboard.
- [ ] Duplicate detection.
- [ ] Cleanup assistant.
- [ ] Hashing and integrity checks.

## Version 2.2 Security and apps

- [ ] App lock.
- [ ] Hidden vault.
- [ ] APK and app manager.

## Version 2.3 Organisation

- [ ] Tags.
- [ ] Saved searches.

## Version 3.0 Network

- [ ] SMB.
- [ ] FTP.
- [ ] SFTP.

## Version 3.1 Cloud

- [ ] Google Drive.
- [ ] Dropbox.
- [ ] OneDrive.

## Version 3.2 Smart tools

- [ ] Folder rules.
- [ ] Search inside files.

## Later

- [ ] Device-to-device transfer and synchronization.
- [ ] Desktop application.
- [ ] Editors, media conversion, downloads and more encryption.

The order may change as the project progresses.
