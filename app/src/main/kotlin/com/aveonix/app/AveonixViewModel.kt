package com.aveonix.app

import android.app.Application
import android.media.MediaScannerConnection
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.aveonix.app.data.Preferences
import com.aveonix.app.data.StorageAccess
import com.aveonix.app.data.StorageVolumes
import com.aveonix.app.data.ThemeMode
import com.aveonix.app.data.Volume
import com.aveonix.core.FileNames
import com.aveonix.core.FileOps
import com.aveonix.core.FolderReader
import com.aveonix.core.NameProblem
import com.aveonix.core.OpProblem
import com.aveonix.core.OpReport
import com.aveonix.core.FolderResult
import com.aveonix.core.FolderStack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

enum class Tab { HOME, BROWSE, TOOLS }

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
    data class Finished(val kind: OpKind, val report: OpReport) : Notice
}

class AveonixViewModel(
    application: Application,
    private val saved: SavedStateHandle,
) : AndroidViewModel(application) {

    private val preferences = Preferences(application)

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
    private val scrollStates = mutableMapOf<String, LazyListState>()
    private val loading = mutableMapOf<String, Job>()

    fun scrollState(path: String): LazyListState = scrollStates.getOrPut(path) { LazyListState() }

    /** Called on every resume: access and folder contents may have changed outside the app. */
    fun refresh() {
        val granted = StorageAccess.isGranted(getApplication())
        hasAccess = granted
        if (!granted) return
        revision++
        viewModelScope.launch {
            volumes = withContext(Dispatchers.IO) { StorageVolumes.list(getApplication()) }
            val open = stack ?: volumes.firstOrNull()?.let { FolderStack.at(it.path) } ?: return@launch
            updateStack(open)
            load(open.current.path)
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

    fun toggle(path: String) {
        selection = if (path in selection) selection - path else selection + path
    }

    fun selectAll() {
        val shown = listings[stack?.current?.path] as? FolderResult.Success ?: return
        selection = shown.entries.map { it.path }.toSet()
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

    fun cancelCarry() {
        carry = null
    }

    fun drop(destination: String) {
        val held = carry ?: return
        if (busy != null) return
        carry = null
        editing = null
        val kind = if (held.move) OpKind.MOVE else OpKind.COPY
        perform(kind, onDone = { report ->
            // Nothing happened because of where it was dropped: keep holding it.
            if (report.done == 0 && report.problem == OpProblem.INTO_ITSELF) carry = held
        }) { cancelled, progress ->
            var percent = -1
            FileOps.transfer(held.paths.map(::File), File(destination), held.move, cancelled) { copied, total ->
                val now = if (total > 0) (copied * 100 / total).toInt() else 0
                if (now != percent) {
                    percent = now
                    progress(now / 100f)
                }
            }
        }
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
        clearSelection()
        perform(OpKind.DELETE) { cancelled, progress ->
            FileOps.delete(targets, cancelled) { finished, total -> progress(finished / total.toFloat()) }
        }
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
                    is Editing.Rename -> FileOps.rename(File(current.path), typed)
                }
            }
            when (report.problem) {
                null -> {
                    stopEditing()
                    changed(report)
                }
                OpProblem.NAME_TAKEN -> editError = R.string.problem_taken
                else -> {
                    stopEditing()
                    notice = Notice.Text(R.string.problem_failed)
                }
            }
        }
    }

    fun show(message: Int) {
        notice = Notice.Text(message)
    }

    fun noticeShown() {
        notice = null
    }

    private fun perform(
        kind: OpKind,
        onDone: (OpReport) -> Unit = {},
        work: (isCancelled: () -> Boolean, progress: (Float) -> Unit) -> OpReport,
    ) {
        val flag = AtomicBoolean(false)
        cancelFlag = flag
        busy = Busy(kind, 0f)
        // Not tied to the screen: a started copy finishes even if the activity closes.
        viewModelScope.launch {
            val report = withContext(Dispatchers.IO) {
                try {
                    work({ flag.get() }, { fraction -> busy = Busy(kind, fraction) })
                } catch (_: SecurityException) {
                    OpReport(failed = 1, problem = OpProblem.FAILED)
                }
            }
            busy = null
            onDone(report)
            notice = Notice.Finished(kind, report)
            changed(report)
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
        clearSelection()
        stopEditing()
    }

    fun select(newTab: Tab) {
        leaveModes()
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
            listings[path] = withContext(Dispatchers.IO) { FolderReader.read(File(path)) }
        }
    }

    fun chooseTheme(mode: ThemeMode) {
        themeMode = mode
        preferences.themeMode = mode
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

    private companion object {
        const val KEY_TAB = "tab"
        const val KEY_PATHS = "paths"
        const val KEY_ASKED = "asked"
    }
}
