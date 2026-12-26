# Aveonix — Product Overview & Feature Roadmap

1. WHAT Aveonix IS

Aveonix is an advanced Android file management application designed to provide much more than conventional file browsing.

It combines comprehensive file management, multimedia playback, file previews and integrated productivity tools into one application.

The application will initially focus on Android, with desktop expansion planned for the future.

Aveonix will be developed as a long-term project. Its capabilities will grow progressively, introducing advanced features without compromising stability, performance or usability.

Core philosophy: One application for managing, accessing, viewing and experiencing files.

## 2. Core Application Capabilities

### File Management

- Internal and external storage browsing.
- Folder and file management.
- Copy, move, rename and delete.
- Multi-file selection and operations.
- Advanced file search.
- Sorting and filtering.
- Favorites and recent files.
- Hidden file visibility.
- Storage usage analysis.
- File properties and metadata.
- File-type recognition.
- Trash bin with restore and undo.
- Safe transfers: progress, pause and name-clash prompts.
- Deck sheets for open folders, with two panes on wide screens.
- USB (OTG) drive support.
- Batch rename: numbering, dates, find and replace, with preview.
- Tags and saved searches.
- Search inside text files, documents and PDFs.
- Folder rules, such as auto-sorting Downloads by type.

### Extensive Format Compatibility

Support for a broad range of formats, particularly multimedia.

### Audio

- MP3
- WAV
- FLAC
- AAC
- M4A
- OGG
- OPUS
- WMA
- AIFF
- AMR
- MIDI
- Other supported audio formats.

### Video

- MP4
- MKV
- WebM
- MOV
- AVI
- 3GP
- FLV
- MPEG
- TS
- M4V
- Other supported video formats.

### Images

- JPEG / JPG
- PNG
- WebP
- GIF
- BMP
- HEIC / HEIF
- TIFF
- SVG
- AVIF
- ICO
- Other supported image formats.

### Documents and text

- PDF
- TXT
- RTF
- HTML
- XML
- JSON
- CSV
- Markdown
- Other previewable document formats.

### Archives

- ZIP
- RAR
- 7Z
- TAR
- GZ
- BZ2
- XZ
- Other supported archive formats.

Actual compatibility will depend on available decoders, libraries, codecs and format specifications. A recognized extension does not automatically guarantee that every file using that extension can be fully played or rendered.

## 3. Advanced Multimedia System

### Audio Player

- Background audio playback.
- Playback continues with the screen off.
- Persistent media notification.
- Lock-screen playback controls.
- Playlist management.
- Playback queues.
- Playback history.
- Album artwork and metadata.
- Audio equalizer.
- Bass and audio enhancements.
- Playback speed control.
- Volume amplification beyond Android's normal media-volume level.
- Bluetooth and headset integration.
- Gapless playback where supported.
- Sleep timer.
- Media-session integration.
- Playback controls through compatible headset and Bluetooth devices.

### Video Player

- Full-screen playback.
- Background playback where appropriate.
- Picture-in-Picture (PiP) floating video window.
- Resizable floating player.
- Playback speed adjustment.
- Subtitle support.
- Multiple audio-track selection.
- Playback history.
- Resume previous playback position.
- Gesture-based controls.
- Brightness and volume gestures.
- Video rotation.
- Orientation locking.
- Return from floating playback to the full player.

### Advanced Video Display Controls

- Original aspect ratio.
- Fit to screen.
- Fill screen.
- Crop video.
- Stretch video.
- Zoom video.
- Custom scaling.
- Horizontal and vertical positioning.
- Pinch-to-zoom.
- Double-tap zoom.
- Custom display positioning.
- Reset display settings.

These controls are particularly useful for videos with unusual dimensions or low resolutions.

Upscaling a low-resolution video makes it larger but does not automatically restore detail or create genuine higher resolution. Optional enhancement technologies may be investigated in the future.

### Image Viewer

- Full-screen image viewing.
- Zoom and pan.
- Image rotation.
- Slideshow.
- Animated GIF support.
- Image metadata.
- Image format compatibility.
- Fit, fill and crop viewing modes.

