# Aveonix Roadmap

Current version: 0.1.0

`[x]` built  ·  `[ ]` not started. A version is **confirmed** only after CI is green and the phone checklist in [docs/QUALITY.md](docs/QUALITY.md) passes.

| Version | Theme | Status |
|---|---|---|
| 0.1 | App shell and browsing | Built, waiting for first CI build and phone check |
| 0.2 | File operations | **Next** |
| 0.3 to 3.2 | Safety to smart tools | Planned |

## Version 0.1 App shell and browsing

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

- [ ] Create folders and rename.
- [ ] Delete with confirmation.
- [ ] Copy and move.
- [ ] Multi-select and share.
- [ ] Long-press lift, Carry and rename transitions.

## Version 0.3 Safety

- [ ] Trash bin with restore.
- [ ] Undo.
- [ ] Transfer progress and pause.
- [ ] Name-clash prompts.
- [ ] Delete, undo and progress animations.
- [ ] Storage-full handling.

## Version 0.4 Finding files

- [ ] Search by name.
- [ ] Sort and filter.
- [ ] Grid and list layouts.
- [ ] File-type recognition and thumbnails.
- [ ] Search, sort and layout transitions.

## Version 0.5 Quick access

- [ ] Favorites.
- [ ] Recent files.
- [ ] Hidden file toggle.
- [ ] File properties and metadata.

## Version 0.6 Power browsing

- [ ] Deck sheets for open folders, with two panes on wide screens.
- [ ] USB OTG drives.
- [ ] Batch rename with preview.

## Version 1.0 First release

- [ ] Image preview.
- [ ] Text preview.
- [ ] Accent colors and polish.
- [ ] Test on several devices and release.
- [ ] Image and text preview transitions; performance check.

## Version 1.1 Audio

- [ ] Basic playback.
- [ ] Background playback and notification.
- [ ] Queues, playlists and history.
- [ ] Equalizer, amplification, speed and sleep timer.
- [ ] Morphing audio player.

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
