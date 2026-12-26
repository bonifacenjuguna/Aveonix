# Changelog

Format follows [Keep a Changelog](https://keepachangelog.com/). Versions follow the roadmap.

## [Unreleased]

- Better keyframes: one-tap button, stepping, motion styles, draggable diamonds, push in and pull out.
- Keyframes for video framing (zoom, position) and for text and stickers (position, size, turn, opacity).
- Timeline dragging: edge scrolling, landing line, live length, better snapping, hold to pick up text and music.
- Video editor: cut before or after the playhead, frame stepping, move and reset clips, speed and volume on all clips, timing for text, stickers and music.
- Fixed: words under icons on screens, bars and viewers across the app, not only in prompts.
- Storage home screen widget; words under icons in prompts and sheets; new fast-scroll handle.
- Folder sizes while browsing (off by default, in the menu); clearer menu icons.
- Text editor: undo, redo, find and replace, line numbers, wrap, text size, go to line, JSON check and format, safe saving.
- Folder sizes and Organise Downloads with undo.
- Coloured tools, sharper upright thumbnails, icon buttons, layouts and sorting remembered.
- Resize and convert pictures, make PDFs from pictures, remove hidden photo details.
- Fixed: Equalizer from the full player now opens over the player.
- Batch rename: find and replace, letter case, date, numbering, live preview, undo.
- Compare two files byte for byte, with SHA-256.
- Equalizer opens as a bottom sheet with upright bands and a Reset button; tap the speed reading for 1x.
- Privacy policy readable in About; Google Play text in docs/play.md.
- "Not now" on first launch; a plain prompt on Home asks for file access later.
- About shows what is allowed, with a way to revoke it in Android settings.
- Apps tile no longer says "Set up inside"; its request is a flat line at the top.
- The original logo is back.
- Volume pill stays still from 0 to 200%, and turns green above 100%.
- Extra volume starts full (now +8 dB at most) with a little bass.
- Smaller play buttons in players, editors, vault and lock screen.
- Photo editor: the eye moved onto the picture, so Export fits.
- Equalizer: larger text, no empty space under it in the video player.
- New player bar and editor ruler with percentages; volume swipe goes to 200%.
- Video player: swipe changes video, Open in editor, tidier side panels.
- Voice recording and the microphone permission are removed.
- Aveonix appears in the Share sheet and can save or open what is sent to it.
- Redesigned tick box, scroll handle, copy and delete cards, storage circle, Tools, About.
- Category pages no longer flash "nothing yet"; search fields open the keyboard.
- Tapping a file always opens it inside Aveonix; other apps only through Open with or Share.
- Slimmer file view with a ⋮ menu, tap for full screen and a drag handle.
- Sorting by size groups files under size headings.
- Fixed a compile error in photo drafts.
- Removed unused text, imports, icons, functions, accent colours and two preview libraries.
- Similar photos needs two fingerprints, colour and shape to agree, keeps the best one and remembers past scans.
- Duplicates never counts a file against itself and leaves code projects alone.
- A zip is offered for removal only if its unpacked files still match exactly.
- Clean up finds old voice notes and screen recordings.
- Music rebuilds itself after an error or freeze, and keeps your place.
- Photo and audio editors keep unsaved work, and only ever produce complete files.
- A photo too big for memory is saved at a smaller size, and says so.
- Copies are flushed and size checked before a move deletes the source, and retried after a passing fault.
- Half finished copies and renames are repaired at the next start.
- The video player rebuilds itself after an error or freeze, and skips a file it cannot play.
- Picture-in-Picture no longer jumps back to full screen right after shrinking.
- Opening the app while the small system window is up turns it into the in-app window.
- App lock no longer closes the video when Picture-in-Picture starts.
- In-app window: stays clear of system bars, proper 10 second buttons, plays the next video.
- Rotated videos get the right window shape; smoother shrink animation.
- Hold the app icon for Search, Favorites, Downloads and Trash.
- Search opens on your search history, with type filters, and loads large libraries faster.
- One row of options instead of two stacked play rows.
- The music progress bar no longer flashes full when changing songs.
- Editor history can be cleared one item at a time or all at once.
- Not yet compiled or tested on a phone.

## [1.51.1]

- Storage ring liquid: whitish on dark themes, blue on light.

## [1.51.0]

- Fixed: in the video player, Delete, Info and messages now show in the player.
- Fixed: a deleted song or video no longer keeps playing.
- Move to vault and Play as audio from the player bring the app forward.
- Lighter black behind the player's seek, speed and unlock signs.
- Home storage ring: black liquid, with figures that turn white under the water.

## [1.50.1]

- Fixed: a lint error in Set as that stopped the 1.50.0 build.

## [1.50.0]

- Clean up, Reclaim space and Duplicates: flat rows, no tinted blocks, shorter paths.
- Fixed: New window opens a second window again.
- Browse sorting no longer splits the list into headings.
- Folders come first in Favorites, search and Trash too.
- Set as for pictures (contact or profile photo, wallpaper).
- The confirm tick has no word under it.
- Messages are only as wide as their words and sit lower.
- Fixed: the scroll handle reaches the last item.

## [1.49.0]

- Home cards for recent pictures and videos show as soon as the app opens.
- Videos keep their place when moving between full screen, the in-app window and Picture-in-Picture.
- "Mini window" switch in the video menu; off hides PiP and the in-app window.
- In-app window: outward arrows without a word.
- Top bars show icons without words.
- Headings for name and type sorting, and for dates while browsing.
- Folder sizes off by default.
- Extra volume starts at 100% and can be raised to 200%.
- Better icons on the privacy page.

## [1.48.0]

- Import audio tracks and subtitles from inside Aveonix; more subtitle formats, position and background.
- Set audio as ringtone, message tone or alarm.
- Other apps can pick files from Aveonix.
- Folder sizes on by default; fixes for videos restarting.
- Not yet tested on a phone.

## [1.41.0]

- Photo editor: Cut out removes plain backgrounds on the phone, with erase and bring back brushes.
- The + beside Settings in the drawer is gone.
- Not yet compiled or tested on a phone.

## [1.40.0]

- Audio editor (first version): trim on a waveform, preview, fade, volume, save as a new M4A.
- Arrows, lines, boxes and ovals stay adjustable, with remove, turn and resize corners.
- Duplicate results show picture thumbnails.
- Not yet compiled or tested on a phone.

## [1.39.0]

- Hidden files is a new full page with select all, unhide several and an empty state.
- Duplicates uses flat tabs. Tools page is titled Tools.
- Outlined play icons in menus, new Save copy pill, icons in place of symbols in the editor.
- Not yet compiled or tested on a phone.

## [1.38.0]

- Photo editor: pinch, drag and corner handle to resize and turn text and stickers; pinch to zoom.
- Text styles, fonts, multiple lines; stickers; frame styles with live previews and captions.
- New pens (neon, dashed, solid box, eraser), pen opacity, auto enhance, exposure, hue, grain, more filters.
- New editor icons. Not yet compiled or tested on a phone.

## [1.37.0]

- Photo editor rebuilt: adjust, filters, draw, shapes, pixelate, text, frame, export, undo.
- Tools page is a searchable grid with the photo editor.

## [1.36.1]

- Paused music no longer keeps Aveonix in the active apps list.

## [1.36.0]

- Markdown preview with GitHub-style tables, task lists, images and links.
- Online images are not loaded: the app has no internet permission.

## [1.35.0]

- PDF: open protected files, set or remove a password on a copy.
- Word, Excel and PowerPoint keep much of their layout.
- Scroll or swipe, day/sepia/night, resume position.

## [1.34.0]

- Hide files and folders; Hidden files under Tools.
- Built-in viewing for PDF, DOCX, XLSX, PPTX, OpenDocument, EPUB and CBZ.

## [1.33.0]

- Aveonix appears in "Open with" for images, video, audio, text, zip and APK.
- Many more file types are recognised.
- Trashed files are disguised (names and file edges) until restored.

## [1.32.1] - 2026-12-25

### Added
- Screenshots, screen recording and the recent-apps preview are blocked inside the unlocked vault only.

## [1.32.0] - 2026-12-25

### Added
- Files can be moved into the vault from every "Move to vault" menu, or added from inside it. Names and contents are encrypted.
- Vault categories with search, sort, grid, select, move out, rename, info and permanent delete.
- Viewing inside the vault: pictures, video, audio, PDF and text.
- Change password. Wrong passwords are slowed down.

### Changed
- Password length is 4 to 32 characters. Eye icon instead of Show and Hide.

### Fixed
- A dragged message could freeze half off the screen.

## [1.31.1] - 2026-12-25

### Changed
- Resetting the vault asks for fingerprint, face or the phone's lock, then a held press. No typing.

### Fixed
- Build error in the shredding message.

## [1.31.0] - 2026-12-25

### Added
- Vault introduction, 8 to 12 character password, lock page and reset (under Settings). Files cannot be moved in yet.

### Changed
- Messages appear without animation, flick off sideways and shred when they time out.
- Browse shows "Internal" or "External" large with "Storage" below; the Home button is gone.
- About and privacy sits above the theme switch.

## [1.30.0] - 2026-12-25

### Added
- Eight sort orders on category, Browse and Apps pages.
- View and extract ZIP files. "Move to vault" in file menus (Vault itself is not built).
- The playing song's name is blue and glides left to right.

### Changed
- App, APK and archive options are a compact list at the bottom. New delete card. Redesigned playlists.
- First launch follows the phone's light or dark setting. Softer white on dark themes. New Black icon.
- Browse has no bottom bar or drawer button; Back and Home are at the top.
- Selection marks sit at the far end with a blue-grey wash.

### Fixed
- Unreadable text on red buttons; permanent delete no longer says "Move to Trash".
- Uninstalled apps leave the list at once. APK search is a pill.

## [1.29.0] - 2026-12-25

### Fixed
- Chosen options are marked and remembered: equalizer preset, speeds, sorting, layouts and repeat.

## [1.28.0] - 2026-12-25

### Added
- Compact windows for apps, APK files and archives.

### Changed
- Category pages have their controls at the top. White text and icons on dark themes. Progress shows mid-screen.

### Fixed
- Usage access is detected on return.

## [1.27.0] - 2026-12-25

### Added
- Reclaim space: safe-to-remove files in one list.

### Changed
- Browse uses pure white text and icons on dark themes.

## [1.26.0] - 2026-12-25

### Added
- Apps page with Installed and APK files tabs, options, multi-select and system files.
- Similar photos, more clean-up rules.

### Changed
- Exact sizes, including installed apps (needs Usage access). New permissions for the Apps page.

## [1.25.0] - 2026-12-24

### Added
- Find duplicates and Clean up.

### Changed
- Flat Storage page with a back button. Tools opens the two new tools.

## [1.24.1] - 2026-12-24

### Changed
- Simpler App lock page without cards.

## [1.24.0] - 2026-12-24

### Changed
- App lock has its own drawer row and a redesigned page. It uses the phone's unlock in place of an Aveonix PIN.
- Screenshots and the recent-apps preview work again.

## [1.23.0] - 2026-12-24

### Added
- App lock: PIN, fingerprint, delay, hidden recent-apps preview, scrambled keypad, wait after wrong tries and a notice about them.
- Privacy and security page in Settings; Lock now in the drawer. New permission: USE_BIOMETRIC.

## [1.22.0] - 2026-12-24

### Changed
- New Trash screen: time left and deletion date, sorting, batch selection, details and confirmation before anything is removed for good.

### Added
- Auto-delete after 30 days, adjustable from 1 to 90. Trash can be turned off.
- Restart the countdown for chosen items; clearing animation.

## [1.21.0] - 2026-12-24

### Added
- Photo editor: crop, turn, mirror, light, looks and resize. Edits are saved as a copy.

### Changed
- Slideshow moved into the viewer menu; previous, next and fill buttons removed.
- Rotate button icon is an outline phone; the locked video shows an open lock.
- More space under the search field.

## [1.20.0] - 2026-12-24

### Added
- Image viewer: pinch zoom, pan, rotate, fit and fill, slideshow, animated images, like, share, info, copy, move and delete.

### Changed
- A liked file shows a filled icon and "Liked" instead of "Remove like".

## [1.19.0] - 2026-12-24

### Added
- Video player: gestures, scrub preview, resume, speed 0.25x to 3x, hold for 2x.
- SRT and VTT subtitles with delay and text style, audio track choice.
- Fit, fill, stretch, 16:9, 4:3, original, zoom, move, rotate; orientation and screen lock.
- Floating window that drags and resizes, Picture-in-Picture, A-B repeat, sleep timer.
- Equalizer for video, play as audio, save frame, Continue watching, progress on thumbnails.

## [1.18.0] - 2026-12-24

### Added
- Playlists (create, rename, delete, add, remove, reorder) and listening history.
- Equalizer with presets, bass, extra volume, speed from 0.5x to 2x.

### Changed
- Player, floating card, preview and drawn covers follow the Light, Dark and Black themes.
- The last library scan and thumbnails are saved, so Home fills at once.

### Fixed
- "Select this day" cut off in the bottom bar.
- Floating card clipped while closing or opening; the closed bubble can be dragged.
- Misaligned headphones on the media notification cover.

## [1.17.0] - 2026-12-24

### Changed
- New logo without the letter, white icon background, logo-only splash and notification icon.

## [1.16.0] - 2026-12-24

### Changed
- Selection actions are icons at the top right with a menu.

## [1.15.0] - 2026-12-24

### Changed
- Sharper icons, plain blue player, smoother seeking and repeated 10 second taps.
- Selection actions and row menu on collection pages.

## [1.14.0] - 2026-12-24

### Changed
- Sharper, cleaner icons (Lucide shapes).

## [1.13.0] - 2026-12-24

### Changed
- Music cover art, song transitions, side seek hints, draggable seek bar.
- Songs open the full player; closing the floating card keeps music playing.
- Player menu for file actions; favorites are now likes.

## [1.12.0] - 2026-12-24

### Added
- Shuffle, repeat, swipe to change song, swipe for volume, double tap for 10 seconds.
- Floating player: spinning disc, hold and drag to move. Cover art fallbacks.

## [1.11.0] - 2026-12-24

### Added
- Background playback with Android media card, lock-screen and headset controls.
- New floating player and full player with cover art, queue, speed and sleep timer.

## [1.10.0] - 2026-12-24

### Changed
- Roadmap restructured into milestones, separate from release numbers.
- Version lines in the docs now match the app.

Releases between 1.2.0 and 1.10.0 were not logged.

## [1.2.0] - 2026-12-24

### Changed
- New Home, drawer, floating toolbar and file pages using Material 3 Expressive.
- Dark theme is now slate instead of pure black.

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