## 4. File Preview System

- PDF preview.
- Text-file preview.
- Markdown preview.
- JSON formatting and viewing.
- XML viewing.
- CSV preview.
- HTML preview.
- Archive content browsing.
- File metadata inspection.

The initial scope focuses on viewing and previewing rather than editing.

## 5. Integrated File Utilities

- File compression and extraction.
- File hashing.
- File integrity verification.
- Duplicate file detection.
- File categorization.
- Storage analysis.
- Batch file operations.
- File sharing through Android's sharing system.
- App lock and hidden vault.
- APK and app manager.
- Cleanup assistant for large, old and duplicate files, with review before deleting.
- Home screen shortcuts and widgets.
- Backup of settings and playlists.

## 5A. Network And Cloud Access

- Network storage: SMB, FTP and SFTP.
- Cloud drives: Google Drive, Dropbox and OneDrive.

## 6. User Interface and Experience

Design direction: Gallery (your files are the design) plus Deck (layered sheets with depth and motion). Files are objects you can touch.

### Design rules

- Nothing appears or disappears without showing where it came from or went.
- Motion follows the finger and can be stopped or reversed halfway.
- Content brings the colour: the interface tints itself from artwork, photos and video.
- Controls float and get out of the way.
- Big moments for opening and moving; instant response for scrolling.
- Real thumbnails first.
- **No cards.** No boxed, tinted or rounded blocks around rows or sections; use flat rows, spacing and thin dividers. The only exception is the existing Home page cards.
- **No gradients.**
- **No emoji as icons.** Use the app's own vector glyphs.
- Do not redesign a page that was not asked for.
- Browse sorts but never splits the list into headed groups.
- In any list that mixes folders and files, folders come first.
- A tick that confirms has no word under it.

### Layout

- **Bottom navigation:** a floating bar with Home, Browse and Tools. It shrinks while scrolling and returns on scroll up.
- **Side drawer:** storage locations, favorites, trash and settings, opened by the menu button. The current screen tilts back as a sheet while it opens.
- **Floating controls:** selection actions, search, player and file actions sit above the content, within thumb reach.
- **Home:** large edge-to-edge previews of recent media, then favorites and storage.
- **Browse:** open folders are Deck sheets. Media folders use a gallery layout; document folders use slim rows.
- **Themes:** AMOLED black and light, with custom accent colors.

### Transitions

| Where | Transition |
|---|---|
| App launch | The top sheet of the Deck rises and the others settle behind it |
| Bottom tabs | Content slides in the tab's direction; the indicator stretches, then snaps |
| Drawer | Screen scales and tilts back; drawer items follow one after another |
| Open folder | Folder unfolds from the tapped spot and folds back on return |
| Switch folders | Swipe the front sheet to send it to the back |
| Fan view | Pinch to spread all open sheets in 3D; tap one to bring it forward |
| Grid and list | Each thumbnail travels to its new position |
| Sort and filter | Items glide to new places; filtered items shrink away |
| Search | The floating button stretches into the search field; results update in place |
| Long-press | File lifts and the action bar rises |
| Carry | Selected files stack under the thumb; drop targets lift |
| Copy and move | A floating ring shows progress and expands into transfer details |
| Delete and undo | Files crumble into the trash and reassemble on undo |
| Rename | The name becomes editable where it is |

### Preview transitions

| Preview | Transition |
|---|---|
| Image | Thumbnail grows to full screen; drag down to send it back |
| Image to image | Neighbour slides in with slight depth |
| Video | Thumbnail becomes the player; swipe down shrinks it to a floating window |
| Audio | Tile grows into the mini player, then the full player, with artwork as one object |
| PDF and documents | Page lifts off the file and opens flat; pages scroll continuously |
| Text, Markdown, JSON | Row expands into the reading view |
| Archive | Archive opens like a folder, its contents fanning out |
| File details | A sheet slides up while the preview stays visible above it |

### Shared motion settings

Every transition uses one of three springs. Starting values for Compose, to be tuned on a real phone.

