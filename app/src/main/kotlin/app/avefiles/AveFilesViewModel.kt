package app.avefiles

import app.avefiles.R
import app.avefiles.Words
import app.avefiles.ui.TextSession
import app.avefiles.ui.screens.releaseNameField

import android.app.Application
import android.media.MediaScannerConnection
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.avefiles.data.AppStats
import app.avefiles.data.Preferences
import app.avefiles.data.Options
import app.avefiles.ui.actions.AudioPage
import app.avefiles.data.StorageAccess
import app.avefiles.data.TagStore
import app.avefiles.core.SavedSearch
import app.avefiles.core.TagBook
import app.avefiles.data.StorageVolumes
import app.avefiles.data.ThemeMode
import app.avefiles.data.Volume
import app.avefiles.core.Hidden
import app.avefiles.core.FileNames
import app.avefiles.core.FileOps
import app.avefiles.core.FolderReader
import app.avefiles.core.NameProblem
import app.avefiles.core.OpProblem
import app.avefiles.core.OpJournal
import app.avefiles.core.Recovery
import app.avefiles.core.OpReport
import app.avefiles.core.FolderResult
import app.avefiles.core.FolderStack
import app.avefiles.core.Trash
import app.avefiles.core.Trashed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import app.avefiles.core.Arrange
import app.avefiles.core.BatchRename
import app.avefiles.core.RenameRule
import app.avefiles.core.RenameState
import app.avefiles.core.FileKinds
import app.avefiles.core.SortOrder
import app.avefiles.core.Zips
import app.avefiles.core.FileEntry
import app.avefiles.core.FileKind
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

enum class Tab { HOME, BROWSE, TOOLS, STORAGE }

/** Pages inside Storage; null is the overview. */
enum class ImageTool { RESIZE, CLEAN }

enum class StoragePage { RECLAIM, DUPLICATES, CLEAN_UP, SIZES, ORGANISE }

/** [count] items left the Trash; [failed] stayed. */
data class TrashDone(val count: Int, val bytes: Long, val restored: Boolean, val failed: Int)

enum class VaultPage { OPEN, RESET }

enum class OpKind { COPY, MOVE, DELETE }

/** Items picked up and waiting to be dropped somewhere. */
data class Carry(val paths: List<String>, val move: Boolean)

/** The name being typed in place, if any. */
sealed interface Editing {
    data object NewFolder : Editing
    data class Rename(val path: String) : Editing
}

data class Busy(val kind: OpKind, val fraction: Float, val label: Int = 0)

sealed interface Notice {
    data class Text(val message: Int) : Notice
    data class Plain(val message: String, val vault: Boolean = false) : Notice
    data class Undo(val message: String, val undo: () -> Unit) : Notice
    data class Finished(val kind: OpKind, val report: OpReport, val undo: (() -> Unit)? = null) : Notice
}

enum class Category(val title: Int, val kind: FileKind) {
    DOWNLOADS(R.string.place_downloads, FileKind.ARCHIVE),
    IMAGES(R.string.only_images, FileKind.IMAGE),
    VIDEOS(R.string.only_videos, FileKind.VIDEO),
    AUDIO(R.string.only_audio, FileKind.AUDIO),
    DOCUMENTS(R.string.only_docs, FileKind.DOCUMENT),
    APPS(R.string.apps, FileKind.APP),
    ARCHIVES(R.string.archives, FileKind.ARCHIVE),
    OTHERS(R.string.others, FileKind.OTHER),
}

