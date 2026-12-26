package com.aveonix.app.ui.screens

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.ui.icons.Glyphs
import java.io.File

/** Our own browser for choosing files: folders first, then whatever [accept] lets through. */
@Composable
internal fun FilePicker(title: String, multi: Boolean, accept: (File) -> Boolean, close: () -> Unit, pick: (List<File>) -> Unit) {
    val root = remember { Environment.getExternalStorageDirectory() }
    var folder by remember { mutableStateOf(root) }
    var chosen by remember { mutableStateOf(listOf<File>()) }
    val files = remember(folder) {
        folder.listFiles()?.filter { !it.isHidden && (it.isDirectory || accept(it)) }
            ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })).orEmpty()
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        BackHandler { if (folder == root) close() else folder = folder.parentFile ?: root }
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.aveonix.app.ui.WordButton(close, Glyphs.Close, "Close")
                    Text(if (chosen.isEmpty()) title else "${chosen.size} selected", style = MaterialTheme.typography.titleLarge)
                }
                LazyColumn(Modifier.weight(1f)) {
                    if (folder != root) item { ListItem({ Text("..") }, Modifier.clickable { folder = folder.parentFile ?: root }, leadingContent = { Icon(Glyphs.Folder, null) }) }
                    items(files, key = { it.path }) { f ->
                        ListItem(
                            { Text(f.name) },
                            Modifier.clickable {
                                if (f.isDirectory) folder = f
                                else if (!multi) pick(listOf(f))
                                else chosen = if (f in chosen) chosen - f else chosen + f
                            },
                            leadingContent = { if (f.isDirectory) Icon(Glyphs.Folder, null) },
                            trailingContent = { if (f in chosen) Icon(Glyphs.Check, null) },
                        )
                    }
                }
                if (multi) Button({ pick(chosen) }, Modifier.fillMaxWidth().padding(16.dp).height(52.dp), enabled = chosen.isNotEmpty()) { Text("Add ${chosen.size}") }
            }
        }
    }
}