| Spring | Used for | Damping ratio | Stiffness |
|---|---|---|---|
| Quick | Taps and selection | 1.0 | 1400 |
| Smooth | Opening and previews | 0.9 | 500 |
| Playful | Carry, drop and restore | 0.65 | 350 |

### Awkward moments

| Moment | Behaviour |
|---|---|
| First launch | A short line says why file access is needed, with one button to grant it |
| Access granted | The Deck assembles itself |
| Access denied | Explain what cannot be shown and offer to try again |
| Empty folder | The sheet stays, with actions to create a folder or move files here |
| Loading | Placeholders in the final layout, replaced in place by real content |
| Error | Say what failed and what to do; the file stays where it was |
| Storage full | Stop the transfer safely, show the space needed and offer cleanup |

### Smoothness and access

- Target the screen's full refresh rate; test on a low-end phone.
- Every heavy effect has a simpler fallback.
- Respect the system's reduced-motion setting with short fades.
- Every gesture also has a button or menu action.
- Keep the Deck swipe clear of Android's back gesture.
- Build with Jetpack Compose shared element transitions, spring animations and, on Android 13 and later, AGSL shaders.

## 7. Future Expansion

These capabilities are deliberately outside the initial implementation scope and can be introduced progressively.

- Advanced file editors.
- Audio and video editing.
- Media conversion.
- File encryption and decryption.
- Advanced download management.
- Local device-to-device connectivity.
- High-speed wireless file transfers.
- Folder synchronization.
- Device discovery and pairing.
- Cross-device file management.
- Desktop application integration.

Future local connectivity and transfer capabilities may include:

- Discovering nearby devices running the application.
- Same-Wi-Fi device discovery.
- Manual pairing using a QR code, PIN or address.
- Remembering trusted devices.
- Secure encrypted communication.
- Phone-to-desktop, desktop-to-phone, desktop-to-desktop and phone-to-phone transfers.
- Multiple simultaneous transfers.
- Folder transfers.
- Transfer queues.
- Pause and resume.
- Transfer progress and speed indicators.
- One-way and two-way folder synchronization.
- Automatic synchronization when devices connect.
- Selective synchronization.
- Conflict detection and resolution.

The long-term direction is to support local transfers without requiring cloud servers or an internet connection, using suitable local networking transports.

## 8. Development Roadmap

Build one small step at a time. Each version should work on its own before the next begins. Performance, reliability and accessibility are checked in every version.

### Version 0.1 App shell and browsing

1. Create the project with Kotlin and Compose.
2. Add light and AMOLED themes, bottom navigation and side drawer.
3. Ask for storage access.
4. List folders and files, and open folders.
5. Folder unfold and tab transitions.
6. Three shared motion springs.
7. First launch, permission, empty, loading and error states.

### Version 0.2 File operations

1. Create folders and rename.
2. Delete with confirmation.
3. Copy and move.
4. Multi-select and share.
5. Long-press lift, Carry and rename transitions.

### Version 0.3 Safety

1. Trash bin with restore.
2. Undo.
3. Transfer progress and pause.
4. Name-clash prompts.
5. Delete, undo and progress animations.
6. Storage-full handling.

### Version 0.4 Finding files

1. Search by name.
2. Sort and filter.
3. Grid and list layouts.
4. File-type recognition and thumbnails.
5. Search, sort and layout transitions.

### Version 0.5 Quick access

1. Favorites.
2. Recent files.
3. Hidden file toggle.
4. File properties and metadata.

### Version 0.6 Power browsing

1. Deck sheets for open folders, with two panes on wide screens.
2. USB OTG drives.
3. Batch rename with preview.

### Version 1.0 First release

1. Image preview.
2. Text preview.
3. Accent colors and polish.
4. Test on several devices and release.
5. Image and text preview transitions; performance check.

### Version 1.1 Audio

1. Basic playback.
2. Background playback and notification.
3. Queues, playlists and history.
4. Equalizer, amplification, speed and sleep timer.
5. Morphing audio player.

