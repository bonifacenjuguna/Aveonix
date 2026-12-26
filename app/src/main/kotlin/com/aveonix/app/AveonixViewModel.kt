package com.aveonix.app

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
import com.aveonix.app.data.AppStats
import com.aveonix.app.data.Preferences
import com.aveonix.app.ui.actions.AudioPage
import com.aveonix.app.data.StorageAccess
import com.aveonix.app.data.StorageVolumes
import com.aveonix.app.data.ThemeMode
import com.aveonix.app.data.Volume
import com.aveonix.core.Hidden
import com.aveonix.core.FileNames
import com.aveonix.core.FileOps
import com.aveonix.core.FolderReader
import com.aveonix.core.NameProblem
import com.aveonix.core.OpProblem
import com.aveonix.core.OpJournal
import com.aveonix.core.Recovery
import com.aveonix.core.OpReport
import com.aveonix.core.FolderResult
import com.aveonix.core.FolderStack
import com.aveonix.core.Trash
import com.aveonix.core.Trashed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import com.aveonix.core.Arrange
import com.aveonix.core.BatchRename
import com.aveonix.core.RenameRule
import com.aveonix.core.RenameState
import com.aveonix.core.FileKinds
import com.aveonix.core.SortOrder
import com.aveonix.core.Zips
import com.aveonix.core.FileEntry
import com.aveonix.core.FileKind
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

enum class Tab { HOME, BROWSE, TOOLS, STORAGE }

/** Pages inside Storage; null is the overview. */
enum class ImageTool { RESIZE, PDF, CLEAN }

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

data class Busy(val kind: OpKind, val fraction: Float)

sealed interface Notice {
    data class Text(val message: Int) : Notice
    data class Plain(val message: String) : Notice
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

class AveonixViewModel(
    application: Application,
    private val saved: SavedStateHandle,
) : AndroidViewModel(application) {

    private val preferences = Preferences(application)
    val lock = AppLock(application)

    private val journal = OpJournal(File(application.filesDir, "operations"))

    init {
        repairInterrupted()
    }

    /** Cleans up after a copy or rename that Android cut off. */
    private fun repairInterrupted() {
        // Listed at once, so nothing started from now on can be mistaken for a leftover.
        val folders = journal.interrupted().filter { File(it).isDirectory }
        val broken = folders.flatMap { Recovery.leftovers(File(it)) }
        viewModelScope.launch {
            val repaired = withContext(Dispatchers.IO) { broken.count { Recovery.repair(it) } }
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
    var reduceMotion by mutableStateOf(preferences.reduceMotion)
        private set

    /** Null until the first check, so the permission screen never flashes. */
    var hasAccess by mutableStateOf<Boolean?>(null)
        private set
    var askedForAccess by mutableStateOf(saved.get<Boolean>(KEY_ASKED) ?: false)
        private set

    var tab by mutableStateOf(Tab.entries[saved.get<Int>(KEY_TAB) ?: 0])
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
            val open = stack?.takeIf { File(it.current.path).exists() } ?: volumes.firstOrNull()?.let { FolderStack.at(it.path) } ?: return@launch
            updateStack(open)
            load(open.current.path)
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
    var confirmingDelete by mutableStateOf(false)
        private set
    var busy by mutableStateOf<Busy?>(null)
        private set
    var notice by mutableStateOf<Notice?>(null)
        private set
    private var cancelFlag = AtomicBoolean(false)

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
    var only by mutableStateOf<FileKind?>(null)
    /** "Not now" was chosen, so the app opens without file access from then on. */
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

    /** Searches this folder and everything inside it, up to 200 matches. */
    fun search(text: String) {
        query = text
        found = emptyList()
        searching?.cancel()
        val root = stack?.current?.path ?: return
        if (text.isBlank()) return
        searching = viewModelScope.launch {
            delay(250)
            found = withContext(Dispatchers.IO) {
                File(root).walkTopDown().onEnter { !it.name.startsWith('.') }
                    .onEach { ensureActive() }
                    .filter { it.path != root && !it.name.startsWith('.') && it.name.contains(text.trim(), ignoreCase = true) }
                    .take(200)
                    .map { FileEntry(it.name, it.path, it.isDirectory, if (it.isFile) it.length() else 0L, it.lastModified(), it.list()?.size) }
                    .toList()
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
                    val done = root != null && Hidden.put(file, File(root.path)) != null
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
            val back = withContext(Dispatchers.IO) { Hidden.restore(entry) }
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
        listings.clear()
        stack?.let { load(it.current.path) }
    }

    fun toggleFavorite(path: String) {
        favorites = if (path in favorites) favorites - path else favorites + path
        preferences.favorites = favorites
    }

    fun openFavorites() {
        if (needsAccess()) return
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) { favorites.map(::File).filter { it.exists() }.map(::entry) }
            pageLoading = false
            collection = R.string.drawer_favorites to list.sortedBy { it.name.lowercase() }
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
    var videoEdit by mutableStateOf<String?>(null)
    var videoExtra: List<String> = emptyList() // picked along with it, joined on once it opens
    var audioPage by mutableStateOf<AudioPage?>(null)

    var renaming by mutableStateOf<List<String>?>(null)

    var imageTool by mutableStateOf<Pair<ImageTool, List<String>>?>(null)

    fun openImages(tool: ImageTool, paths: Collection<String>) {
        clearSelection()
        imageTool = tool to paths.toList()
    }

    fun filesMade(paths: List<String>) = changed(OpReport(touched = paths))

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
            // Favourites follow their files.
            val moved = done.associate { (from, to) -> from.path to to.path }
            favorites = favorites.map { moved[it] ?: it }.toSet()
            preferences.favorites = favorites
            changed(OpReport(touched = touched))
            val failed = moves.size - done.size
            val text = (if (undoable) "Renamed ${done.size}" else "Put back ${done.size}") + if (failed > 0) ", $failed failed" else ""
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
        carry = Carry(selection.toList(), move)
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
                if (old.isNotEmpty()) FileOps.delete(old.map { it.box })
            }
            if (trash != null) trash = withContext(Dispatchers.IO) { sized() }
        }
    }

    fun openTrash() {
        if (needsAccess()) return
        viewModelScope.launch {
            val days = trashDays
            trash = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                val (old, kept) = sized().partition { Trash.expired(it, days, now) }
                if (old.isNotEmpty() && busy == null) FileOps.delete(old.map { it.box })
                kept
            }
        }
    }
    fun closeTrash() {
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
            val back = withContext(Dispatchers.IO) { entries.mapNotNull { Trash.restore(it) } }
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
            FileOps.delete(entries.map { it.box }, cancelled) { i, n -> progress(i / n.toFloat()) }
        }
    }

