package com.aveonix.app.ui.lock

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.screens.Thumb
import com.aveonix.core.FileEntry
import com.aveonix.core.FileKind
import com.aveonix.core.FileKinds
import com.aveonix.core.NaturalOrder
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Choose files to hide without leaving the vault. With a [kind], only those files are offered. */
@Composable
internal fun VaultPicker(model: AveonixViewModel, kind: FileKind?, close: () -> Unit) {
    val context = LocalContext.current
    val roots = model.volumes
    var folder by remember { mutableStateOf(roots.firstOrNull()?.path) }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    val entries by produceState<List<FileEntry>?>(null, folder) {
        value = null
        val at = folder ?: return@produceState
        value = withContext(Dispatchers.IO) {
            File(at).listFiles().orEmpty()
                .filter { !it.name.startsWith(".") && (it.isDirectory || kind == null || FileKinds.of(it.name) == kind) }
                .map { model.entry(it) }
                .sortedWith { a, b ->
                    if (a.isFolder != b.isFolder) { if (a.isFolder) -1 else 1 } else NaturalOrder.compare(a.name, b.name)
                }
        }
    }
    fun up() {
        val at = folder
        if (at == null || roots.any { it.path == at }) close() else folder = File(at).parent
    }
    BackHandler(onBack = ::up)

    // With a kind chosen, a folder is a way through; otherwise it can be hidden whole.
    fun selectable(entry: FileEntry) = !entry.isFolder || kind == null

    Column(Modifier.fillMaxSize()) {
        VaultBar("Add files", ::up, folder) {
            com.aveonix.app.ui.WordButton({ picked = picked + entries.orEmpty().filter(::selectable).map { it.path } }, Glyphs.SelectAll, "Select all", words = false)
            com.aveonix.app.ui.WordButton(close, Glyphs.Close, "Close")
        }
        if (roots.size > 1) Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
            roots.forEach { volume ->
                FilterChip(folder?.startsWith(volume.path) == true, { folder = volume.path }, { Text(if (volume.removable) "External" else "Internal") })
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val list = entries
            if (list == null) CircularProgressIndicator(Modifier.align(Alignment.Center))
            else if (list.isEmpty()) Text("Nothing to add here", Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else LazyColumn {
                items(list, key = { it.path }) { entry ->
                    fun toggle() {
                        picked = if (entry.path in picked) picked - entry.path else picked + entry.path
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { if (entry.isFolder) folder = entry.path else toggle() }
                            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Thumb(entry, Modifier.size(46.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(entry.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                            if (!entry.isFolder) Text(
                                Formatter.formatShortFileSize(context, entry.size),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selectable(entry)) Checkbox(entry.path in picked, { toggle() })
                    }
                }
            }
        }
        Button(
            {
                model.moveToVault(picked.toList())
                close()
            },
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).height(54.dp),
            enabled = picked.isNotEmpty(),
        ) { Text(if (picked.isEmpty()) "Choose files" else "Move ${picked.size} to vault") }
    }
}