### Version 1.2 Video

1. Basic playback with resume.
2. Gestures and orientation.
3. Subtitles and audio tracks.
4. Display modes and zoom.
5. Picture-in-Picture.
6. Video shrink-to-window transition.

### Version 1.3 Image viewer

1. Zoom, pan and rotate.
2. Fit, fill and crop modes.
3. Slideshow and animated images.
4. Image metadata.

### Version 1.4 Everyday extras

1. Home screen shortcuts.
2. Widgets.
3. Settings and playlist backup.

### Version 2.0 Documents and archives

1. PDF preview.
2. Markdown, JSON, XML, CSV and HTML previews.
3. Browse archives.
4. Compress and extract.

### Version 2.1 Storage care

1. Storage analysis dashboard.
2. Duplicate detection.
3. Cleanup assistant.
4. Hashing and integrity checks.

### Version 2.2 Security and apps

1. App lock.
2. Hidden vault.
3. APK and app manager.

### Version 2.3 Organisation

1. Tags.
2. Saved searches.

### Version 3.0 Network

1. SMB.
2. FTP.
3. SFTP.

### Version 3.1 Cloud

1. Google Drive.
2. Dropbox.
3. OneDrive.

### Version 3.2 Smart tools

1. Folder rules.
2. Search inside files.

### Later

- Device-to-device transfer and synchronization.
- Desktop application.
- Editors, media conversion, downloads and more encryption.

The order may change as the project progresses.

## 9. Technology Foundation

Initial technology recommendations:

- Language: Kotlin.
- UI: Jetpack Compose.
- Design system: Material 3.
- Media playback: AndroidX Media3.
- Storage access: All files access (MANAGE_EXTERNAL_STORAGE, subject to Google Play review), with the Storage Access Framework where needed.
- Local database: Room.
- Background operations: WorkManager where appropriate.
- Asynchronous operations: Kotlin Coroutines and Flow.
- Architecture: Modular, feature-oriented architecture.

Additional technical considerations:

- Use a foreground media playback service for persistent background audio playback, following current Android requirements.
- Integrate Android media sessions and notification controls.
- Use Android Picture-in-Picture for floating video playback.
- Use a file-type detection system based on extensions, MIME types and content inspection where appropriate.
- Separate file recognition from the actual ability to decode, play or render a file.
- Investigate additional decoding libraries, including FFmpeg-based options, for formats not adequately supported by native playback. Review licensing, compatibility, package size and performance before adoption.
- Keep file operations, media playback, storage access and user-interface responsibilities separated.
- Avoid premature desktop-specific abstractions during the Android-first implementation.

## 10. Product Identity

Product name: Aveonix

Product category:

Advanced File Management & Multimedia.

Product positioning:

A comprehensive file management environment with an advanced multimedia experience, built to evolve into a broader file ecosystem.

Development priorities:

- Performance and reliability.
- Broad format compatibility.
- Excellent multimedia experience.
- Intuitive user interface.
- Extensible architecture.
- Progressive feature development.

Defining idea:

Aveonix is not merely a place to find files. It is where users manage, access and experience their files.

## 11. Initial Product Scope And Guiding Decisions

- Android is the first development platform.
- Desktop expansion is planned for the future, but desktop implementation and desktop-specific infrastructure are not part of the initial mobile development scope.
- The application is a long-term project.
- The initial focus is file management, UI, format support, previews and media players.
- Audio and video playback are separate player experiences, even if they share common media infrastructure.
- Background audio playback is an essential capability, not an optional enhancement.
- Floating video playback through Picture-in-Picture is a planned core media capability.
- Advanced video display controls, including crop, fit, fill, stretch and zoom, are important differentiating features.
- Broad media-format compatibility is a foundational goal, with actual support validated against codecs, containers and device capabilities.
- Editors are not part of the initial scope. They may be considered later.
- Advanced features should be introduced progressively rather than all at once.
- The architecture should be modular and maintainable without being unnecessarily complicated.
- The application should prioritize stability, usability, performance and a polished Android experience.
