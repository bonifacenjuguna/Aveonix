# Architecture

Two modules, on purpose. More are added when a feature needs its own boundary (media in 1.1).

```
app  (Android, Compose)  ->  core  (plain Kotlin, no Android)
```

| Part | Role |
|---|---|
| `core/FolderReader` | Reads one folder into sorted `FileEntry` rows, or says why it cannot |
| `core/FolderStack` | Open folders and the screen point each one grew from |
| `core/FileOps` | Create, rename, copy, move, delete; never overwrites |
| `app/ui/actions` | Selection bar, carry stack, delete sheet, progress and messages |
| `app/AveonixViewModel` | Single source of UI state; all disk work on `Dispatchers.IO` |
| `app/data` | Android edges: permission, volumes, preferences, open-with |
| `app/ui/shell` | Drawer, floating bar, launch animation |
| `app/ui/screens` | Home, Browse, Tools, access |
| `app/ui/theme` | Colours and the only three springs |

## Decisions

- **No navigation library yet.** Three tabs and a folder stack are plain state.
- **No dependency injection, no Room yet.** Nothing needs them in 0.1.
- **`java.io.File` with All files access.** The Storage Access Framework arrives where it is needed (USB, 0.6). Google Play reviews this permission before publishing.
- **Own icons.** Small vector paths instead of an icon library.

## Known limits in 0.2

- Copies run while the app process lives. There is no foreground service yet (0.3), so Android may stop a long copy in the background. A stopped copy can leave a hidden `.aveonix-part` item in the destination; the original is untouched.

- Very large folders are read in one pass, including a child count per subfolder. Measure in 0.4 when thumbnails arrive.
- Scroll position is kept while the app is alive, not after Android ends the process.
- A folder changed by another app is picked up when you return to Aveonix or open it again.
