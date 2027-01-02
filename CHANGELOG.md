# Changelog

Format follows [Keep a Changelog](https://keepachangelog.com/). Versions follow the roadmap.

## [1.78.32-alpha] - 2027-01-02

- Build runs show test, lint and size results, and one overall pass or fail.
- Libraries cannot add permissions unnoticed.
- A release stops if its tag and version differ.
- Releases also carry the unsigned APK, to be signed before installing.
- Not yet built or tested.

## [1.78.31-alpha] - 2027-01-02

- Build checks run as six separate jobs, with an APK size limit and a weekly run.
- Releases carry a checksum and use these notes.
- Not yet built or tested.

## [1.78.30-alpha] - 2027-01-02

- Fixed the build error in 1.78.29.
- Not yet built or tested.

## [1.78.29-alpha] - 2027-01-02

- Markdown files open as plain text, like other text files.
- Lyrics use the phone's normal bold font.
- Removed the credits and licences of what no longer ships.
- The screen stays on while a video plays.
- File, folder and vault details show the time beside the date.
- Vault details use the same sheet as the rest of the app.
- Deleting from the vault plays the deletion animation.
- Setting up the vault needs fingerprint, face or phone password.
- Not yet built or tested.

## [Unreleased]

## [1.78.28-alpha] - 2027-01-02

Not yet built or tested.

### Removed
- The video editor, Open in editor, and the libraries only it used.
- The network state permission.

## [1.78.27-alpha] - 2027-01-02

Not yet built or tested.

### Changed
- PDF files now open as plain text, like other files, also in the vault.

### Removed
- The PDF page viewer, and locking or unlocking a PDF with a password.
- PdfBox-Android and what came with it, also from Open source licences.
- Images to PDF and Scan to PDF.

## [1.78.26-alpha] - 2027-01-02

Not yet built or tested.

### Changed
- Version cleaner and the Versions tab are removed.
- New Empty folders tool: finds folder branches with no files on all storage, with Undo.
- A vault password cannot be changed to itself; the current and new password have their own eye buttons.
- Renaming to the same name does nothing, and Save is off for an unchanged folder rule.

## [1.78.25-alpha] - 2027-01-02

Not yet built or tested.

### Changed
- Folder rules has three tabs: Versions, Rules and Templates.
- Versions lists every file before you run it, lets each family keep 1 to 10, and can act by itself when a new one arrives.

## [1.78.24-alpha] - 2027-01-02

Not yet built or tested.

### Added
- Versions, in Folder rules: keeps the latest 3 of each file family in Downloads in its own folder and moves older ones to Trash, with Undo.

## [1.78.23-alpha] - 2027-01-01

Not yet built or tested.

### Fixed
- Switching between the in-app video window and full screen keeps one picture buffer, to stop the jump back.

## [1.78.22-alpha] - 2027-01-01

Not yet built or tested.

### Changed
- Block screenshots now covers the vault only, and is on unless you turn it off.
- The vault delete panel matches the delete panel in the rest of the app.
- Boxed choice chips in the pickers and editors are now plain words with a line.

## [1.78.21-alpha] - 2027-01-01

Not yet built or tested.

### Fixed
- The back arrow in the video player opens the in-app overlay when the mini window is on.
- Deleting the playing video starts the next one.
- The delete animation also shows over the video player.
- Cancel frees the screen at once, also on a stalled drive, and stops while sizes are still being counted.
- After moving or copying in Browse you see the destination, and Back returns to the source.

### Changed
- Lists with files from both internal storage and a drive or card can put either first.
- Image tiles on a drive or card carry its tag.
- New PDFs, saved video frames, video exports, audio edits, edited pictures and app icons have AveFiles in their names.
- For now the vault allows screenshots, unless Block screenshots is on in Settings.
- Duplicates also lists songs and videos with the same words in their names, for you to check.

## [1.78.20-alpha] - 2027-01-01

Not yet built or tested.

### Fixed
- Browse in the dock opens internal storage, not the last drive.
- Duplicates and space tools keep their results when you come back to the app.
- Extracting is no longer labelled Copying.

### Changed
- Similar photos come with the extra shots already ticked.
- Folder info shows size beside the item count.
- Hide and Restore have the right icons.

## [1.78.19-alpha] - 2027-01-01

Not yet built or tested.

### Changed
- Search reads pasted and typed folder addresses, including a file name at the end.
- Search offers near misses when nothing matches as typed.

## [1.78.18-alpha] - 2027-01-01

Not yet built or tested.

### Changed
- Photo, video and song pickers: a shelf of folders, sorting and a browse button.

## [1.78.17-alpha] - 2027-01-01

Not yet built or tested.

### Changed
- Images to PDF is redesigned and includes scanning: page strip, reorder, rotate, corners, black and white, A4 and file name.
- The photo picker opens on your images, with a folder button to browse for others.
- Show Mode has double-tap zoom, a slideshow and keeps the screen on.

## [1.78.16-alpha] - 2027-01-01

Not yet built or tested.

### Added
- Vault: double tap to skip ten seconds, playback speed and repeat, double tap to zoom and rotate pictures, previous and next.

## [1.78.15-alpha] - 2027-01-01

Not yet built or tested.

### Changed
- Naming is written in place on a line, with ring handles, a light tick as the cursor moves, hints while typing and a way to restore the old name.

## [1.78.14-alpha] - 2027-01-01

Not yet built or tested on a phone.

### Added
- Transfer sends documents and photos first and videos last.
- Transfer estimates the time from the last run between the same places.

## [1.78.13-alpha] - 2027-01-01

Not yet built or tested on a phone.

### Fixed
- Transfer never carries on from the half copy of a different file with the same name.
- Transfer no longer sits at nought or closes the app when Android refuses to start it.
- Pulling the drive being copied from now stops the run as lost.
- A failure while saving history can no longer leave a run stuck.

## [1.78.12-alpha] - 2026-12-31

Not yet built or tested.

### Fixed
- Transfer copies empty files instead of skipping them as duplicates of one another.
- A file that fails to copy no longer leaves a hidden half copy behind.
- Tapping an old Transfer notification button no longer leaves the service running.

## [1.78.11-alpha] - 2026-12-31

Not yet built or tested.

### Added
- Show Mode, under Privacy in Tools: shows only the photos you choose, with the screen pinned.
- Scan to PDF, under Create in Tools.

### Removed
- File Galaxy.

## [1.78.10-alpha] - 2026-12-31

Checked on phone.

### Changed
- The drawn cover for a song with no art is black and white, not blue.

### Fixed
- The media notification no longer shows headphones while a song's cover is still being read, and repeats the update in case Android drops it.
- The progress bar going missing from the media notification: the last update, with the song's length, is sent again.

## [1.78.9-alpha] - 2026-12-31

Checked on phone.

### Changed
- File Galaxy is redesigned: a folder is one disc of equal dots, and each big thing is an island of them. No lines cross anything.
- Tap an island to pick it, again to fly into it. Drag to part the dots. A trail of folders leads back.
- The black hole after deleting has no ring. Its edge reaches out, takes each file and ripples as it swallows.

## [1.78.8-alpha] - 2026-12-31

Checked on phone.

### Changed
- The black hole after deleting is larger, with a dust ring, stretched files, a shockwave and a buzz.
- Orbit is now File Galaxy and sits after Storage in Tools.
- The network-state permission is back. The app still has no internet permission.

### Fixed
- A frozen progress notification left by a closed app is removed, so it no longer sits there with a dead Cancel button.
- A video export that stops moving for two minutes gives up.
- A failed video export says why, and so does the editor after an export took the app down.

## [1.78.7-alpha] - 2026-12-31

Checked on phone.

### Changed
- Unused code, text and icons are removed.

### Fixed
- The Liked shortcut on the app icon shows the heart, as the app does.

## [1.78.6-alpha] - 2026-12-31

Checked on phone.

### Changed
- After deleting, a black hole opens, swallows a few files and snaps shut, in place of the burst.

## [1.78.5-alpha] - 2026-12-31

Checked on phone.

### Added
- Orbit, a new tool: storage as a small solar system to fly through.
- Daily auto backup.

### Changed
- Music lists and Browse keep the playing song in view while the full player is open.
- Settings shows only an icon and a name on each row.
- "Take one by itself" is now "Auto backup".

### Fixed
- The video editor's skip-to-end button no longer has words under it.
- The network-state permission that came with the video library is removed.

## [1.78.4-alpha] - 2026-12-31

Checked on phone.

### Added
- Backups can hold playlists, liked files, tags and saved searches. Restoring adds them and removes nothing.
- Choose which parts to back up and restore.
- Weekly or monthly backup, made when the app is opened.
- The backup before the latest one is kept and can be restored.

### Changed
- A new backup no longer asks before replacing the last one.

## [1.78.3-alpha] - 2026-12-31

Checked on phone.

### Fixed
- Back closes the full player, instead of acting on the page hidden behind it.
- Back closes a list, the drawer or the delete question before anything underneath.
- Back closes an open search bar, find and replace, or the play queue first.
- The keyboard goes away when you open something from a search.

## [1.78.2-alpha] - 2026-12-31

Checked on phone.

### Added
- App details is now in Tools: pick an app to see its page.
- Install .apks files.
- A page for APK files, with a comparison with the installed app.

### Changed
- App icons are drawn from the app's sharpest resources, and saved at their full size.
- Deleting lyrics asks in its own window.
- The paste icon is gone from the search bars.

### Fixed
- Remove details now finds locations in PNG, WebP and XMP data, and checks each copy before saving it.

## [1.78.1-alpha] - 2026-12-31

Checked on phone.

### Added
- The app page shows the links an app opens, which are verified, and a way to Android's link settings.

### Fixed
- With a drive or card connected, the gap above it on Home now matches the gap between the tiles.

## [1.78.0-alpha] - 2026-12-31

Checked on phone.

### Added
- A page for each installed app: open, save, share, save the icon, app settings and uninstall.
- App size, versions, install details, signature check, APK checksum, permissions and components.
- Browse the files inside an APK, search them, and save or share any one.
- Split apps can be saved and shared as one .apks file, to a folder you choose.
- A Save button when several apps are selected.

### Changed
- Tapping an installed app opens its page instead of Android settings.
- App settings uses a gear icon.
- With a drive or card connected, Home moves up to make room and the tiles keep their size.

## [1.77.6-alpha] - 2026-12-30

Checked on phone.

### Changed
- Playlists are made with one New playlist button, in place of the two plus signs.
- Drive and card tiles on Home are shorter, with free and total space on one line.
- "Match the phone" is now "Use device theme" and is on unless you have chosen Light or Dark.
- Photo and audio studios have the same Import button as the other tools.

### Fixed
- Swiping the song name in the player changes the song.
- Lines synced by tapping are kept if the song ends or the window is closed early.
- Reset now also restores AMOLED Black and Trash, and says when it is done.

## [1.77.5-alpha] - 2026-12-30

Checked on phone.

### Changed
- A redesigned README with the current features.

## [1.77.4-alpha] - 2026-12-30

Checked on phone.

### Changed
- Lyrics use Inter Display in bold, with a wider view, gentler fading by distance and balanced line breaks.
- Photo and audio studio actions are one row of circles.

### Fixed
- Lyrics lines no longer show cut in half at the edges.

## [1.77.3-alpha] - 2026-12-30

Checked on phone.

### Added
- All lines view with tap to play, paste lyrics, and text size reset.

### Changed
- Flat lyrics window, slimmer lines around the current one, a hand icon for tapping.

### Fixed
- The lyrics window shaking while scrolling, and saving when a lyrics file already exists.

## [1.77.2-alpha] - 2026-12-30

Checked on phone.

### Added
- Lyrics timing, speed, line matching, text size and undo while tapping.

### Changed
- Lyrics has its first icon again. A saved lyrics file can be updated or removed.

## [1.77.1-alpha] - 2026-12-30

Checked on phone.

### Changed
- Larger, smoother lyrics and a redesigned lyrics panel with icons.
- New icons for playlists and lyrics.

## [1.77.0-alpha] - 2026-12-30

Checked on phone.

### Added
- Lyrics in the music player: LRC, SRT, VTT, TTML and text files, tap to sync, and settings.

## [1.75.25-alpha] - 2026-12-30

Better saved quality.

- Added: icons on the Replace, Restore, Discard, Keep editing and Close buttons of pop-ups.
- Fixed: the music queue opens at the playing song and follows it.
- Changed: edited photos save at their original size where the phone has room, at quality 100.
- Changed: videos save at the clips' size and Best quality unless you pick less, with a new 1440p size and 320 kbps sound.
- Changed: audio saves at 320 kbps unless you pick less, and video music is mixed at 48 kHz.
- Changed: reversed, frozen and photo clips keep up to 4K; reversed clips play at 30 frames a second.
- Changed: PDF and comic pages are drawn sharper for zooming.
- Checked on phone.

## [1.75.24-alpha] - 2026-12-30

1.75.23 and 1.76.6 put together.

- Added: everything from 1.76.0 to 1.76.6 (the Settings page, Look and feel, Backup & Recovery, copy location and path search).
- Kept: the video editor fixes from 1.75.23.
- Added: pinch or double-tap to zoom PDF, comic and plain text files, also in the vault.
- Fixed: swiping pages could get in the way of zooming a document.
- Checked on phone.

## [1.75.23-alpha] - 2026-12-30

Video editor review.

- Fixed: with app lock on, leaving the editor lost the session, cancelled a running export and dropped a photo being added on top.
- Fixed: a text or sticker with keyframes could not be deleted.
- Fixed: the editor could be changed while adding, reversing, freezing or saving.
- Fixed: sliding a filled picture saved black edges that the preview did not show, and could push the picture out of sight.
- Fixed: reverse lost keyframes, and turning it off ignored a trim or split.
- Fixed: freeze frame took two undos, and ignored keyframed framing and the transition.
- Fixed: a repeating song pulled shorter could stop early instead of repeating.
- Fixed: the transition mark beside a chosen clip could not be tapped; very short clips could not be trimmed from the back.
- Fixed: a front trim of a text or layer moved its animation; a video layer could be stretched past its end.
- Fixed: a silent video with its sound detached stopped the export; surround sound could too.
- Fixed: an "Original" canvas now follows the first clip, also when it is rotated or moved.
- Fixed: the last change could be lost on closing; videos picked with a file that would not open joined the next project.
- Fixed: preview sound could stutter, a second video layer could freeze, and an unreadable layer redrew without end.
- Fixed: photo, frozen and reversed clips are no longer slightly stretched; detached sound keeps the clip's volume; slow zoom off keeps the trimmed length.
- Fixed: a name with characters a memory card refuses now saves.
- Checked on phone.

## [1.76.6-alpha] - 2026-12-30

- Fixed: closing a Settings page returns you to where you were in the list.
- Changed: Snapshot and Rewind are now one page, Backup & Recovery. Fresh start is now Reset.
- Changed: the Safekeeping section is now called Your settings.
- Changed: backups are saved in Download as AveFiles-backup.avf. Older settings files can still be restored.
- Checked on phone.

## [1.76.5-alpha] - 2026-12-30

- Changed: saving, restoring and resetting settings are now Snapshot, Rewind and Fresh start, each with its own screen.
- Added: choosing snapshot parts and automatic snapshots (look only for now).
- Fixed: the burst plays after a delete finishes, out of the progress panel when there is one.
- Added: copy a location from file details.
- Added: paste a full path into search to jump to it.
- Checked on phone.

## [1.76.4-alpha] - 2026-12-30

- Fixed: the build stopped with a syntax error in the theme settings code.
- Checked on phone.

## [1.76.3-alpha] - 2026-12-30

- Changed: Look and feel is a new page with Light and Dark previews.
- Changed: Black is now "AMOLED Black" in Settings; the drawer keeps Light and Dark.
- Removed: accent colours.
- Changed: the Settings list is grouped under Browsing, Privacy and space, and App.
- Added: match the phone's light or dark.
- Added: text size.
- Added: save and restore your settings.
- Added: turn Trash on or off from Safety and privacy.
- Checked on phone.

## [1.76.2-alpha] - 2026-12-30

- Fixed: the release build stopped with a compile error in the cache tidy-up.
- Checked on phone.

## [1.76.1-alpha] - 2026-12-30

- Changed: Settings is one short page with search; lists and playback open as pages, the rest in docked windows.
- Added: accent colours.
- Added: longer in-app messages, if wanted.
- Added: row size and grid columns, with a live preview.
- Added: choose how long video controls stay.
- Added: stop adding songs and videos to History.
- Added: choose the hold time to delete, and try it.
- Added: choose the space for saved previews.
- Changed: Storage rows have no arrows.
- Added: tapping "System and other" says why it cannot open.
- Checked on phone.

## [1.76.0-alpha] - 2026-12-30

- Changed: Settings opens on a page of its own, grouped under headings.
- Added: choose the tab the app opens on.
- Added: press Back twice to leave.
- Added: Browse can reopen the last folder.
- Added: hide file endings, previews or dates in Browse.
- Added: switch off resuming videos, or the light and volume swipes.
- Added: choose the double-tap jump and the speed while holding a video.
- Added: block screenshots in the whole app.
- Added: see and clear the saved previews.
- Added: reset settings.
- Checked on phone.

## [1.75.22-alpha] - 2026-12-30

- Fixed: the app could close when a new folder or a new name was confirmed, or left by Back or by opening something else.
- Fixed: a quick copy, move or delete could close the app.
- Fixed: an unexpected fault during a file job now shows a message instead of closing the app.
- Fixed: picking a folder and a file inside it for copy, move or delete handled the file twice.
- Fixed: Browse lost its place when a folder it was inside was renamed.
- Fixed: search results and files picked up to move kept old or deleted names.
- Checked on phone.

## [1.75.21-alpha] - 2026-12-30

- Fixed: the unlock prompt could stay away until Unlock was tapped.
- Fixed: a video in Picture-in-Picture was lost when the app locked; it now waits in the app window.
- Fixed: Back after Picture-in-Picture left the app.
- Fixed: the video player could still show as a second window in Recents.
- Fixed: Storage flashed when going back to Tools.
- Fixed: cancelling a new folder could close the app.
- Fixed: a new folder's name field kept the previous name.
- Changed: a long name wraps while renaming, so the cursor reaches its end.
- Changed: extract an archive here or choose where.
- Changed: the vault says APK files instead of Apps.
- Checked on phone.

## [1.75.20-alpha] - 2026-12-30

- Fixed: leaving a video through Picture-in-Picture did not arm the app lock.
- Fixed: the video player showed as a second window in Recents.
- Fixed: Back from a storage tool went to Storage instead of Tools.
- Added: Storage in Tools.
- Changed: the music player's menu is shorter and grouped.
- Changed: the "Resumed at" message is redesigned.
- Checked on phone.

## [1.75.19-alpha] - 2026-12-29

- Changed: a dragged name cursor goes to the very end of the name, extension included.
- Fixed: a batch rename that swapped or shifted names could lose video resume points.
- Fixed: ticking a folder and a file inside it for the vault tried to move the file twice.
- Fixed: the translation check failed on "Original" in Spanish and Portuguese.
- Checked on phone.

## [1.75.18-alpha] - 2026-12-29

- Added: inside a vault category, adding files shows every file of that kind to choose from.
- Added: clearing the cache of all apps from Clean up, on Android 11 and later.
- Changed: Duplicates shows the original beside its ticked copies, and always keeps one.
- Checked on phone.

## [1.75.17-alpha] - 2026-12-29

- Added: Rename and Compress on pages, viewers, both players, playlists and archive or app sheets.
- Added: a warning before a file's ending is changed or removed.
- Changed: selecting on pages uses the same bottom bar as Browse, so the menu is shorter.
- Changed: a dragged name cursor stops before the extension; tap to go inside it.
- Changed: Swipe clean-up sorting is behind the sort button.
- Fixed: the in-app video window did not become Picture-in-Picture when leaving the app.
- Fixed: a renamed or moved file dropped out of an open page, queue or playlist.
- Checked on phone.

## [1.75.16-alpha] - 2026-12-29

- Added: fuzzy search in the changelog.
- Changed: open releases use the whole width.
- Checked on phone.

## [1.75.15-alpha] - 2026-12-29

- Changed: the changelog is redesigned, with each day in the margin and the scroll handle.
- Removed: the day chart and the dots from the changelog.
- Changed: setup, build and project layout notes moved from the README into docs.
- Checked on phone.

## [1.75.14-alpha] - 2026-12-29

- Added: a full changelog inside the app, opened from the version line in About.
- Changed: tags show as the tag badge in search filters and in the colour picker.
- Changed: Delete on the Tags page looks like Edit, and asks first in the delete card.
- Changed: tapping an installed app opens its Android settings; the three dots still open the menu.
- Changed: sharper previews, app icons, seek-bar pictures and PDF pages.
- Changed: a new line in About, placed a little lower.
- Checked on phone.

## [1.75.13-alpha] - 2026-12-29

- Fixed: deleting the paused song or video started the next one.
- Fixed: a video repaired after a fault turned muted sound and switched-off subtitles back on.
- Fixed: Cut silence, Loudest 30 s and Normalize used only the part of the song read so far.
- Fixed: the photo editor saved see-through areas as black in JPG.
- Fixed: a file sent by another app was opened, and dropped or played, while the app was locked.
- Fixed: a transfer started as another ended could stay running for ever.
- Fixed: moving out of the vault could write a second copy if the vault list failed to save.
- Fixed: SRT subtitles containing "Dialogue:" did not show.
- Fixed: closing the app while making a ZIP left a hidden partial file.
- Fixed: a page still loading could carry on after Liked was opened.
- Checked on phone.

## [1.75.12-alpha] - 2026-12-29

- Fixed: a full or removed drive could close the app while saving or adding in the video and audio editors.
- Fixed: trimming a clip or title in a very short video could close the app.
- Fixed: Images to PDF with an empty name saved a hidden file.
- Fixed: unlocking a PDF with no free space could close the app.
- Checked on phone.

## [1.75.11-alpha] - 2026-12-29

- Fixed: a damaged PNG could make removing picture details run for ever.
- Fixed: Save APK replaced a file of the same name in Download/AveFiles.
- Fixed: sharing several apps could send one app twice when their names are not in Latin letters.
- Fixed: skipping before a song had loaded could start the next one part way through.
- Fixed: opening a video read a very large subtitle file beside it into memory.
- Checked on phone.

## [1.75.10-alpha] - 2026-12-29

- Fixed: searching inside a hidden folder found nothing.
- Fixed: saving a copy of a text file with no extension gave a name ending in a dot.
- Fixed: the video player kept its seek-bar picture reader open after closing.
- Checked on phone.

## [1.75.9-alpha] - 2026-12-29

- Changed: Audio on Home is back to headphones, and Downloads uses arrow-down-to-line.
- Fixed: unpacking a ZIP with two names that differ only in letter case could keep just one of the files.
- Fixed: a damaged WebP could make removing picture details run for ever.
- Checked on phone.

## [1.75.8-alpha] - 2026-12-29

- Changed: new Lucide icons on Home for Audio, Videos, Downloads and Apps, and for USB drives.
- Removed: the Android robot icon, its credit and its licence text.
- Changed: the volume and light percentage sits inside the pill.
- Added: a Permissions page, opened from a pill in About, listing every permission.
- Checked on phone.

## [1.75.7-alpha] - 2026-12-29

- Changed: new outline icons for Videos and Others on Home.
- Changed: the Android robot credit is now only in Open source licenses.
- Checked on phone.

## [1.75.6-alpha] - 2026-12-29

- Fixed: Trash opens on the tap and reads its files afterwards.
- Changed: Apps on Home uses an outline Android head, credited in About and licences.
- Checked on phone.

## [1.75.5-alpha] - 2026-12-29

- Changed: the full audio player's controls sit higher, and the cover is larger.
- Fixed: an unliked file leaves the Liked page at once, with a message.
- Fixed: the Liked action on selected files now removes the like when all are liked.
- Changed: the playlist create button shows only its icon.
- Checked on phone.

## [1.75.4-alpha] - 2026-12-29

- Fixed: the Android lint error that stopped the 1.75.3-alpha build.
- Changed: Home shows used space on the dial and Storage leads with free space, as before.
- Checked on phone.

## [1.75.3-alpha] - 2026-12-29

- Added: a Haptics switch in the drawer's settings.
- Changed: the Home dial shows free space; used space takes its place among the changing figures.
- Fixed: selecting items no longer moves the page.
- Added: the cache is limited to 200 MB (50 MB when the phone has under 2 GB free). Unused previews go after 30 days, working copies after a day.
- Changed: saved previews are smaller.
- Checked on phone.

## [1.75.2-alpha] - 2026-12-29

- Changed: Cancel and Delete buttons are the same size.
- Removed: the black hole. Deleting shows the same small panel as copy and move.
- Changed: each kind of in-app message has its own icon.
- Changed: progress notifications use Android's own layout with AveFiles' icons.
- Changed: drives sit at the foot of Home and the tiles keep more height.
- Changed: the Storage page leads with used space.
- Changed: Organise Downloads, Folder rules, Folder sizes, Hidden files and Remove details are redesigned with flat rows.
- Changed: the empty part of the level pill is lighter; the music player's 10 second count sits at mid height.
- Fixed: pages left an empty band at the bottom.
- Checked on phone.

## [1.75.1-alpha] - 2026-12-29

- Changed: Tags, Trash, Transfer, Make ZIP, ZIP password and opening a ZIP are redesigned without cards.
- Changed: delete buttons are solid red and act on one tap. Hold to reset for the vault is unchanged.
- Changed: deleting shows a black hole; clearing Trash shows a new whirlpool.
- Changed: AveFiles' notifications and in-app messages have a new look and their own icons.
- Changed: Swipe clean-up has a larger preview, loads pictures ahead and has no space under its button.
- Changed: the liked mark is a heart; Open has a new icon; the drawer says Tags.
- Added: the total size of selected apps (installed apps need Usage access).
- Fixed: the music page could stay closed when a song was tapped.
- Fixed: the floating music card could be cut in half while opening or closing.
- Fixed: the media card could lose its details while a song loaded.
- Checked on phone.

## [1.75.0-alpha] - 2026-12-29

- Added: release signing. The key and its passwords are read from `.avefiles` in your user folder, never from the project.
- Added: `tools/make_key.ps1` creates the key and its settings file.
- Changed: the Release workflow marks alpha tags as pre-releases.
- Checked on phone.

## [1.74.0-beta] - 2026-12-28

- Changed: hold to delete is white and fills with pure red. Delete buttons that act on one tap are red.
- Changed: Free space now, Delete rule, Delete tag and Delete search use one held press instead of two taps.
- Changed: the scroll handle glides between rows and travels a little further; volume and light drags respond a little sooner.
- Added: Notifications and System settings under Your access in About; the privacy policy lists both.
- Added: credits for kotlinx.serialization and JetBrains annotations, and the reserved font names.
- Changed: every version is now marked -beta.
- Marked as checked on a phone at the owner's request. It was written without a compile or test run.
- Checked on phone.

## [1.73.6-beta] - 2026-12-28

- Fixed: the bottom bar on Home was squashed when a drive was connected.
- Changed: storage circle and recent files are a little higher and shorter; the drive message shows above Recent files.
- Checked on phone.

## [1.73.5-beta] - 2026-12-28

- Changed: drives and memory cards on Home are half-width tiles, two to a row, without the arrow.
- Checked on phone.

## [1.73.4-beta] - 2026-12-28

- Changed: copy, move, delete, Make ZIP and Extract keep running after the app is left, with progress, Cancel and a finished notification.
- Changed: video and audio export keep running in the background too.
- Permission: FOREGROUND_SERVICE_MEDIA_PROCESSING, approved by the owner, for those exports on Android 15 and later.
- Checked on phone.

## [1.73.3-beta] - 2026-12-28

- Added: search understands type, size and day, such as "videos 100mb today".
- Added: folder headers show the size of their files.
- Fixed: a transfer that hit Android's time limit or an unexpected error could close the app.
- Checked on phone.

## [1.73.2-beta] - 2026-12-28

- Added: a notification when a transfer ends while the app is in the background.
- Added: used-space bars for From and To, a smooth progress bar, steady digits, a paused state, percent in the notification, haptics, and the screen stays on while progress is shown.
- Changed: "Failed: 0" is no longer shown.
- Fixed: wording in Hindi, Bengali, Turkish, Indonesian and Portuguese; "1 of 1 files"; percentages that ignored the language.
- Checked on phone.

## [1.73.1-beta] - 2026-12-28

- Added: review the files before a transfer or sync and untick any of them.
- Added: routines show how many files are new.
- Added: retry one failed file or all of them.
- Added: Pause and Continue in the transfer notification.
- Added: Transfer entries in the three-dots menu on memory cards and USB drives.
- Added: suggestions for new photos, videos and music; fit what I can; low battery note; remembered choices; counts and sizes by kind; speed, time left and time taken.
- Changed: newest files go first; unfinished downloads are left out.
- Permission: WAKE_LOCK, so a transfer continues with the screen off. Held only while copying.
- Transfer logic is unit tested. Checked on a phone.
- Checked on phone.

## [1.73.0-beta] - 2026-12-28

- Added: Transfer, in Tools. Copies or moves between phone, memory card and USB drive, after a check that shows duplicates, name clashes, refused files and space.
- Added: two-way sync, routines, drive history, free up phone, year and month folders, full verify.
- Added: transfers run in a foreground service with a notification.
- Permissions: FOREGROUND_SERVICE_DATA_SYNC and POST_NOTIFICATIONS. No internet permission.
- Transfer logic is unit tested. Checked on a phone.
- Checked on phone.

## [1.72.1-beta] - 2026-12-28

- Fixed: leaving a folder while a file was moving, undoing a skip and a list refresh mid-move could upset the Swipe clean-up queue.
- Fixed: sorting the top level of phone storage showed "0" as the title.
- Checked on phone.

## [1.72.0-beta] - 2026-12-28

- Changed: Export is solid white with black text, with no gradient.
- Changed: light and volume share one pill in the middle of the players. The audio player uses blue, then green above 100%.
- Checked on phone.

## [1.71.1-beta] - 2026-12-28

- Changed: the video editor play button is flat and solid, like the player's.
- Changed: the file name on delete sheets is plain text.
- Checked on phone.

## [1.71.0-beta] - 2026-12-28

- Added: delete sheets say when a folder is empty, how many files are inside and how many changed in the last day.
- Changed: no red or rings on delete controls; Cancel is the solid button.
- Changed: Open has its own icon, no longer the Play triangle.
- Checked on phone.

## [1.70.1-beta] - 2026-12-28

- Fixed: tapping a file in Swipe clean-up opens it inside AveFiles, not in another app.
- Fixed: Free space now stays on the summary and shows what was freed, with no late message in Trash.
- Fixed: files deleted or renamed while open leave the queue; folders show a loading line.
- Checked on phone.

## [1.70.0-beta] - 2026-12-28

- Added: Swipe clean-up: swipe up to skip for now, sort order, kept files are remembered, screen stays on, TalkBack actions.
- Changed: smoother stage transitions, buttons respond to the drag, reduced motion is respected.
- Fixed: README version, which failed the project check, and a name clash in the new tool.
- Checked on phone.

## [1.69.0-beta] - 2026-12-28

- Added: Swipe clean-up under Tools. Swipe left to trash, right to keep, with Undo and the space to free.
- Checked on phone.

## [1.68.0-beta] - 2026-12-28

- Added: coloured tags for files and folders, from the selection menu, file menus, viewers, players and Details.
- Added: Tags and searches page, in the side menu and under Tools.
- Added: saved searches from Search and from the folder search bar.
- Added: search filters for tags and time changed; a word such as .pdf finds that file type.
- Tags follow rename, move, Trash, restore, Hide, folder rules and Organise. Favourites now also follow moves and folder rules.
- Copies start without tags. Changes made by other apps are not followed, and moving into the vault removes tags.
- Checked on phone.

## [1.67.1-beta] - 2026-12-28

- Rule names made by the app, the default ZIP name, sizes and percentages follow the chosen language.
- Checked on phone.

## [1.67.0-beta] - 2026-12-28

- Search matches words in any order, including apps.
- Copies of numbered files count up. ZIPs no longer unpack into a doubled folder.
- Make ZIP suggests a shared name. Folder rules put useful templates first.
- Checked on phone.

## [1.66.1-beta] - 2026-12-28

- Open password ZIPs (AES and ZipCrypto) with a password page.
- Make ZIP: stores already compressed files, remembers choices, warns on a taken name, keeps the screen on.
- Checked on phone.

## [1.66.0-beta] - 2026-12-28

- Make ZIP from a file's menu or a selection: compression level, AES-256 password, progress and cancel.
- Checked on phone.

## [1.65.2-beta] - 2026-12-28

- Fixed: two private icons stopped the build.
- Folder rules: identical copies unticked, select all, duplicate rule, live matches, loop and new-folder hints, dismissed lists stay quiet.
- Checked on phone.

## [1.65.1-beta] - 2026-12-28

- Fixed: the changelog heading that stopped CI.
- Folder rules redesigned: in-app page, round actions, kind buttons, two-tap delete.
- Moves run off the main thread and galleries are told the new paths.
- Checked on phone.

## [1.65.0-beta] - 2026-12-28

- Folder rules under Tools, with templates, preview and undo.
- Checked on phone.

## [1.64.2-beta] - 2026-12-28

- Fixed: the Hindi and Bengali Trash countdown read in the wrong order.
- Fixed: old Turkish subtitle and ZIP text showed wrong letters.
- Fixed: old Chinese text was recognised only when the phone, not just the app, was set to Chinese.
- Checked on phone.

## [1.64.1-beta] - 2026-12-28

- Fixed: the Turkish Trash countdown read in the wrong order, and days showed as "g".
- Fixed: Turkish percentages now read %50.
- Fixed: the sleep timer showed "m" for minutes in every language.
- Fixed: the Russian Save button for several pictures lost its icon.
- Changed: clearer Turkish wording for Set as.
- Checked on phone.

## [1.64.0-beta] - 2026-12-28

- Added: Turkish (Türkçe), in Settings under Language. Phones set to Turkish use it on Device default.
- Added: Turkish privacy page.
- Added: Turkish alphabet order, İ and ı in headings and batch rename.
- Checked on phone.

## [1.63.3-beta] - 2026-12-27

- Fixed: the "Fit picture" page size read as a command in Russian, Hindi, Bengali and Portuguese.
- Fixed: the Bengali wait message after wrong vault passwords was unclear.
- Fixed: names starting with accented letters sorted after Z, and ё still sorted after я in Z to A and some lists.
- Fixed: search now ignores accents.
- Fixed: 1.63.2-beta could read old Portuguese or Chinese subtitle and ZIP text as Russian.
- Checked on phone.

## [1.63.2-beta] - 2026-12-27

- Fixed: subtitles saved in Windows-1251 showed as unreadable letters.
- Fixed: ZIP and CBZ files with CP866 names, as made on Russian Windows, showed broken names or did not open.
- Fixed: ё sorted after я, and searching "е" did not find "ё".
- Checked on phone.

## [1.63.1-beta] - 2026-12-27

- Fixed: Russian Hz, kHz, dB, kbps, bytes and seconds showed in Latin letters.
- Fixed: the skip and timeline seconds use the unit of the language in Bengali, Hindi, Indonesian and Chinese.
- Fixed: the Russian "Next in" countdown had no unit.
- Fixed: Russian PDF margin, detail and max side choices agree with their headings.
- Added: translation checks for units typed into Kotlin and plural forms that lose their number.
- Checked on phone.

## [1.63.0-beta] - 2026-12-27

- Added: Russian (Русский), in Settings under Language. Phones set to Russian use it on Device default.
- Added: Russian privacy page.
- Fixed: in Russian, sizes in file lists and the studios use КБ, МБ and ГБ.
- Checked on a phone. The Russian wording has not been reviewed by a native speaker.
- Checked on phone.

## [1.62.1-beta] - 2026-12-27

- Fixed: Hindi messages that were wrong for one item or for the gender of the word (renamed, put back, moved, saved, deleted, hidden), and "Free" on Home.
- Fixed: the Chinese note after a selected size began with a stray "items" word.
- Fixed: Chinese dates and "time ago" used Traditional characters on a Traditional Chinese phone with Simplified chosen.
- Fixed: app icon shortcuts kept the old words after the phone's language changed.
- Changed: clearer Spanish, Portuguese, Indonesian and Bengali wording, and units on time values.
- Changed: the Spanish, Portuguese and Indonesian privacy pages say the English version prevails, as the others do.
- Changed: British English spells Minimise and Equaliser.
- Checked on a phone. No translation has been reviewed by a native speaker.
- Checked on phone.

## [1.62.0-beta] - 2026-12-27

- Added: Indonesian (Bahasa Indonesia), in Settings under Language. Phones set to Indonesian use it on Device default, whether they report `in` or `id`.
- Fixed: "photo", "reversed" and "muted" on the video timeline were English in every language.
- Fixed: speed values and the subtitle delay buttons use the language's decimal mark.
- Added: translation checks for folders Android does not load, lost short button words, single typed words and unformatted speeds.
- Checked on a phone. The Indonesian wording has not been reviewed by a native speaker.
- Checked on phone.

## [1.61.2-beta] - 2026-12-27

- Fixed: "1 file, encrypted" in the vault and "8D spin" in the audio editor were English in every language.
- Fixed: Chinese used two words for the vault; Hindi vault and file messages read wrongly for one item.
- Fixed: kHz values use the language's decimal mark.
- Changed: two credit names no longer contain the English word "and".
- Added: a translation check for English that starts with a digit.
- Checked on phone.

## [1.61.1-beta] - 2026-12-27

- Fixed: a Spanish volume note broke Android lint, which stopped the CI and Release builds.
- Changed: clearer Spanish for connected drives, the vault’s empty page, device language, custom choices, settings and the video timeline hint.
- Added: a translation check for percent signs that read as format codes.
- Lint and the APK build have not been run on this change.
- Checked on phone.

## [1.61.0-beta] - 2026-12-27

- Added: Spanish (Español), in Settings under Language. Phones set to any Spanish use it on Device default.
- Fixed: a Chinese note in Similar photos showed "{0}" before the file name.
- Fixed: the photo editor's Fit button had the wrong icon in every language but English.
- Fixed: a Portuguese message about unfinished items ended with ".)".
- Added: translation checks for leftover template marks and lost trailing spaces.
- Checked on a phone. The Spanish wording has not been reviewed by a native speaker.
- Checked on phone.

## [1.60.3-beta] - 2026-12-27

- Fixed: the storage widget redraws when the phone's language changes.
- Checked on phone.

## [1.60.2-beta] - 2026-12-27

- Fixed: file names in rare cases follow the app language: locked and unlocked PDF copies, saved video frames, shared files and ZIPs with no name, and recovered items.
- Added: a translation check for English stand-in names.
- Checked on phone.

## [1.60.1-beta] - 2026-12-27

- Fixed: Portuguese messages that could read wrongly for one item or for a feminine word (deleted, skipped, restored, saved, connected, hidden).
- Fixed: the PDF margin and detail choices agree in gender, and two "Keep going" buttons no longer say "processing".
- Checked on phone.

## [1.60.0-beta] - 2026-12-27

- Added: Portuguese, Brazil (Português), in Settings under Language. Phones set to any Portuguese use it on Device default.
- Checked on a phone. The wording has not been reviewed by a native speaker.
- Checked on phone.

## [1.59.2-beta] - 2026-12-27

- Fixed: words added to saved file names (copy, edited, new, clean, picture) and the default PDF name follow the app language.
- Fixed: the language list sorts by the app language's rules.
- Fixed: punctuation in a Bengali JSON error, and a Chinese rename button that said files for items.
- Added: checks for leftover English, missing plural forms, untranslated core errors and English in file names.
- Added: a list of earlier translation mistakes in docs/TRANSLATING.md.
- Checked on phone.

## [1.59.1-beta] - 2026-12-27

- Fixed: spaces in some messages were lost in every language ("Keeping" ran into the file name).
- Fixed: the open source licences screen and privacy policy follow Bengali, Hindi and Chinese. Licence texts stay in English.
- Fixed: the unplayable audio message, widget sizes and PDF errors follow the app language.
- Fixed: the Chinese "All" button in Trash, and some Bengali wording.
- Added: translation checks for lost spaces, wrong icons, the privacy policy and numbers written without a language.
- Checked on phone.

## [1.59.0-beta] - 2026-12-27

- Added: Bengali (বাংলা), in Settings under Language. Phones set to Bengali use it on Device default.
- Changed: numbers stay as 0-9 in Bengali, including dates, times and sizes.
- Fixed: the Home "used" label is not letter spaced in Bengali, and OTG drives are recognised on Bengali phones.
- Checked on phone.

## [1.58.0-beta] - 2026-12-27

- Added: a Coming soon panel in Settings under Language, listing Spanish, Portuguese (Brazil), Indonesian, Bengali, Swahili, Turkish, Vietnamese, Russian, Italian, German, French and Thai. They cannot be chosen yet.
- Checked on phone.

## [1.57.3-beta] - 2026-12-27

- Fixed: file dates, date headings and "time ago" text followed the phone's language instead of the app's.
- Fixed: rename date options kept the old language after switching.
- Fixed: the unreadable Markdown message is translated.
- Fixed: the date, rename and Markdown fixes above apply to Simplified Chinese as well as Hindi.
- Fixed: the Chinese message for a move that changed nothing was garbled.
- Fixed: Chinese labels that shared one word (such as Off and Close, or Trim and Crop) could get the wrong icon.
- Checked on phone.

## [1.57.2-beta] - 2026-12-27

- Fixed: Hindi wording for moves that changed nothing, rename and move counts, the next video countdown and several labels that shared one word.
- Fixed: equalizer preset names and "Cannot create" or "Cannot read" errors now follow the app language.
- Fixed: OTG drives could show as a memory card on Hindi or Chinese phones, or when the drive has its own name.
- Fixed: the playback notification and storage widget now use the language chosen in the app.
- Fixed: JSON error messages in the text editor are translated.
- Fixed: the Hindi "used" label on Home is no longer letter spaced, and long words under icons can use two lines.
- Checked on phone.

## [1.57.1-beta] - 2026-12-27

- Fixed: missing or wrong icons on buttons and chips in Hindi and Simplified Chinese.
- Fixed: long button words, photo details, video size, failed rename count, widget name and track language names now follow the app language.
- Checked on phone.

## [1.57.0-beta] - 2026-12-27

- Added: Hindi, in Settings under Language. Phones set to Hindi use it on Device default.
- Checked on phone.

## [1.56.2-beta] - 2026-12-27

- Changed: new rounder Like and Liked hand with a cuff button, everywhere it appears, including the launcher shortcut.
- Changed: Liked is blue in every menu, and documents now say Like and Liked like the rest of the app.
- Checked on phone.

## [1.56.1-beta] - 2026-12-27

- Fixed: package references after the rename now use imports, so local names cannot shadow them.
- Checked on phone.

## [1.56.0-beta] - 2026-12-27

- Renamed Aveonix to AveFiles, with the app ID app.avefiles. It installs as a new app.
- Checked on phone.

## [1.55.0-beta] - 2026-12-27

- Changing theme is animated: a sunrise for Light, a moonrise for Dark and lights out for Black.
- Checked on phone.

## [1.54.6-beta] - 2026-12-26

- Fixed: build error in the text editor introduced in 1.54.5-beta.
- Checked on phone.

## [1.54.5-beta] - 2026-12-26

- Fixed: more Simplified Chinese text, missing button icons in Chinese, and selecting installed or older APKs in Chinese.
- Checked on phone.

## [1.54.4-beta] - 2026-12-26

- Fixed: the app failed to build in 1.54.3-beta (syntax error in Organise Downloads).
- Checked on phone.

## [1.54.3-beta] - 2026-12-26

- Fixed: picture export on Auto, the Flat equalizer preset and the Other group in Organise when the app is in Chinese.
- Fixed: "1 files" and "1 items" wording.
- Checked on phone.

## [1.54.2-beta] - 2026-12-26

- "APK files", "SORT BY", storage labels and file counts are now translated.
- The password eye no longer has words under it.
- Redesigned README.
- Checked on phone.

## [1.54.1-beta] - 2026-12-26

- Simplified Chinese (简体中文) in Settings > Language, and used automatically on Simplified Chinese phones.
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
- Checked on phone.

## [1.54.0-beta] - 2026-12-26

- English (United States) added. Choosing it changes the app to American spelling.
- Device default uses American English on phones set to it, otherwise British.
- Language page has a search field and lists languages alphabetically.
- Checked on phone.

## [1.53.0-beta] - 2026-12-26

- Downloads no longer shows Play all, Playlists or History.
- Playlists have their own icon everywhere; audio tracks use a music note; History has a clock.
- Settings has a Language page: Device default (selected on a new install) or English (United Kingdom), with its flag.
- Open source licences lists everything the app ships, including autolink-java, Guava, JSpecify, fonts and PDF text data.
- Checked on phone.

## [1.52.0-beta] - 2026-12-26

- The video player's lock also holds the screen rotation.
- Audio track and Mute have different icons.
- Fixed: the message after Save this frame now appears.
- Set as uses a bell and says which sound was set.
- Tools: plain black and white circles, no gradients.
- Audio buttons no longer include Shuffle.
- Removed unused code, imports, icons and strings.
- Checked on phone.

## [1.51.1-beta] - 2026-12-26

- Storage ring liquid: whitish on dark themes, blue on light.
- Checked on phone.

## [1.51.0-beta] - 2026-12-26

- Fixed: in the video player, Delete, Info and messages now show in the player.
- Fixed: a deleted song or video no longer keeps playing.
- Move to vault and Play as audio from the player bring the app forward.
- Lighter black behind the player's seek, speed and unlock signs.
- Home storage ring: black liquid, with figures that turn white under the water.
- Checked on phone.

## [1.50.1-beta] - 2026-12-26

- Fixed: a lint error in Set as that stopped the 1.50.0-beta build.
- Checked on phone.

## [1.50.0-beta] - 2026-12-26

- Clean up, Reclaim space and Duplicates: flat rows, no tinted blocks, shorter paths.
- Fixed: New window opens a second window again.
- Browse sorting no longer splits the list into headings.
- Folders come first in Favorites, search and Trash too.
- Set as for pictures (contact or profile photo, wallpaper).
- The confirm tick has no word under it.
- Messages are only as wide as their words and sit lower.
- Fixed: the scroll handle reaches the last item.
- Checked on phone.

## [1.49.0-beta] - 2026-12-26

- Home cards for recent pictures and videos show as soon as the app opens.
- Videos keep their place when moving between full screen, the in-app window and Picture-in-Picture.
- "Mini window" switch in the video menu; off hides PiP and the in-app window.
- In-app window: outward arrows without a word.
- Top bars show icons without words.
- Headings for name and type sorting, and for dates while browsing.
- Folder sizes off by default.
- Extra volume starts at 100% and can be raised to 200%.
- Better icons on the privacy page.
- Checked on phone.

## [1.48.0-beta] - 2026-12-26

- Import audio tracks and subtitles from inside Aveonix; more subtitle formats, position and background.
- Set audio as ringtone, message tone or alarm.
- Other apps can pick files from Aveonix.
- Folder sizes on by default; fixes for videos restarting.
- Checked on phone.

## [1.41.0-beta] - 2026-12-25

- Photo editor: Cut out removes plain backgrounds on the phone, with erase and bring back brushes.
- The + beside Settings in the drawer is gone.
- Checked on phone.

## [1.40.0-beta] - 2026-12-25

- Audio editor (first version): trim on a waveform, preview, fade, volume, save as a new M4A.
- Arrows, lines, boxes and ovals stay adjustable, with remove, turn and resize corners.
- Duplicate results show picture thumbnails.
- Checked on phone.

## [1.39.0-beta] - 2026-12-25

- Hidden files is a new full page with select all, unhide several and an empty state.
- Duplicates uses flat tabs. Tools page is titled Tools.
- Outlined play icons in menus, new Save copy pill, icons in place of symbols in the editor.
- Checked on phone.

## [1.38.0-beta] - 2026-12-25

- Photo editor: pinch, drag and corner handle to resize and turn text and stickers; pinch to zoom.
- Text styles, fonts, multiple lines; stickers; frame styles with live previews and captions.
- New pens (neon, dashed, solid box, eraser), pen opacity, auto enhance, exposure, hue, grain, more filters.
- New editor icons. Checked on a phone.
- Checked on phone.

## [1.37.0-beta] - 2026-12-25

- Photo editor rebuilt: adjust, filters, draw, shapes, pixelate, text, frame, export, undo.
- Tools page is a searchable grid with the photo editor.
- Checked on phone.

## [1.36.1-beta] - 2026-12-25

- Paused music no longer keeps Aveonix in the active apps list.
- Checked on phone.

## [1.36.0-beta] - 2026-12-25

- Markdown preview with GitHub-style tables, task lists, images and links.
- Online images are not loaded: the app has no internet permission.
- Checked on phone.

## [1.35.0-beta] - 2026-12-25

- PDF: open protected files, set or remove a password on a copy.
- Word, Excel and PowerPoint keep much of their layout.
- Scroll or swipe, day/sepia/night, resume position.
- Checked on phone.

## [1.34.0-beta] - 2026-12-25

- Hide files and folders; Hidden files under Tools.
- Built-in viewing for PDF, DOCX, XLSX, PPTX, OpenDocument, EPUB and CBZ.
- Checked on phone.

## [1.33.0-beta] - 2026-12-25

- Aveonix appears in "Open with" for images, video, audio, text, zip and APK.
- Many more file types are recognised.
- Trashed files are disguised (names and file edges) until restored.
- Checked on phone.

## [1.32.1-beta] - 2026-12-25

### Added
- Screenshots, screen recording and the recent-apps preview are blocked inside the unlocked vault only.
- Checked on phone.

## [1.32.0-beta] - 2026-12-25

### Added
- Files can be moved into the vault from every "Move to vault" menu, or added from inside it. Names and contents are encrypted.
- Vault categories with search, sort, grid, select, move out, rename, info and permanent delete.
- Viewing inside the vault: pictures, video, audio, PDF and text.
- Change password. Wrong passwords are slowed down.

### Changed
- Password length is 4 to 32 characters. Eye icon instead of Show and Hide.

### Fixed
- A dragged message could freeze half off the screen.
- Checked on phone.

## [1.31.1-beta] - 2026-12-25

### Changed
- Resetting the vault asks for fingerprint, face or the phone's lock, then a held press. No typing.

### Fixed
- Build error in the shredding message.
- Checked on phone.

## [1.31.0-beta] - 2026-12-25

### Added
- Vault introduction, 8 to 12 character password, lock page and reset (under Settings). Files cannot be moved in yet.

### Changed
- Messages appear without animation, flick off sideways and shred when they time out.
- Browse shows "Internal" or "External" large with "Storage" below; the Home button is gone.
- About and privacy sits above the theme switch.
- Checked on phone.

## [1.30.0-beta] - 2026-12-25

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
- Checked on phone.

## [1.29.0-beta] - 2026-12-25

### Fixed
- Chosen options are marked and remembered: equalizer preset, speeds, sorting, layouts and repeat.
- Checked on phone.

## [1.28.0-beta] - 2026-12-25

### Added
- Compact windows for apps, APK files and archives.

### Changed
- Category pages have their controls at the top. White text and icons on dark themes. Progress shows mid-screen.

### Fixed
- Usage access is detected on return.
- Checked on phone.

## [1.27.0-beta] - 2026-12-25

### Added
- Reclaim space: safe-to-remove files in one list.

### Changed
- Browse uses pure white text and icons on dark themes.
- Checked on phone.

## [1.26.0-beta] - 2026-12-25

### Added
- Apps page with Installed and APK files tabs, options, multi-select and system files.
- Similar photos, more clean-up rules.

### Changed
- Exact sizes, including installed apps (needs Usage access). New permissions for the Apps page.
- Checked on phone.

## [1.25.0-beta] - 2026-12-24

### Added
- Find duplicates and Clean up.

### Changed
- Flat Storage page with a back button. Tools opens the two new tools.
- Checked on phone.

## [1.24.1-beta] - 2026-12-24

### Changed
- Simpler App lock page without cards.
- Checked on phone.

## [1.24.0-beta] - 2026-12-24

### Changed
- App lock has its own drawer row and a redesigned page. It uses the phone's unlock in place of an Aveonix PIN.
- Screenshots and the recent-apps preview work again.
- Checked on phone.

## [1.23.0-beta] - 2026-12-24

### Added
- App lock: PIN, fingerprint, delay, hidden recent-apps preview, scrambled keypad, wait after wrong tries and a notice about them.
- Privacy and security page in Settings; Lock now in the drawer. New permission: USE_BIOMETRIC.
- Checked on phone.

## [1.22.0-beta] - 2026-12-24

### Changed
- New Trash screen: time left and deletion date, sorting, batch selection, details and confirmation before anything is removed for good.

### Added
- Auto-delete after 30 days, adjustable from 1 to 90. Trash can be turned off.
- Restart the countdown for chosen items; clearing animation.
- Checked on phone.

## [1.21.0-beta] - 2026-12-24

### Added
- Photo editor: crop, turn, mirror, light, looks and resize. Edits are saved as a copy.

### Changed
- Slideshow moved into the viewer menu; previous, next and fill buttons removed.
- Rotate button icon is an outline phone; the locked video shows an open lock.
- More space under the search field.
- Checked on phone.

## [1.20.0-beta] - 2026-12-24

### Added
- Image viewer: pinch zoom, pan, rotate, fit and fill, slideshow, animated images, like, share, info, copy, move and delete.

### Changed
- A liked file shows a filled icon and "Liked" instead of "Remove like".
- Checked on phone.

## [1.19.0-beta] - 2026-12-24

### Added
- Video player: gestures, scrub preview, resume, speed 0.25x to 3x, hold for 2x.
- SRT and VTT subtitles with delay and text style, audio track choice.
- Fit, fill, stretch, 16:9, 4:3, original, zoom, move, rotate; orientation and screen lock.
- Floating window that drags and resizes, Picture-in-Picture, A-B repeat, sleep timer.
- Equalizer for video, play as audio, save frame, Continue watching, progress on thumbnails.
- Checked on phone.

## [1.18.0-beta] - 2026-12-24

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
- Checked on phone.

## [1.17.0-beta] - 2026-12-24

### Changed
- New logo without the letter, white icon background, logo-only splash and notification icon.
- Checked on phone.

## [1.16.0-beta] - 2026-12-24

### Changed
- Selection actions are icons at the top right with a menu.
- Checked on phone.

## [1.15.0-beta] - 2026-12-24

### Changed
- Sharper icons, plain blue player, smoother seeking and repeated 10 second taps.
- Selection actions and row menu on collection pages.
- Checked on phone.

## [1.14.0-beta] - 2026-12-24

### Changed
- Sharper, cleaner icons (Lucide shapes).
- Checked on phone.

## [1.13.0-beta] - 2026-12-24

### Changed
- Music cover art, song transitions, side seek hints, draggable seek bar.
- Songs open the full player; closing the floating card keeps music playing.
- Player menu for file actions; favorites are now likes.
- Checked on phone.

## [1.12.0-beta] - 2026-12-24

### Added
- Shuffle, repeat, swipe to change song, swipe for volume, double tap for 10 seconds.
- Floating player: spinning disc, hold and drag to move. Cover art fallbacks.
- Checked on phone.

## [1.11.0-beta] - 2026-12-24

### Added
- Background playback with Android media card, lock-screen and headset controls.
- New floating player and full player with cover art, queue, speed and sleep timer.
- Checked on phone.

## [1.10.0-beta] - 2026-12-24

### Changed
- Roadmap restructured into milestones, separate from release numbers.
- Version lines in the docs now match the app.

Releases between 1.2.0-beta and 1.10.0-beta were not logged.
- Checked on phone.

## [1.2.0-beta] - 2026-12-24

### Changed
- New Home, drawer, floating toolbar and file pages using Material 3 Expressive.
- Dark theme is now slate instead of pure black.
- Checked on phone.

## [1.1.1-beta] - 2026-12-24

- Collection pages with folder tabs, date sections, sort, zoomable grid and selection actions.
- Checked on phone.

## [1.1.0-beta] - 2026-12-24

- Collections open as real pages and load from one shared scan. In-app audio player with queue, speed and morphing shape.
- Checked on phone.

## [1.0.0-beta] - 2026-12-24

- Text preview, double-tap image zoom, accent colors, new drawer, round orb, cards animate on touch.
- Checked on phone.

## [0.6.0-beta] - 2026-12-24

- Batch rename with preview. Particle orb, floating category cards, drawer fix.
- Checked on phone.

## [0.5.0-beta] - 2026-12-24

- Favorites, recent files, hidden file toggle, details. Swipe-away messages, storage orb, layered drawer.
- Checked on phone.

## [0.4.0-beta] - 2026-12-24

- Search, sort, filters, grid view, thumbnails, image, video and audio preview. New Home gauge and compact rows.
- Checked on phone.

## [0.3.0-beta] - 2026-12-24

- Trash with restore, undo for delete and move, pause, name-clash prompt, liquid progress and ember burst.
- Checked on phone.

## [0.2.0-beta] - 2026-12-24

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
- Checked on phone.

## [0.1.0-beta] - 2026-12-24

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
- Checked on phone.
