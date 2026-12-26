package com.aveonix.app.ui.screens

import android.content.Context
import android.os.Environment
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.ui.IconAct
import com.aveonix.app.ui.Pick
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.*
import java.io.File
import kotlinx.coroutines.*

@Composable
private fun bytes(value: Long) = Formatter.formatFileSize(LocalContext.current, value)

@Composable
fun FolderSizesPage(model: AveonixViewModel) {
    var volume by remember { mutableStateOf(model.volumes.firstOrNull()?.path) }
    val root = volume ?: return
    var again by remember { mutableIntStateOf(0) }
    var seen by remember { mutableIntStateOf(0) }
    var trail by remember(root) { mutableStateOf(listOf<String>()) }
    // Rescans after anything is deleted or moved; leaving the page stops it.
    val tree by produceState<SizeNode?>(null, root, again, model.revision) {
        value = null
        value = withContext(Dispatchers.IO) {
            val job = this
            FolderSizes.scan(File(root), { !job.isActive }) { seen = it }
        }
    }
    val colors = MaterialTheme.colorScheme
    androidx.activity.compose.BackHandler(enabled = trail.isNotEmpty()) { trail = trail.dropLast(1) }
    var node = tree
    for (path in trail) node = node?.children?.firstOrNull { it.file.path == path } ?: node
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        if (model.volumes.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            model.volumes.forEach { Pick(root == it.path, if (it.removable) "External" else "Internal") { volume = it.path } }
        }
        val shown = node
        if (shown == null) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp))
            Text("Measuring\u2026 $seen files", Modifier.padding(top = 8.dp), color = colors.onSurfaceVariant)
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trail.isNotEmpty()) IconAct({ trail = trail.dropLast(1) }, label = "Up")
            Column(Modifier.weight(1f)) {
                Text(bytes(shown.size), style = MaterialTheme.typography.headlineSmall)
                Text("${if (trail.isEmpty()) "All files" else shown.file.name} · ${shown.files} files", maxLines = 1, overflow = TextOverflow.Ellipsis, color = colors.onSurfaceVariant)
            }
            IconAct({ again++ }, label = "Refresh")
            IconAct({ model.showInFolder(File(shown.file, ".")) }, label = "Open folder")
        }
        key(shown.file.path) {
            LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
                items(shown.children, key = { it.file.path }) { child ->
                    val folder = child.file.isDirectory
                    val share = if (shown.size > 0) child.size.toFloat() / shown.size else 0f
                    Row(
                        Modifier.fillMaxWidth().clickable { if (folder) trail = trail + child.file.path else model.details = child.file.path }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Glyphs.of(if (folder) FileKind.FOLDER else FileKinds.of(child.file.name)), null)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(child.file.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                            Text("${bytes(child.size)} · ${(share * 100).toInt()}%" + if (folder) " · ${child.files} files" else "", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            Box(Modifier.padding(top = 4.dp).fillMaxWidth(share.coerceIn(0.01f, 1f)).height(3.dp).clip(CircleShape).background(colors.primary))
                        }
                        IconAct({ model.askDelete(setOf(child.file.path)) }, label = "Delete")
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }
    }
}

private fun lastMoves(context: Context): List<Pair<File, File>> =
    context.getSharedPreferences("organise", 0).getString("moves", "").orEmpty().split('\n')
        .mapNotNull { line -> line.split('\t').takeIf { it.size == 2 }?.let { File(it[0]) to File(it[1]) } }

private fun saveMoves(context: Context, moves: List<Pair<File, File>>) = context.getSharedPreferences("organise", 0).edit()
    .putString("moves", moves.joinToString("\n") { "${it.first.path}\t${it.second.path}" }).apply()

@Composable
fun OrganisePage(model: AveonixViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val downloads = remember { Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) }
    var last by remember { mutableStateOf(lastMoves(context)) }
    var skipped by remember { mutableStateOf(setOf("Other")) }
    var open by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf<String?>(null) }
    val plan by produceState<Map<String, List<File>>?>(null, model.revision, busy) {
        value = withContext(Dispatchers.IO) { Organise.plan(downloads) }
    }
    val colors = MaterialTheme.colorScheme
    val chosen = plan.orEmpty().filterKeys { it !in skipped }
    val count = chosen.values.sumOf { it.size }
    // Finishes even if the page is left, so the undo record always matches what moved.
    fun run(work: () -> String) {
        busy = true
        scope.launch {
            withContext(Dispatchers.IO + NonCancellable) { said = work() }
            busy = false
            model.filesMade(last.flatMap { listOf(it.first.path, it.second.path) })
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Sorts loose files in Downloads into folders by type. Unfinished downloads stay.", color = colors.onSurfaceVariant)
        said?.let { Text(it, Modifier.padding(top = 8.dp), color = colors.primary) }
        if (last.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Last time: ${last.size} files moved", Modifier.weight(1f))
            IconAct({
                run {
                    val back = Organise.undo(last)
                    val text = "Put back $back of ${last.size}"
                    saveMoves(context, emptyList())
                    last = emptyList()
                    text
                }
            }, enabled = !busy, label = "Undo")
        }
        LazyColumn(Modifier.weight(1f)) {
            plan?.forEach { (name, files) ->
                item(key = name) {
                    Row(Modifier.fillMaxWidth().clickable { open = if (open == name) null else name }.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Glyphs.Folder, null)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(name)
                            Text("${files.size} files · ${bytes(files.sumOf { it.length() })}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        Switch(name !in skipped, { skipped = if (it) skipped - name else skipped + name }, enabled = !busy)
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
                if (open == name) items(files, key = { it.path }) {
                    Text(it.name, Modifier.fillMaxWidth().padding(start = 38.dp, top = 6.dp, bottom = 6.dp), maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (plan?.isEmpty() == true) Text("Nothing loose to sort.", Modifier.padding(vertical = 8.dp))
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button({
            run {
                val moved = Organise.move(downloads, chosen)
                if (moved.isNotEmpty()) { saveMoves(context, moved); last = moved }
                "Moved ${moved.size}" + if (moved.size < count) ", ${count - moved.size} failed" else ""
            }
        }, Modifier.fillMaxWidth().padding(vertical = 12.dp).height(52.dp), enabled = count > 0 && !busy) { Text("Move $count files") }
    }
}