class AveFilesViewModel(
    application: Application,
    private val saved: SavedStateHandle,
) : AndroidViewModel(application) {

    private val preferences = Preferences(application)
    val lock = AppLock(application)

    private val journal = OpJournal(File(application.filesDir, "operations"))

    init {
        TagStore.load(application)
        repairInterrupted()
    }

    /** Files whose tag sheet is open. */
    var tagging by mutableStateOf<List<String>?>(null)
    /** The Tags and saved searches page. */
    var tagsOpen by mutableStateOf(false)
    /** The Transfer tool, with what it should open on; an empty source means its first page. */
    var transfer by mutableStateOf<app.avefiles.data.TransferSpec?>(null)
    /** The tag whose files are listed. */
    var collectionTag by mutableStateOf<Long?>(null)
        private set
    /** A saved search waiting for the search page to take it. */
    var pendingSearch by mutableStateOf<SavedSearch?>(null)
    /** A search being named before it is saved. */
    var savingSearch by mutableStateOf<SavedSearch?>(null)

    fun openTags() {
        if (needsAccess()) return
        tagsOpen = true
    }

    fun openTag(id: Long) {
        if (needsAccess()) return
        opening?.cancel()
        clearSelection()
        collectionTag = id
        pageLoading = true
        collection = R.string.tag_page to emptyList()
        opening = viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { TagStore.book.paths(id).map(::File).filter { it.exists() }.map(::entry) }
            if (collectionTag == id && collection?.first == R.string.tag_page) collection = R.string.tag_page to list
            pageLoading = false
        }
    }

    fun runSearch(search: SavedSearch) {
        if (needsAccess()) return
        pendingSearch = search
        openSearch()
    }

    /** Favourites and tags follow their files. */
    fun follow(moves: List<Pair<String, String>>) {
        if (moves.isEmpty()) return
        TagStore.moved(moves)
        followOpen(moves)
        val next = favorites.map { TagBook.follow(it, moves) ?: it }.toSet()
        if (next != favorites) {
            favorites = next
            preferences.favorites = next
        }
    }

    /** Items sent to the vault; their tags are dropped once they have left. */
    private val vaultLeaving = mutableSetOf<String>()

    /** Cleans up after a copy or rename that Android cut off. */
    private fun repairInterrupted() {
        // Listed at once, so nothing started from now on can be mistaken for a leftover.
        val folders = journal.interrupted().filter { File(it).isDirectory }
        val broken = folders.flatMap { Recovery.leftovers(File(it)) }
        viewModelScope.launch {
            val repaired = withContext(Dispatchers.IO) { broken.count { Recovery.repair(it, app.avefiles.Words.of(app.avefiles.R.string.z_c11)) } }
            folders.filter { Recovery.leftovers(File(it)).isEmpty() }.forEach(journal::forget)
            if (repaired > 0) show(R.string.repaired)
        }
    }

    private fun <T> journaled(folder: String, work: () -> T): T {
        journal.begin(folder)
        try {
            return work()
        } finally {
            journal.end(folder)
        }
    }

    var themeMode by mutableStateOf(preferences.themeMode)
        private set
    var amoled by mutableStateOf(preferences.amoled)
        private set
    var followPhone by mutableStateOf(preferences.followPhone)
        private set
    var reduceMotion by mutableStateOf(preferences.reduceMotion)
        private set

    /** Null until the first check, so the permission screen never flashes. */
    var hasAccess by mutableStateOf<Boolean?>(null)
        private set
    var askedForAccess by mutableStateOf(saved.get<Boolean>(KEY_ASKED) ?: false)
        private set

    var tab by mutableStateOf(Tab.entries[saved.get<Int>(KEY_TAB) ?: startTab()])
        private set
    var volumes by mutableStateOf(emptyList<Volume>())
        private set

    /** Null until a storage root is known. */
    var stack by mutableStateOf(restoreStack())
        private set

    /** A missing key means the folder is still loading. */
    val listings = mutableStateMapOf<String, FolderResult>()
    private val scrollStates = mutableMapOf<String, LazyGridState>()
    private val loading = mutableMapOf<String, Job>()

    fun scrollState(path: String): LazyGridState = scrollStates.getOrPut(path) { LazyGridState() }

    /** Called on every resume: access and folder contents may have changed outside the app. */
    fun refresh() {
        val granted = StorageAccess.isGranted(getApplication())
        hasAccess = granted
        if (!granted) {
            if (tab == Tab.BROWSE || tab == Tab.STORAGE) select(Tab.HOME)
            return
        }
        askingAccess = false
        folderBytes.clear()
        revision++
        measureApps()
        viewModelScope.launch {
            volumes = withContext(Dispatchers.IO) { StorageVolumes.list(getApplication()) }
            sweepTrash()
            val open = stack?.takeIf { File(it.current.path).exists() } ?: lastStack()
                ?: volumes.firstOrNull()?.let { FolderStack.at(it.path) } ?: return@launch
            updateStack(open)
            open.levels.forEach { load(it.path) }
            // Read ahead, so Home, the category pages and storage roots are ready before they are opened.
            volumes.filter { it.path != open.current.path }.forEach { load(it.path) }
            countCategories()
        }
    }

    fun onAccessRequested() {
        askedForAccess = true
        saved[KEY_ASKED] = true
    }

    /** Changes whenever folders may have changed, so summaries are read again. */
    var revision by mutableStateOf(0)
        private set

    var selection by mutableStateOf(emptySet<String>())
        private set
    var carry by mutableStateOf<Carry?>(null)
        private set
    var editing by mutableStateOf<Editing?>(null)
        private set
    var editError by mutableStateOf<Int?>(null)
        private set
    /** Counts name rows, so that a new one never restores what was typed into the last. */
    var editSession = 0
        private set
    var confirmingDelete by mutableStateOf(false)
        private set
    var busy by mutableStateOf<Busy?>(null)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set
    private var cancelFlag = AtomicBoolean(false)
    /** A delete shows its panel only once it has taken long enough to need one. */
    var deletePanel by mutableStateOf(false)
        private set
    /** Whether the next burst comes out of that panel, in the middle. */
    var burstCentre by mutableStateOf(false)
        private set

    var query by mutableStateOf("")
        private set
    private val choices = application.getSharedPreferences("choices", 0)
    private var sortState by mutableStateOf(SortOrder.entries.getOrElse(choices.getInt("sort_order", 0)) { SortOrder.NAME_AZ })
    var sort: SortOrder
        get() = sortState
        set(value) {
            if (value != sortState) sortTurn++
            sortState = value
            choices.edit().putInt("sort_order", value.ordinal).apply()
        }
    /** Goes up with every new sort, so lists start again from the top. */
    var sortTurn by mutableStateOf(0)
        private set
    private var onlyState by mutableStateOf<FileKind?>(null)
    var only: FileKind?
        get() = onlyState
        set(value) {
            // The row being renamed may be filtered away.
            if (value != onlyState && editing is Editing.Rename) stopEditing()
            onlyState = value
        }
    /** Words.of(R.string.m_83_not_now) was chosen, so the app opens without file access from then on. */
    var skippedAccess by mutableStateOf(choices.getBoolean("access_later", false))
        private set
    /** The access page is up because something that needs files was tapped. */
    var askingAccess by mutableStateOf(false)

    fun accessLater() {
        askingAccess = false
        skippedAccess = true
        choices.edit().putBoolean("access_later", true).apply()
    }

    /** True, and asks, when files are still out of reach. */
    fun needsAccess(): Boolean {
        if (hasAccess != false) return false
        askingAccess = true
        return true
    }
    private var gridState by mutableStateOf(choices.getBoolean("grid", false))
    var grid: Boolean
        get() = gridState
        set(value) {
            gridState = value
            choices.edit().putBoolean("grid", value).apply()
        }
    private var previewing by mutableStateOf<Pair<List<FileEntry>, Int>?>(null)
    /** Videos go to the video player; everything else opens in the preview. */
    var preview: Pair<List<FileEntry>, Int>?
        get() = previewing
        set(value) {
            if (value?.first?.getOrNull(value.second)?.kind == FileKind.VIDEO) video.open(value.first, value.second)
            else previewing = value
        }
    private var found by mutableStateOf(emptyList<FileEntry>())
    private var searching: Job? = null

    /** Reads kinds, sizes and days out of a search line, in English and in the app's language. */
    fun smart(line: String): app.avefiles.core.SmartQuery {
        fun word(id: Int) = Words.of(id).lowercase(app.avefiles.core.Letters.casing)
        val kinds = mapOf(
            "images" to FileKind.IMAGE, "photos" to FileKind.IMAGE, "videos" to FileKind.VIDEO,
            "audio" to FileKind.AUDIO, "music" to FileKind.AUDIO, "documents" to FileKind.DOCUMENT,
            word(R.string.only_images) to FileKind.IMAGE, word(R.string.only_videos) to FileKind.VIDEO,
            word(R.string.only_audio) to FileKind.AUDIO, word(R.string.only_docs) to FileKind.DOCUMENT,
        )
        val start = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }
        val today = start.timeInMillis
        start.add(java.util.Calendar.DATE, -1)
        val before = start.timeInMillis
        val now = today to Long.MAX_VALUE
        val last = before to today
        val days = mapOf("today" to now, "yesterday" to last, word(R.string.today) to now, word(R.string.yesterday) to last)
        return app.avefiles.core.SmartQuery.read(line, kinds, days)
    }

    /** Searches this folder and everything inside it, up to 200 matches. */
    fun search(text: String) {
        if (editing is Editing.Rename) stopEditing()
        query = text
        found = emptyList()
        searching?.cancel()
        val here = stack?.current?.path ?: return
        if (text.isBlank()) return
        val address = app.avefiles.core.PathText.of(text)
        val bases = listOf(here) + volumes.map { it.path }
        searching = viewModelScope.launch {
            delay(250)
            found = withContext(Dispatchers.IO) {
                // An address narrows the search to its folder, and looks there for the name at its end.
                val scoped = app.avefiles.core.PathText.scoped(text, bases)
                if (scoped == null && address != null) return@withContext emptyList()
                if (scoped != null && scoped.second.isEmpty()) return@withContext emptyList()
                val root = scoped?.first ?: here
                val line = scoped?.second ?: text
                val asked = smart(line)
                fun walk(wanted: (File) -> Boolean) = File(root).walkTopDown().onEnter { it.path == root || !it.name.startsWith('.') }
                    .onEach { ensureActive() }
                    .filter { it.path != root && !it.name.startsWith('.') && wanted(it) }
                    .take(200)
                    .map { FileEntry(it.name, it.path, it.isDirectory, if (it.isFile) it.length() else 0L, it.lastModified(), it.list()?.size) }
                    .toList()
                // Near misses are offered only when nothing matches as typed.
                walk { asked.matches(it.name, it.isDirectory, if (it.isFile) it.length() else 0L, it.lastModified()) }
                    .ifEmpty { walk { app.avefiles.core.Fuzzy.close(line, it.name) } }
            }
        }
    }

    fun shown(entries: List<FileEntry>) = Arrange.apply(if (query.isBlank()) entries else found, sort, only)

    var setAs by mutableStateOf<String?>(null)
    var showSizes by mutableStateOf(preferences.showSizes)
        private set
    /** Folder path to bytes, measured once until the next refresh. */
    val folderBytes = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun chooseShowSizes(show: Boolean) {
        showSizes = show
        preferences.showSizes = show
    }

    var showHidden by mutableStateOf(preferences.showHidden)
        private set
    var favorites by mutableStateOf(preferences.favorites)
        private set
    var details by mutableStateOf<String?>(null)
    var document by mutableStateOf<String?>(null)

    fun hideFiles(paths: List<String>) {
        clearSelection()
        viewModelScope.launch {
            var failed = false
            val touched = withContext(Dispatchers.IO) {
                paths.flatMap { path ->
                    val file = File(path)
                    val files = file.walkTopDown().filter { it.isFile }.map { it.path }.toList()
                    val root = volumes.firstOrNull { path.startsWith(it.path + "/") }
                    val kept = root?.let { Hidden.put(file, File(it.path)) }
                    kept?.let { TagStore.moved(listOf(path to TagStore.stashed(it.box))) }
                    val done = kept != null
                    if (!done) failed = true
                    if (done) files else emptyList()
                }
            }
            changed(OpReport(touched = touched))
            if (failed) show(R.string.hide_failed)
        }
    }

    fun unhide(entry: Trashed, then: () -> Unit) {
        viewModelScope.launch {
            val back = withContext(Dispatchers.IO) {
                Hidden.restore(entry)?.also { TagStore.moved(listOf(TagStore.stashed(entry.box) to it.path)) }
            }
            if (back == null) show(R.string.hide_failed)
            else changed(OpReport(touched = withContext(Dispatchers.IO) { back.walkTopDown().filter { it.isFile }.map { it.path }.toList() }))
            then()
        }
    }
    /** A file another app asked us to open. */
    var incoming by mutableStateOf<android.net.Uri?>(null)
    /** Files another app shared to us. */
    var shared by mutableStateOf(emptyList<android.net.Uri>())
    /** A title and the files under it: favorites or recent. */
    var collection by mutableStateOf<Pair<Int, List<FileEntry>>?>(null)

    fun entry(f: File) =
        FileEntry(f.name, f.path, f.isDirectory, if (f.isFile) f.length() else 0L, f.lastModified(), f.list()?.size)

    fun chooseShowHidden(show: Boolean) {
        showHidden = show
        preferences.showHidden = show
        stopEditing()
        listings.clear()
        stack?.let { load(it.current.path) }
    }

    fun addFavorites(paths: Collection<String>) {
        favorites = favorites + paths
        preferences.favorites = favorites
    }

    fun toggleFavorite(path: String) {
        favorites = if (path in favorites) favorites - path else favorites + path
        preferences.favorites = favorites
        // The Liked page holds a list of its own, so an unliked file has to leave it here.
        val page = collection
        if (page?.first == R.string.drawer_favorites && path !in favorites) {
            collection = page.first to page.second.filterNot { it.path == path }
            selection.filter { it == path }.forEach(::toggle)
            show(R.string.removed_from_liked)
        }
    }

    fun openFavorites() {
        if (needsAccess()) return
        opening?.cancel()
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { favorites.map(::File).filter { it.exists() }.map(::entry) }
            pageLoading = false
            collection = R.string.drawer_favorites to list.sortedWith(compareBy(app.avefiles.core.Letters.order) { it.name })
        }
    }

    var counts by mutableStateOf(emptyMap<Category, Int>())
        private set

    private val snapshot = getApplication<android.app.Application>().getSharedPreferences("home", 0)
    // Last scan's sizes, so Home is filled the moment it opens.
    var sizes by mutableStateOf(Category.entries.filter { snapshot.contains(it.name) }.associateWith { snapshot.getLong(it.name, 0L) })
        private set
    var recents by mutableStateOf(emptyList<FileEntry>())
        private set
    /** The newest few of each category, for the Home previews. */
    var latest by mutableStateOf(savedDeck())
        private set

    /** Last time's pictures and videos, so the Home cards are there before the scan finishes. */
    private fun savedDeck(): Map<Category, List<FileEntry>> = snapshot.getString("deck", "").orEmpty().lineSequence()
        .mapNotNull { line ->
            val part = line.split('\t', limit = 4)
            if (part.size < 4) return@mapNotNull null
            val category = Category.entries.firstOrNull { it.name == part[0] } ?: return@mapNotNull null
            val file = File(part[3])
            if (!file.isFile) return@mapNotNull null
            category to FileEntry(file.name, file.path, false, part[2].toLongOrNull() ?: 0L, part[1].toLongOrNull() ?: 0L, null)
        }
        .groupBy({ it.first }, { it.second })

    private fun saveDeck(all: Map<Category, List<FileEntry>>) {
        val lines = all.filterKeys { it == Category.IMAGES || it == Category.VIDEOS }.flatMap { (category, list) ->
            list.map { "${category.name}\t${it.modified}\t${it.size}\t${it.path}" }
        }
        snapshot.edit().putString("deck", lines.joinToString("\n")).apply()
    }

    /** Every file, newest first, with the search field already open. */
    fun openSearch() {
        if (needsAccess()) return
        opening?.cancel()
        collection = R.string.find to emptyList()
        pageLoading = true
        opening = viewModelScope.launch {
            if (index == null) {
                if (scan?.isActive != true) countCategories()
                scan?.join()
            }
            val list = withContext(Dispatchers.IO) {
                index.orEmpty().filterKeys { it != Category.DOWNLOADS }.values.flatten()
                    .mapNotNull { f ->
                        // Only files are indexed, so skip the folder checks that slow a big library down.
                        val changed = f.lastModified()
                        if (changed == 0L) null else FileEntry(f.name, f.path, false, f.length(), changed, null)
                    }
            }
            if (collection?.first == R.string.find) collection = R.string.find to list
            pageLoading = false
        }
    }

    private fun files() = volumes.asSequence()
        .flatMap { v -> File(v.path).walkTopDown().onEnter { !it.name.startsWith('.') && it.name != "Android" } }
        .filter { it.isFile && !it.name.startsWith('.') }

    private fun matches(file: File, category: Category): Boolean {
        val kind = FileKinds.of(file.name)
        return when (category) {
            Category.DOWNLOADS -> file.path.contains("/Download/")
            Category.OTHERS -> kind == FileKind.OTHER
            else -> kind == category.kind
        }
    }

    /** One scan feeds both the counts and the pages, so opening a page is instant. */
    private var index: Map<Category, List<File>>? = null
    private var scan: Job? = null
    var pageLoading by mutableStateOf(false)
        private set
    private var opening: Job? = null

    private val libraryFile = File(application.filesDir, "library.txt")

    private fun group(all: List<File>) = Category.entries.associateWith { c -> all.filter { matches(it, c) } }

    private suspend fun publish(built: Map<Category, List<File>>) {
        val newest = withContext(Dispatchers.IO) { built.mapValues { it.value.take(12).map(::entry) } }
        latest = newest
        saveDeck(newest)
        recents = newest.values.flatten().distinctBy { it.path }.sortedByDescending { it.modified }.take(12)
        index = built
        counts = built.mapValues { it.value.size }
        // An open category page follows the new scan.
        val open = Category.entries.firstOrNull { it.title == collection?.first }
        if (open != null && !pageLoading) {
            val list = withContext(Dispatchers.IO) { built[open].orEmpty().take(3000).map(::entry) }
            if (collection?.first == open.title) collection = open.title to list
        }
    }

    fun countCategories() {
        if (volumes.isEmpty()) return
        scan?.cancel()
        scan = viewModelScope.launch {
            val all = withContext(Dispatchers.IO) {
                files().onEach { ensureActive() }.map { it to it.lastModified() }.toList()
                    .sortedByDescending { it.second }.map { it.first }
            }
            val built = withContext(Dispatchers.IO) { group(all) }
            publish(built)
            val bytes = withContext(Dispatchers.IO) { built.mapValues { list -> list.value.sumOf { it.length() } } }
            sizes = bytes
            snapshot.edit().apply { bytes.forEach { putLong(it.key.name, it.value) } }.apply()
            withContext(Dispatchers.IO) { runCatching { libraryFile.writeText(all.joinToString("\n") { it.path }) } }
        }
    }

    /** Every file of one kind, newest first, from the same scan the pages use. */
    suspend fun filesOf(kind: FileKind): List<FileEntry> {
        if (index == null) {
            if (scan?.isActive != true) countCategories()
            scan?.join()
        }
        val category = Category.entries.first { it != Category.DOWNLOADS && it.kind == kind }
        return withContext(Dispatchers.IO) { index?.get(category).orEmpty().filter { it.exists() }.take(3000).map(::entry) }
    }

    fun openCategory(category: Category) {
        // The Apps page works without file access.
        if (category != Category.APPS && needsAccess()) return
        opening?.cancel()
        collection = category.title to emptyList()
        pageLoading = true
        opening = viewModelScope.launch {
            if (index == null) {
                if (scan?.isActive != true) countCategories()
                scan?.join()
            }
            val list = withContext(Dispatchers.IO) { index?.get(category).orEmpty().filter { it.exists() }.take(3000).map(::entry) }
            if (collection?.first == category.title) collection = category.title to list
            pageLoading = false
        }
    }

    val player = Player.get(application)
    val video = VideoSession(application, player)
    var playerFull by mutableStateOf(false)
    /** The song open in the audio editor. */
    var audioEdit by mutableStateOf<String?>(null)
    var audioPage by mutableStateOf<AudioPage?>(null)

    var renaming by mutableStateOf<List<String>?>(null)

    var imageTool by mutableStateOf<Pair<ImageTool, List<String>>?>(null)

    fun openImages(tool: ImageTool, paths: Collection<String>) {
        clearSelection()
        imageTool = tool to paths.toList()
    }

    fun filesMade(paths: List<String>) = changed(OpReport(touched = paths))

    /** The dock's Browse is the phone's own storage; a drive is opened from its own card. */
    fun openBrowse() {
        select(Tab.BROWSE)
        if (tab != Tab.BROWSE) return
        val own = volumes.firstOrNull { !it.removable }?.path ?: return
        val at = stack?.current?.path
        if (at == null || (at != own && !at.startsWith("$own/"))) browse(own)
    }

    fun showInFolder(file: File) {
        val root = volumes.firstOrNull { file.path.startsWith(it.path) } ?: return
        imageTool = null
        collection = null
        select(Tab.BROWSE)
        browse(root.path, file.parent ?: root.path)
    }

    /** The two files being compared. */
    var comparing by mutableStateOf<List<String>?>(null)

    fun compare(paths: Collection<String>) {
        clearSelection()
        comparing = paths.sorted()
    }

    /** The one file being renamed from a page, viewer or player. */
    private var namingState by mutableStateOf<String?>(null)
    var naming: String?
        get() = namingState
        set(value) {
            if (value == null && namingState != null) releaseNameField()
            namingState = value
        }
    var namingError by mutableStateOf<Int?>(null)

    fun startNaming(path: String) {
        namingError = null
        naming = path
    }

    fun renameOne(name: String) {
        val from = File(naming ?: return)
        val typed = name.trim()
        FileNames.problem(typed)?.let {
            namingError = when (it) {
                NameProblem.EMPTY -> R.string.problem_name_empty
                NameProblem.BAD_CHARACTER -> R.string.problem_name_chars
                NameProblem.RESERVED -> R.string.problem_name_reserved
                NameProblem.TOO_LONG -> R.string.problem_name_long
            }
            return
        }
        val to = File(from.parentFile, typed)
        // A change of capitals only is the same file to shared storage.
        if (to.exists() && !typed.equals(from.name, ignoreCase = true)) {
            namingError = R.string.problem_taken
            return
        }
        naming = null
        clearSelection()
        if (typed != from.name) rename(listOf(from to to), undoable = true)
    }

    /** Lists, queues and viewers that still hold an old path take the new one. */
    private fun followOpen(moves: List<Pair<String, String>>) {
        fun nowPath(path: String) = TagBook.follow(path, moves) ?: path
        fun nowEntry(entry: FileEntry): FileEntry {
            val path = nowPath(entry.path)
            return if (path == entry.path) entry else entry.copy(name = File(path).name, path = path)
        }
        collection?.let { (title, list) -> collection = title to list.map { nowEntry(it) } }
        found = found.map { nowEntry(it) }
        carry?.let { held -> carry = held.copy(paths = held.paths.map { nowPath(it) }) }
        previewing?.let { (list, at) -> previewing = list.map { nowEntry(it) } to at }
        document?.let { document = nowPath(it) }
        details?.let { details = nowPath(it) }
        player.renamed { nowEntry(it) }
        player.library.moved { nowPath(it) }
        video.renamed { nowEntry(it) }
        VideoStore.get(getApplication()).moved { nowPath(it) }
    }

    /** A renamed folder may be one Browse is inside; it stays there under the new name. */
    private fun followStack(moves: List<Pair<String, String>>) {
        val open = stack ?: return
        val levels = open.levels.map { it.copy(path = TagBook.follow(it.path, moves) ?: it.path) }
        if (levels != open.levels) updateStack(FolderStack(levels))
    }

    /** Without what already travels inside another picked folder. */
    private fun topOnly(paths: Collection<String>): List<String> {
        val all = paths.toHashSet()
        return paths.filter { path -> generateSequence(File(path).parentFile) { it.parentFile }.none { it.path in all } }
    }

    fun batchRename(rule: RenameRule) {
        val paths = renaming ?: return
        renaming = null
        clearSelection()
        val moves = BatchRename.plan(paths.map(::File), rule).filter { it.state == RenameState.READY }.map { it.from to it.to }
        rename(moves, undoable = true)
    }

    private fun rename(moves: List<Pair<File, File>>, undoable: Boolean) {
        viewModelScope.launch {
            var touched = emptyList<String>()
            val done = withContext(Dispatchers.IO) {
                val before = moves.flatMap { (from, _) -> from.walkTopDown().map { it.path }.toList() }
                val done = moves.groupBy { it.first.parent.orEmpty() }.flatMap { (folder, list) -> journaled(folder) { BatchRename.apply(list) } }
                touched = before + done.flatMap { (_, to) -> to.walkTopDown().map { it.path }.toList() }
                done
            }
            val renames = done.map { (from, to) -> from.path to to.path }
            follow(renames)
            followStack(renames)
            changed(OpReport(touched = touched))
            val failed = moves.size - done.size
            val text = (if (undoable) Words.of(R.string.m_84_renamed, done.size) else Words.of(R.string.m_85_put_back, done.size)) + if (failed > 0) Words.of(R.string.z_failed, failed.toString()) else ""
            notice = if (undoable && done.isNotEmpty()) Notice.Undo(text) { rename(done.map { (from, to) -> to to from }, undoable = false) }
            else Notice.Plain(text)
        }
    }


    /** The text file being previewed. */

    fun toggle(path: String) {
        selection = if (path in selection) selection - path else selection + path
    }

    fun selectAll() {
        val shown = listings[stack?.current?.path] as? FolderResult.Success ?: return
        selection = shown(shown.entries).map { it.path }.toSet()
    }

    fun clearSelection() {
        selection = emptySet()
        confirmingDelete = false
    }

    fun startCarry(move: Boolean) {
        if (selection.isEmpty()) return
        carry = Carry(topOnly(selection), move)
        clearSelection()
    }

    var paused by mutableStateOf(false)
        private set
    private val pauseFlag = AtomicBoolean(false)
    fun togglePause() {
        paused = !paused
        pauseFlag.set(paused)
    }

    /** Destination waiting for a name-clash answer. */
    var clash by mutableStateOf<String?>(null)
        private set
    fun dismissClash() { clash = null }

    var burst by mutableStateOf(0)
        private set

    /** Plays the deletion animation for something removed outside this model, such as from the vault. */
    fun swallow() {
        burstCentre = false
        burst++
    }

    var trash by mutableStateOf<List<Trashed>?>(null)
        private set

    var trashOn by mutableStateOf(preferences.trashOn)
        private set
    var trashDays by mutableStateOf(preferences.trashDays)
        private set
    /** What the last restore or removal achieved, for the Trash screen to announce. */
    var trashDone by mutableStateOf<TrashDone?>(null)

    private fun allTrash() = volumes.flatMap { Trash.list(File(it.path)) }
    private fun sized() = allTrash().map { e -> e.copy(size = e.item.walkTopDown().filter { it.isFile }.sumOf { it.length() }) }
        .sortedByDescending { it.at }

    /** Removes what has run out of time. Runs when the app or the Trash is opened. */
    private fun sweepTrash() {
        if (busy != null) return
        val days = trashDays
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val old = allTrash().filter { Trash.expired(it, days, now) }
                if (old.isNotEmpty()) purgeExpired(old)
            }
            if (trash != null) trash = withContext(Dispatchers.IO) { sized() }
        }
    }

    private fun purgeExpired(old: List<Trashed>) {
        FileOps.delete(old.map { it.box })
        TagStore.forget(old.filter { !it.box.exists() }.map { TagStore.stashed(it.box) })
    }

    /** True until the list and its sizes have been read. */
    var trashLoading by mutableStateOf(false)
        private set
    private var trashJob: Job? = null
    /** The last list read, so the Trash opens with something to show. */
    private var trashSeen = emptyList<Trashed>()

    fun openTrash() {
        if (needsAccess()) return
        trashJob?.cancel()
        // The page opens on the tap; reading the files follows.
        if (trash == null) trash = trashSeen
        trashLoading = true
        trashJob = viewModelScope.launch {
            val days = trashDays
            val (old, kept) = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                allTrash().partition { Trash.expired(it, days, now) }
            }
            // Names first: adding up folder sizes can take much longer.
            val known = trash.orEmpty().associate { it.box.path to it.size }
            trash = kept.map { it.copy(size = known[it.box.path] ?: 0L) }.sortedByDescending { it.at }
            val full = withContext(Dispatchers.IO) {
                if (old.isNotEmpty() && busy == null) purgeExpired(old)
                kept.map { e ->
                    ensureActive()
                    e.copy(size = e.item.walkTopDown().filter { it.isFile }.sumOf { it.length() })
                }.sortedByDescending { it.at }
            }
            trash = full
            trashSeen = full
            trashLoading = false
        }
    }
    fun closeTrash() {
        trashJob?.cancel()
        trashLoading = false
        trash = null
        trashDone = null
    }

    fun chooseTrash(on: Boolean, days: Int) {
        preferences.trashOn = on
        preferences.trashDays = days
        trashOn = on
        trashDays = preferences.trashDays
        sweepTrash()
    }

    fun keepLonger(entries: List<Trashed>) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { entries.forEach { Trash.stamp(it.box) } }
            if (trash != null) openTrash()
        }
    }

    fun restore(entries: List<Trashed>) {
        if (busy != null) return
        viewModelScope.launch {
            val back = withContext(Dispatchers.IO) {
                entries.mapNotNull { entry ->
                    runCatching { Trash.restore(entry) }.getOrNull()?.also { TagStore.moved(listOf(TagStore.stashed(entry.box) to it.path)) }
                }
            }
            notice = Notice.Text(if (back.size == entries.size) R.string.restored else R.string.problem_failed)
            if (trash != null) {
                val gone = entries.filter { !it.box.exists() }
                trashDone = TrashDone(gone.size, gone.sumOf { it.size }, true, entries.size - gone.size)
            }
            changed(OpReport(touched = back.flatMap { f -> f.walkTopDown().filter { it.isFile }.map { it.path }.toList() }))
            if (trash != null) openTrash()
        }
    }

    fun purge(entries: List<Trashed>) {
        if (busy != null) return
        perform(OpKind.DELETE, onDone = {
            val gone = entries.filter { !it.box.exists() }
            trashDone = TrashDone(gone.size, gone.sumOf { it.size }, false, entries.size - gone.size)
        }) { cancelled, progress ->
            val report = FileOps.delete(entries.map { it.box }, cancelled) { i, n -> progress(i / n.toFloat()) }
            TagStore.forget(entries.filter { !it.box.exists() }.map { TagStore.stashed(it.box) })
            report
        }
    }

    private fun undoMove(pairs: List<Pair<String, String>>) {
        perform(OpKind.MOVE, undoable = false) { cancelled, _ ->
            var done = 0
            var failed = 0
            val touched = mutableListOf<String>()
            val returned = mutableListOf<Pair<String, String>>()
            for ((old, new) in pairs) {
                val from = File(new)
                val to = File(old)
                if (!to.exists() && from.renameTo(to)) {
                    done++
                    touched += listOf(old, new)
                    returned += new to old
                } else {
                    val r = journaled(to.parent.orEmpty()) { FileOps.transfer(listOf(from), to.parentFile!!, true, cancelled) }
                    done += r.done
                    failed += r.failed
                    touched += r.touched
                    returned += r.moved
                }
            }
            OpReport(done = done, failed = failed, touched = touched, moved = returned)
        }
    }

    /** Tags and favourites follow files that Transfer moved. */
    fun followTransfer(moved: List<Pair<String, String>>) = follow(moved)

    fun cancelCarry() {
        carry = null
    }

    fun drop(destination: String, skipClashes: Boolean? = null) {
        var held = carry ?: return
        if (busy != null) return
        val clashing = held.paths.filter {
            val source = File(it)
            source.parent != destination && File(destination, source.name).exists()
        }
        if (clashing.isNotEmpty() && skipClashes == null) {
            clash = destination
            return
        }
        clash = null
        if (skipClashes == true) held = held.copy(paths = held.paths - clashing.toSet())
        carry = null
        stopEditing()
        val kind = if (held.move) OpKind.MOVE else OpKind.COPY
        perform(kind, onDone = { report ->
            // Nothing happened because of where it was dropped: keep holding it.
            if (report.done == 0 && report.problem == OpProblem.INTO_ITSELF) carry = held
            // Show where it went; Back from there returns to where it came from, once.
            val source = File(held.paths.first()).parent
            if (report.done > 0 && !report.cancelled && tab == Tab.BROWSE && source != null && source != destination) {
                if (stack?.current?.path != destination) goTo(destination)
                cameFrom = destination to source
            }
        }) { cancelled, progress ->
            var percent = -1
            journaled(destination) {
                FileOps.transfer(held.paths.map(::File), File(destination), held.move, cancelled) { copied, total ->
                    val now = if (total > 0) (copied * 100 / total).toInt() else 0
                    if (now != percent) {
                        percent = now
                        progress(now / 100f)
                    }
                }
            }
        }
    }

    /** The file whose compact window is open. */
    var quick by mutableStateOf<String?>(null)
    /** The APK file whose app page is open. */
    var apkPage by mutableStateOf<String?>(null)
    var usageAllowed by mutableStateOf(false)
        private set
    /** Installed apps with their data; null without Usage access. */
    var appBytes by mutableStateOf<Long?>(null)
        private set
    private var measuring: Job? = null

    /** Separate from the file scan, so a newly granted switch shows at once. */
    private fun measureApps() {
        usageAllowed = AppStats.allowed(getApplication())
        measuring?.cancel()
        if (!usageAllowed) {
            appBytes = null
            return
        }
        measuring = viewModelScope.launch {
            appBytes = withContext(Dispatchers.IO) { AppStats.totalBytes(getApplication()) }
        }
    }

    var storagePage by mutableStateOf<StoragePage?>(null)
    /** Set when Tools opened Storage; [toolPage] is the page it opened, and Back from there returns. */
    var storageFromTools by mutableStateOf(false)
    var toolPage: StoragePage? = null

    var vaultPage by mutableStateOf<VaultPage?>(null)

    val vault = VaultController(application, viewModelScope) { message, touched ->
        touched.filter { it in favorites && !File(it).exists() }.forEach { toggleFavorite(it) }
        val gone = (vaultLeaving + touched).filter { !File(it).exists() }
        TagStore.forget(gone)
        vaultLeaving.removeAll(gone.toSet())
        notice = Notice.Plain(message, vault = true)
        changed(OpReport(touched = touched))
    }

    /** Every Words.of(R.string.m_86_move_to_vault) comes here. The vault asks for its password first. */
    fun moveToVault(paths: List<String>) {
        if (paths.isEmpty()) return
        fun leaving(path: String) = paths.any { path == it || path.startsWith("$it/") }
        preview = null
        quick = null
        if (video.current?.path?.let(::leaving) == true) {
            PlayerActivity.sendAppFront(getApplication())
            video.close()
        }
        if (player.current?.path?.let(::leaving) == true) player.stop()
        clearSelection()
        vaultPage = VaultPage.OPEN
        // A folder takes what is inside it, so a file ticked there as well is not moved twice.
        val top = paths.filterNot { path -> paths.any { path.startsWith("$it/") } }
        vaultLeaving += top
        vault.queue(top)
    }

    /** The ZIP whose contents are on screen. */
    var archive by mutableStateOf<String?>(null)
    var unlocking by mutableStateOf<String?>(null)
    var zipping by mutableStateOf<List<String>?>(null)

    /** The archive whose destination is being chosen. */
    var extractChoosing by mutableStateOf<String?>(null)
    /** Kept while a password is asked for. */
    private var extractInto: File? = null

    /** Whether [path] sits in the folder that Browse is showing, where "here" means something. */
    fun besideBrowse(path: String) = tab == Tab.BROWSE && collection == null && stack?.current?.path == File(path).parent

    fun extract(path: String, password: CharArray? = null, into: File? = null) {
        if (busy != null) return
        if (password == null) extractInto = into
        val to = extractInto
        if (password == null && app.avefiles.core.ZipLock.locked(File(path))) {
            unlocking = path
            return
        }
        val flag = AtomicBoolean(false)
        cancelFlag = flag
        paused = false
        pauseFlag.set(false)
        busy = Busy(OpKind.COPY, 0f, app.avefiles.R.string.busy_extract)
        val job = app.avefiles.Jobs.begin(getApplication(), app.avefiles.R.string.ui_extract_here) { flag.set(true) }
        viewModelScope.launch {
            val made = withContext(Dispatchers.IO) {
                runCatching {
                    Zips.extract(File(path), {
                        while (pauseFlag.get() && !flag.get()) Thread.sleep(80)
                        flag.get()
                    }, { busy = Busy(OpKind.COPY, it, app.avefiles.R.string.busy_extract); app.avefiles.Jobs.progress(job, it) }, app.avefiles.Words.of(app.avefiles.R.string.name_extracted), password, to)
                }
            }
            app.avefiles.Jobs.end(job, if (flag.get()) null else made.isSuccess)
            busy = null
            if (!flag.get()) {
                if (made.isSuccess && to != null) notice = Notice.Plain(app.avefiles.Words.of(app.avefiles.R.string.extracted_to, to.name))
                else show(if (made.isSuccess) R.string.extracted else R.string.extract_failed)
            }
            changed(OpReport(touched = made.getOrNull().orEmpty().map { it.path }))
        }.invokeOnCompletion { app.avefiles.Jobs.end(job, null) }
    }

    /** Lets a result list use the same delete sheet, Trash and undo as Browse. */
    fun askDelete(paths: Set<String>) {
        selection = paths
        askDelete()
    }

    fun askDelete() {
        confirmingDelete = selection.isNotEmpty()
    }

    fun keepAfterAll() {
        confirmingDelete = false
    }

    fun delete() {
        if (busy != null || !confirmingDelete) return
        val targets = topOnly(selection).map(::File)
        val roots = volumes.map { it.path }
        clearSelection()
        fun gone(path: String) = targets.any { path == it.path || path.startsWith(it.path + "/") }
        // The last video going closes the player, so the app must come forward to offer Undo.
        if (video.current != null && video.queue.all { gone(it.path) }) PlayerActivity.sendAppFront(getApplication())
        video.drop(::gone)
        player.drop(::gone)
        val binned = mutableListOf<Trashed>()
        val keep = trashOn
        val back: (() -> Unit)? = if (keep) ({ restore(binned.toList()) }) else null
        val burstAfter: (OpReport) -> Unit = { report ->
            if (report.done > 0 && !report.cancelled) {
                burstCentre = deletePanel
                burst++
            }
        }
        perform(OpKind.DELETE, onDone = burstAfter, undo = back) { cancelled, progress ->
            val touched = mutableListOf<String>()
            var failed = 0
            var removed = 0
            for ((i, target) in targets.withIndex()) {
                if (cancelled()) break
                if (!keep) {
                    val report = FileOps.delete(listOf(target), cancelled)
                    if (!target.exists()) TagStore.forget(listOf(target.path))
                    removed += report.done
                    failed += report.failed
                    touched += report.touched
                    progress((i + 1f) / targets.size)
                    continue
                }
                val files = target.walkTopDown().filter { it.isFile }.map { it.path }.toList()
                val root = roots.firstOrNull { target.path.startsWith(it + "/") }
                val entry = root?.let { Trash.put(target, File(it)) }
                if (entry == null) failed++ else {
                    TagStore.moved(listOf(target.path to TagStore.stashed(entry.box)))
                    binned += entry
                    touched += files
                }
                progress((i + 1f) / targets.size)
            }
            OpReport(done = binned.size + removed, failed = failed, touched = touched, cancelled = cancelled())
        }
    }

    fun cancelOperation() = stop(cancelFlag)

    /** Frees the screen at once: a stalled drive may not answer for a long time. */
    private fun stop(flag: AtomicBoolean) {
        flag.set(true)
        if (cancelFlag === flag) busy = null
    }

    fun startNewFolder() {
        stopEditing()
        editSession++
        editing = Editing.NewFolder
    }

    fun startRename() {
        val path = selection.singleOrNull() ?: return
        clearSelection()
        stopEditing()
        editSession++
        editing = Editing.Rename(path)
    }

    fun stopEditing() {
        if (editing != null) releaseNameField()
        editing = null
        editError = null
    }

    fun nameChanged() {
        editError = null
    }

    fun commitName(name: String) {
        val current = editing ?: return
        val folder = stack?.current?.path ?: return
        val typed = name.trim()
        val problem = FileNames.problem(typed)
        if (problem != null) {
            editError = when (problem) {
                NameProblem.EMPTY -> R.string.problem_name_empty
                NameProblem.BAD_CHARACTER -> R.string.problem_name_chars
                NameProblem.RESERVED -> R.string.problem_name_reserved
                NameProblem.TOO_LONG -> R.string.problem_name_long
            }
            return
        }
        // Done and the tick pressed together must not run it twice.
        if (committing) return
        committing = true
        val session = editSession
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                try {
                    when (current) {
                        Editing.NewFolder -> FileOps.createFolder(File(folder), typed)
                        is Editing.Rename -> journaled(folder) { FileOps.rename(File(current.path), typed) }
                    }
                } catch (_: Exception) {
                    OpReport(failed = 1, problem = OpProblem.FAILED)
                }
            }
            // The row may have been left, or replaced, while the work ran.
            val open = editing != null && session == editSession
            when (report.problem) {
                null -> {
                    if (open) stopEditing()
                    if (current is Editing.Rename && report.done > 0) {
                        val renames = listOf(current.path to File(File(current.path).parentFile, typed).path)
                        follow(renames)
                        followStack(renames)
                    }
                    changed(report)
                    // While copying or moving, step into the new folder.
                    if (open && current == Editing.NewFolder && carry != null) openFolder(File(folder, typed).path, 0f, 0f)
                }
                OpProblem.NAME_TAKEN -> if (open) editError = R.string.problem_taken else show(R.string.problem_taken)
                else -> {
                    if (open) stopEditing()
                    notice = Notice.Text(R.string.problem_failed)
                }
            }
            committing = false
        }
    }

    private var committing = false

    /** Unsaved text survives the screen being rebuilt. */
    var editor by mutableStateOf<TextSession?>(null)

    fun show(message: Int) {
        notice = Notice.Text(message)
    }

    fun noticeShown() {
        notice = null
    }

    private fun perform(
        kind: OpKind,
        onDone: (OpReport) -> Unit = {},
        undo: (() -> Unit)? = null,
        undoable: Boolean = true,
        work: (isCancelled: () -> Boolean, progress: (Float) -> Unit) -> OpReport,
    ) {
        val flag = AtomicBoolean(false)
        cancelFlag = flag
        paused = false
        pauseFlag.set(false)
        busy = Busy(kind, 0f)
        deletePanel = false
        val reveal = viewModelScope.launch {
            delay(350)
            deletePanel = true
        }
        val title = when (kind) {
            OpKind.COPY -> R.string.busy_copy
            OpKind.MOVE -> R.string.busy_move
            OpKind.DELETE -> R.string.busy_delete
        }
        val job = app.avefiles.Jobs.begin(getApplication(), title) { stop(flag) }
        // Not tied to the screen: a started copy finishes even if the activity closes.
        var shown = 0f
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                try {
                    work({
                        // The copy loop asks often, so waiting here pauses it.
                        while (pauseFlag.get() && !flag.get()) Thread.sleep(80)
                        flag.get()
                    }, { fraction ->
                        // Thousands of updates a second would choke the screen and the notification.
                        if (!flag.get() && cancelFlag === flag && (fraction - shown >= 0.005f || fraction >= 1f)) {
                            shown = fraction
                            busy = Busy(kind, fraction)
                            app.avefiles.Jobs.progress(job, fraction)
                        }
                    })
                } catch (_: Exception) {
                    // A drive pulled out mid-way must end in a message, not close the app.
                    OpReport(failed = 1, problem = OpProblem.FAILED)
                }
            }
            app.avefiles.Jobs.end(job, if (flag.get()) null else report.failed == 0)
            reveal.cancel()
            val panel = kind == OpKind.DELETE && deletePanel
            // Let the ring close before the panel leaves.
            if (panel && !flag.get() && report.done > 0) {
                busy = Busy(kind, 1f)
                delay(500)
            }
            // Another operation may have started while the ring was closing.
            if (cancelFlag === flag) busy = null
            follow(report.moved)
            onDone(report)
            val back = undo ?: report.moved.takeIf { undoable && it.isNotEmpty() }?.let { { undoMove(it) } }
            notice = Notice.Finished(kind, report, back.takeIf { report.done > 0 })
            changed(report)
            if (trash != null) openTrash()
        }.invokeOnCompletion { app.avefiles.Jobs.end(job, null) }
    }

    /** Tells galleries and players about the change, then reads the folders again. */
    private fun changed(report: OpReport) {
        report.touched.chunked(500).forEach {
            MediaScannerConnection.scanFile(getApplication(), it.toTypedArray(), null, null)
        }
        val current = stack?.current?.path
        listings.keys.filter { it != current }.forEach { listings.remove(it) }
        current?.let(::load)
        // Search results and held files that are gone must not linger.
        found = found.filter { File(it.path).exists() }
        carry?.let { held ->
            val left = held.paths.filter { File(it).exists() }
            if (left.size != held.paths.size) carry = if (left.isEmpty()) null else held.copy(paths = left)
        }
        revision++
        refreshVolumes()
    }

    private fun refreshVolumes() {
        viewModelScope.launch {
            volumes = withContext(Dispatchers.IO) { StorageVolumes.list(getApplication()) }
        }
    }

    private fun leaveModes() {
        search("")
        clearSelection()
        stopEditing()
    }

    /** A home screen shortcut waiting for storage to be ready. */
    var shortcut by mutableStateOf<String?>(null)

    fun runShortcut() {
        val id = shortcut ?: return
        if (volumes.isEmpty()) return
        shortcut = null
        // Close whatever was on top, so the chosen page is what shows.
        select(Tab.HOME)
        collection = null
        audioPage = null
        playerFull = false
        trash = null
        when (id) {
            "search" -> openSearch()
            "favorites" -> openFavorites()
            "downloads" -> openCategory(Category.DOWNLOADS)
            "trash" -> openTrash()
            "storage" -> select(Tab.STORAGE)
        }
    }

    fun select(newTab: Tab) {
        if ((newTab == Tab.BROWSE || newTab == Tab.STORAGE) && needsAccess()) return
        leaveModes()
        // Cleared on the way in only: the screen being left is still drawn while it slides out.
        if (newTab == Tab.STORAGE) {
            storagePage = null
            storageFromTools = false
        }
        tagsOpen = false
        transfer = null
        tab = newTab
        saved[KEY_TAB] = newTab.ordinal
    }

    /** Destination to source of the last move or copy. */
    private var cameFrom: Pair<String, String>? = null

    fun openFolder(path: String, originX: Float, originY: Float) {
        val open = stack ?: return
        leaveModes()
        cameFrom = null
        updateStack(open.open(path, originX, originY))
        load(path)
    }

    fun up() {
        val open = stack ?: return
        leaveModes()
        val from = cameFrom
        cameFrom = null
        if (from != null && from.first == open.current.path && File(from.second).isDirectory) return goTo(from.second)
        updateStack(open.up())
        stack?.let { load(it.current.path) }
    }

    fun jumpTo(index: Int) {
        val open = stack ?: return
        leaveModes()
        updateStack(open.jumpTo(index))
        stack?.let { load(it.current.path) }
    }

    /** Start again from a storage root or a shortcut on Home. */
    fun browse(root: String, path: String = root) {
        var open = FolderStack.at(root)
        if (path != root) open = open.open(path)
        updateStack(open)
        load(path)
        select(Tab.BROWSE)
    }

    /** Opens a folder by its full path, with every step above it in the trail. */
    fun goTo(folder: String) {
        val root = volumes.map { it.path }.firstOrNull { folder == it || folder.startsWith("$it/") } ?: return
        var open = FolderStack.at(root)
        var path = root
        folder.removePrefix(root).split('/').filter { it.isNotEmpty() }.forEach {
            path = "$path/$it"
            open = open.open(path)
        }
        collection = null
        select(Tab.BROWSE)
        updateStack(open)
        load(folder)
    }

    fun load(path: String) {
        loading[path]?.cancel()
        loading[path] = viewModelScope.launch {
            val read = withContext(Dispatchers.IO) { FolderReader.read(File(path), showHidden).let { result ->
                    if (result !is FolderResult.Success) result
                    else result.copy(entries = result.entries.filter { it.name != ".avefiles-trash" })
                } }
            // Let go of the name field first if this reading takes its row away.
            val edit = editing
            if (edit != null && stack?.current?.path == path) {
                val lost = read !is FolderResult.Success ||
                    (edit is Editing.Rename && File(edit.path).parent == path && read.entries.none { it.path == edit.path })
                if (lost) stopEditing()
            }
            listings[path] = read
        }
    }

    /** Light or dark, by hand. Choosing stops the app following the phone. */
    fun chooseDark(dark: Boolean) {
        chooseFollowPhone(false)
        paintTheme(dark)
    }

    fun chooseAmoled(on: Boolean) {
        amoled = on
        preferences.amoled = on
        // Switching it on by hand shows it at once, unless the phone is deciding.
        paintTheme(themeMode != ThemeMode.LIGHT || (on && !followPhone))
    }

    fun chooseFollowPhone(on: Boolean) {
        followPhone = on
        preferences.followPhone = on
    }

    /** Called when the phone turns light or dark while the app follows it. */
    fun matchPhone(dark: Boolean) {
        if (followPhone) paintTheme(dark)
    }

    private fun paintTheme(dark: Boolean) {
        val mode = if (!dark) ThemeMode.LIGHT else if (amoled) ThemeMode.BLACK else ThemeMode.DARK
        themeMode = mode
        preferences.themeMode = mode
        player.restyle()
    }

    fun chooseReduceMotion(reduce: Boolean) {
        reduceMotion = reduce
        preferences.reduceMotion = reduce
    }

    private fun updateStack(new: FolderStack) {
        stack = new
        Options.lastFolder = new.current.path
        saved[KEY_PATHS] = ArrayList(new.levels.map { it.path })
    }

    /** Stays within what Settings offers, whatever was saved. */
    private fun startTab() = listOf(Tab.HOME, Tab.BROWSE, Tab.TOOLS).firstOrNull { it.name == Options.startTab }?.ordinal ?: 0

    /** The folder Browse was left in, with the way up to its storage, if that is wanted and still there. */
    private fun lastStack(): FolderStack? {
        if (!Options.reopenFolder) return null
        val last = File(Options.lastFolder)
        val root = volumes.firstOrNull { last.path == it.path || last.path.startsWith(it.path + "/") } ?: return null
        if (!last.isDirectory) return null
        val way = generateSequence(last) { it.parentFile }.takeWhile { it.path != root.path }.toList().asReversed()
        // A hidden folder stays out of sight once hidden files are switched off.
        if (!showHidden && way.any { it.name.startsWith(".") }) return null
        return way.fold(FolderStack.at(root.path)) { open, folder -> open.open(folder.path) }
    }

    private fun restoreStack(): FolderStack? {
        val paths = saved.get<ArrayList<String>>(KEY_PATHS).orEmpty()
        return if (paths.isEmpty()) null else FolderStack(paths.map { FolderStack.Level(it) })
    }

    /** The last scan is shown at once; a new one then catches up quietly. Must stay below the properties it fills. */
    init {
        viewModelScope.launch {
            val built = withContext(Dispatchers.IO) {
                runCatching { group(libraryFile.readLines().map(::File).filter { it.isFile }) }.getOrNull()
            }
            if (built != null && index == null) publish(built)
        }
    }

    override fun onCleared() = video.close()

    private companion object {
        const val KEY_TAB = "tab"
        const val KEY_PATHS = "paths"
        const val KEY_ASKED = "asked"
    }
}
