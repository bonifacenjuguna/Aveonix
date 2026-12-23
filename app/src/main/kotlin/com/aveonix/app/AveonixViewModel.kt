package com.aveonix.app

import android.app.Application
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
import com.aveonix.core.FolderReader
import com.aveonix.core.FolderResult
import com.aveonix.core.FolderStack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class Tab { HOME, BROWSE, TOOLS }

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

    fun select(newTab: Tab) {
        tab = newTab
        saved[KEY_TAB] = newTab.ordinal
    }

    fun openFolder(path: String, originX: Float, originY: Float) {
        val open = stack ?: return
        updateStack(open.open(path, originX, originY))
        load(path)
    }

    fun up() {
        val open = stack ?: return
        updateStack(open.up())
        stack?.let { load(it.current.path) }
    }

    fun jumpTo(index: Int) {
        val open = stack ?: return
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