    private fun undoMove(pairs: List<Pair<String, String>>) {
        perform(OpKind.MOVE, undoable = false) { cancelled, _ ->
            var done = 0
            var failed = 0
            val touched = mutableListOf<String>()
            for ((old, new) in pairs) {
                val from = File(new)
                val to = File(old)
                if (!to.exists() && from.renameTo(to)) {
                    done++
                    touched += listOf(old, new)
                } else {
                    val r = journaled(to.parent.orEmpty()) { FileOps.transfer(listOf(from), to.parentFile!!, true, cancelled) }
                    done += r.done
                    failed += r.failed
                    touched += r.touched
                }
            }
            OpReport(done = done, failed = failed, touched = touched)
        }
    }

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
        editing = null
        val kind = if (held.move) OpKind.MOVE else OpKind.COPY
        perform(kind, onDone = { report ->
            // Nothing happened because of where it was dropped: keep holding it.
            if (report.done == 0 && report.problem == OpProblem.INTO_ITSELF) carry = held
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

    var vaultPage by mutableStateOf<VaultPage?>(null)

    val vault = VaultController(application, viewModelScope) { message, touched ->
        touched.filter { it in favorites && !File(it).exists() }.forEach { toggleFavorite(it) }
        notice = Notice.Plain(message)
        changed(OpReport(touched = touched))
    }

    /** Every "Move to vault" comes here. The vault asks for its password first. */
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
        vault.queue(paths)
    }

    /** The ZIP whose contents are on screen. */
    var archive by mutableStateOf<String?>(null)

    fun extract(path: String) {
        if (busy != null) return
        val flag = AtomicBoolean(false)
        cancelFlag = flag
        paused = false
        pauseFlag.set(false)
        busy = Busy(OpKind.COPY, 0f)
        viewModelScope.launch {
            val made = withContext(Dispatchers.IO) {
                runCatching {
                    Zips.extract(File(path), {
                        while (pauseFlag.get() && !flag.get()) Thread.sleep(80)
                        flag.get()
                    }, { busy = Busy(OpKind.COPY, it) })
                }
            }
            busy = null
            if (!flag.get()) show(if (made.isSuccess) R.string.extracted else R.string.extract_failed)
            changed(OpReport(touched = made.getOrNull().orEmpty().map { it.path }))
        }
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
        val targets = selection.map(::File)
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
        perform(OpKind.DELETE, undo = back) { cancelled, progress ->
            val touched = mutableListOf<String>()
            var failed = 0
            var removed = 0
            for ((i, target) in targets.withIndex()) {
                if (cancelled()) break
                if (!keep) {
                    val report = FileOps.delete(listOf(target), cancelled)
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
                    binned += entry
                    touched += files
                }
                progress((i + 1f) / targets.size)
            }
            OpReport(done = binned.size + removed, failed = failed, touched = touched, cancelled = cancelled())
        }
        burst++
    }

    fun cancelOperation() = cancelFlag.set(true)

    fun startNewFolder() {
        editError = null
        editing = Editing.NewFolder
    }

    fun startRename() {
        val path = selection.singleOrNull() ?: return
        clearSelection()
        editError = null
        editing = Editing.Rename(path)
    }

    fun stopEditing() {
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
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                when (current) {
                    Editing.NewFolder -> FileOps.createFolder(File(folder), typed)
                    is Editing.Rename -> journaled(folder) { FileOps.rename(File(current.path), typed) }
                }
            }
            when (report.problem) {
                null -> {
                    stopEditing()
                    changed(report)
                    // While copying or moving, step into the new folder.
                    if (current == Editing.NewFolder && carry != null) openFolder(File(folder, typed).path, 0f, 0f)
                }
                OpProblem.NAME_TAKEN -> editError = R.string.problem_taken
                else -> {
                    stopEditing()
                    notice = Notice.Text(R.string.problem_failed)
                }
            }
        }
    }

    /** Unsaved text survives the screen being rebuilt. */
    var editor by mutableStateOf<com.aveonix.app.ui.TextSession?>(null)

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
        // Not tied to the screen: a started copy finishes even if the activity closes.
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                try {
                    work({
                        // The copy loop asks often, so waiting here pauses it.
                        while (pauseFlag.get() && !flag.get()) Thread.sleep(80)
                        flag.get()
                    }, { fraction -> busy = Busy(kind, fraction) })
                } catch (_: SecurityException) {
                    OpReport(failed = 1, problem = OpProblem.FAILED)
                }
            }
            busy = null
            onDone(report)
            val back = undo ?: report.moved.takeIf { undoable && it.isNotEmpty() }?.let { { undoMove(it) } }
            notice = Notice.Finished(kind, report, back.takeIf { report.done > 0 })
            changed(report)
            if (trash != null) openTrash()
        }
    }

    /** Tells galleries and players about the change, then reads the folders again. */
    private fun changed(report: OpReport) {
        report.touched.chunked(500).forEach {
            MediaScannerConnection.scanFile(getApplication(), it.toTypedArray(), null, null)
        }
        val current = stack?.current?.path
        listings.keys.filter { it != current }.forEach { listings.remove(it) }
        current?.let(::load)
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
        storagePage = null
        tab = newTab
        saved[KEY_TAB] = newTab.ordinal
    }

    fun openFolder(path: String, originX: Float, originY: Float) {
        val open = stack ?: return
        leaveModes()
        updateStack(open.open(path, originX, originY))
        load(path)
    }

    fun up() {
        val open = stack ?: return
        leaveModes()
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

    fun load(path: String) {
        loading[path]?.cancel()
        loading[path] = viewModelScope.launch {
            listings[path] = withContext(Dispatchers.IO) { FolderReader.read(File(path), showHidden).let { result ->
                    if (result !is FolderResult.Success) result
                    else result.copy(entries = result.entries.filter { it.name != ".aveonix-trash" })
                } }
        }
    }

    fun chooseTheme(mode: ThemeMode) {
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
        saved[KEY_PATHS] = ArrayList(new.levels.map { it.path })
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
