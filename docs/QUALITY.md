# Quality

## Automatic (every push)

| Gate | Catches |
|---|---|
| `projectChecks` | Version mismatch, new permissions, Android code in `core`, extra springs, emoji icons, TODO markers, signing keys |
| `:core:test` | Ordering, file kinds, folder reading, folder stack, size formatting |
| `:app:lintDebug` | Android API misuse |
| `:app:assembleDebug` | It compiles and packages |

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
