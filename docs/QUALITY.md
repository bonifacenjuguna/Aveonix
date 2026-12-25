# Quality

## Automatic (every push)

| Gate | Catches |
|---|---|
| `projectChecks` | Version mismatch, new permissions, Android code in `core`, extra springs, emoji icons, TODO markers, signing keys |
| `:core:test` | Ordering, file kinds, folder reading, folder stack, size formatting |
| `:app:lintDebug` | Android API misuse |
| `:app:assembleDebug` | It compiles and packages |

## Phone checklist for 1.32 (vault; use copies of files first)

- [ ] The old password still opens the vault
- [ ] Move in from Browse, Audio, the picture viewer and the video player
- [ ] Open a picture, video, song and PDF inside the vault
- [ ] Move out returns the file to its folder
- [ ] Move in a large video, press Home, return; nothing is lost
- [ ] Five wrong passwords make you wait
- [ ] Screenshot fails inside the unlocked vault and works again after leaving it
- [ ] Drag a message a little and let go; it returns

## Phone checklist for 1.19

- [ ] MP4 and MKV play; an unsupported file shows a message
- [ ] Left swipe changes brightness (yellow), right swipe volume (blue), sideways seeks
- [ ] Double tap sides jumps 10 s; middle zooms; hold plays at 2x
- [ ] Reopen a half-watched video; it resumes
- [ ] Matching .srt loads; delay and size work
- [ ] Each display mode, pinch, rotate, lock
- [ ] Shrink, drag, resize, expand, close the floating window
- [ ] Press Home while playing; Picture-in-Picture opens and its buttons work
- [ ] Rotate the phone elsewhere in the app; nothing is lost

## Phone checklist for 1.18

- [ ] Player and floating card look right in Light, Dark and Black
- [ ] Close and reopen the floating card; nothing is clipped
- [ ] Drag the bubble around; a tap still opens the card
- [ ] Create, rename, reorder and delete a playlist; restart and check it stays
- [ ] History lists played songs
- [ ] Equalizer, preset, bass and extra volume change the sound
- [ ] Change speed while playing and while paused
- [ ] Restart the app; recent pictures appear at once
- [ ] Notification cover matches the theme

## Phone checklist for 0.2

- [ ] All titles, names and icons are readable in black and light themes
- [ ] Long-press lifts a row; tapping others adds them
- [ ] Copy, then drag the stack onto a folder; the folder is outlined
- [ ] Move, open another folder, press Drop here
- [ ] Copy into the same folder keeps both
- [ ] Rename selects the name without the extension; a taken name is refused
- [ ] New folder appears where you typed it
- [ ] Releasing the delete button early deletes nothing
- [ ] Cancel a large copy; no partial file remains
- [ ] Share one file, then several

## Phone checklist for 0.1

- [ ] First launch explains why access is needed
- [ ] Refusing shows the "still off" screen; **Try again** works
- [ ] Granting access plays the Deck animation and lists storage
- [ ] Folders unfold from the tapped row and fold back into it
- [ ] Back gesture: drag halfway and return; the folder stays
- [ ] Drawer: open with the menu button, drag it shut; back closes it first
- [ ] Bar shrinks while scrolling and returns when scrolling up
- [ ] Empty folder and `Android/data` show a clear message
- [ ] A photo opens in another app
- [ ] Light, black and system themes; status bar icons stay readable
- [ ] Reduce motion replaces movement with fades
- [ ] Rotate the phone inside a folder; you stay there
- [ ] Largest font size: rows are still readable
- [ ] TalkBack reads the menu button, tabs and rows
