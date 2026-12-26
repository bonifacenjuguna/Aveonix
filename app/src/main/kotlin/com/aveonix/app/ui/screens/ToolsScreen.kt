package com.aveonix.app.ui.screens

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.aveonix.app.ui.fastScroll
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.MediaStore
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.ImageTool
import com.aveonix.app.R
import com.aveonix.app.StoragePage
import com.aveonix.app.Tab
import com.aveonix.app.ui.HiddenFiles
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileEntry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class ToolEntry(val group: String, val name: String, val icon: ImageVector, val colours: List<Color>, val open: () -> Unit)

/** A searchable grid in named groups, so that new tools only need one line each. */
@Composable
fun ToolsScreen(model: AveonixViewModel, onMenu: () -> Unit) {
    var hidden by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var pickingFor by remember { mutableStateOf<ImageTool?>(null) }
    var editing by remember { mutableStateOf<FileEntry?>(null) }
    var choosingSong by remember { mutableStateOf(false) }
    var studio by remember { mutableStateOf("") }
    var choosingVideo by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    fun storage(page: StoragePage) {
        model.select(Tab.STORAGE)
        model.storagePage = page
    }
    val tools = listOf(
        ToolEntry("Create", "Photo editor", Glyphs.PhotoStudio, listOf(Color(0xFFFF4D8D), Color(0xFFFF7A45), Color(0xFFFFC53D))) { studio = "photo" },
        ToolEntry("Create", "Video editor", Glyphs.VideoStudio, listOf(Color(0xFF7C5CFF), Color(0xFF3B82F6), Color(0xFF22D3EE))) { studio = "video" },
        ToolEntry("Create", "Audio editor", Glyphs.AudioStudio, listOf(Color(0xFF059669), Color(0xFF14B8A6), Color(0xFF38BDF8))) { studio = "audio" },
        ToolEntry("Create", "Resize & convert", Glyphs.Resize, listOf(Color(0xFFF59E0B), Color(0xFFEF4444))) { studio = "resize" },
        ToolEntry("Create", "Images to PDF", Glyphs.Document, listOf(Color(0xFFEF4444), Color(0xFFEC4899))) { studio = "pdf" },
        ToolEntry("Storage", stringResource(R.string.reclaim), Glyphs.Pie, listOf(Color(0xFF0EA5E9), Color(0xFF6366F1))) { storage(StoragePage.RECLAIM) },
        ToolEntry("Storage", stringResource(R.string.duplicates), Glyphs.Copy, listOf(Color(0xFFA855F7), Color(0xFFEC4899))) { storage(StoragePage.DUPLICATES) },
        ToolEntry("Storage", stringResource(R.string.clean_up), Glyphs.Trash, listOf(Color(0xFF65A30D), Color(0xFF10B981))) { storage(StoragePage.CLEAN_UP) },
        ToolEntry("Storage", stringResource(R.string.folder_sizes), Glyphs.Folder, listOf(Color(0xFFEAB308), Color(0xFFF97316))) { storage(StoragePage.SIZES) },
        ToolEntry("Storage", stringResource(R.string.organise), Glyphs.Sort, listOf(Color(0xFF06B6D4), Color(0xFF3B82F6))) { storage(StoragePage.ORGANISE) },
        ToolEntry("Privacy", stringResource(R.string.hidden_files), Glyphs.EyeOff, listOf(Color(0xFF475569), Color(0xFF6366F1))) { hidden = true },
        ToolEntry("Privacy", "Remove details", Glyphs.Wand, listOf(Color(0xFFF43F5E), Color(0xFF8B5CF6))) { studio = "clean" },
    ).filter { it.name.contains(query.trim(), ignoreCase = true) }
    if (hidden) {
        HiddenFiles(model) { hidden = false }
        return
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.tools_title), { model.select(Tab.HOME) }, back = true)
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Find a tool") }, leadingIcon = { Icon(Glyphs.Search, null) }, singleLine = true, shape = CircleShape,
        )
        LazyVerticalGrid(GridCells.Adaptive(84.dp), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 120.dp)) {
            tools.groupBy { it.group }.forEach { (group, list) ->
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(group, Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(list.size) { i ->
                    Column(Modifier.clickable { if (!model.needsAccess()) list[i].open() }.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(56.dp).clip(CircleShape).background(Brush.linearGradient(list[i].colours)), Alignment.Center) {
                            Icon(list[i].icon, null, Modifier.size(26.dp), tint = Color.White)
                        }
                        Text(list[i].name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        }
    }
    if (studio == "photo") Studio("photo", "Photo studio", listOf("Compress" to "compress", "Convert" to "export"), { studio = "" }) {
        if (it == null) picking = true else editing = model.entry(File(it))
    }
    if (studio == "audio") Studio("audio", "Audio studio", listOf("Compress" to "compress", "Convert" to "export", "Ringtone" to "ringtone"), { studio = "" }) {
        if (it == null) choosingSong = true else model.audioEdit = it
    }
    if (studio == "video") Studio("video", "Video studio", emptyList(), { studio = "" }) {
        if (it == null) choosingVideo = true else model.videoEdit = it
    }
    if (studio == "resize") Studio("resize", "Resize & convert", emptyList(), { studio = "" }) { studio = ""; pickingFor = ImageTool.RESIZE }
    if (studio == "pdf") Studio("pdf", "Images to PDF", emptyList(), { studio = "" }) { studio = ""; pickingFor = ImageTool.PDF }
    if (studio == "clean") Studio("clean", "Remove details", emptyList(), { studio = "" }) { studio = ""; pickingFor = ImageTool.CLEAN }
    if (choosingVideo) MediaPicker({ choosingVideo = false }, needsVideo = true) { all ->
        choosingVideo = false
        val first = all.first { !isPicture(it) }
        model.videoExtra = all - first
        model.videoEdit = first
    }
    if (picking) Photos({ picking = false }, many = false) { picking = false; editing = model.entry(it.first()) }
    pickingFor?.let { tool -> Photos({ pickingFor = null }) { pickingFor = null; model.openImages(tool, it.map(File::getPath)) } }
    if (choosingSong) Songs({ choosingSong = false }) { choosingSong = false; model.audioEdit = it }
    editing?.let { entry ->
        Dialog({ editing = null }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            ImageEditor(entry, onClose = { editing = null }) { editing = null; model.refresh() }
        }
    }
}

/** The newest pictures on the phone. */
@Composable
internal fun Photos(close: () -> Unit, many: Boolean = true, pick: (List<File>) -> Unit) {
    val context = LocalContext.current
    var chosen by remember { mutableStateOf(listOf<String>()) }
    val paths by produceState<List<String>?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                val column = MediaStore.Images.Media.DATA
                context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf(column), null, null, "date_modified DESC")?.use {
                    buildList { while (size < 600 && it.moveToNext()) it.getString(0)?.let(::add) }
                }
            }.getOrNull().orEmpty()
        }
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.aveonix.app.ui.WordButton(close, Glyphs.Close, "Close")
                    Text(if (!many) "Choose a photo" else if (chosen.isEmpty()) "Choose photos" else "${chosen.size} selected", style = MaterialTheme.typography.titleLarge)
                }
                if (paths?.isEmpty() == true) Text("No photos found.", Modifier.padding(16.dp))
                val grid = rememberLazyGridState()
                LazyVerticalGrid(com.aveonix.app.ui.Fit(3, 140.dp), Modifier.weight(1f).fastScroll(grid), grid) {
                    items(paths.orEmpty().size) { i ->
                        val path = paths.orEmpty()[i]
                        Box(Modifier.aspectRatio(1f).padding(1.dp).background(MaterialTheme.colorScheme.surfaceVariant).clickable {
                            if (!many) pick(listOf(File(path))) else chosen = if (path in chosen) chosen - path else chosen + path
                        }) {
                            val file = File(path)
                            Thumb(FileEntry(file.name, path, false, file.length(), file.lastModified(), null), Modifier.fillMaxSize(), max = 512)
                            // The number is the order they were picked, which becomes the page order.
                            if (path in chosen) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp).background(MaterialTheme.colorScheme.primary, CircleShape), Alignment.Center) {
                                Text("${chosen.indexOf(path) + 1}", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                if (many) Button({ pick(chosen.map(::File)) }, Modifier.fillMaxWidth().padding(16.dp).height(52.dp), enabled = chosen.isNotEmpty()) { Text("Continue") }
            }
        }
    }
}
