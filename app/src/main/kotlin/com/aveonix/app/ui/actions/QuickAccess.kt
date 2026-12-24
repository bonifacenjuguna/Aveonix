package com.aveonix.app.ui.actions

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.data.openWithAnotherApp
import com.aveonix.app.ui.screens.Preview
import com.aveonix.app.ui.screens.Thumb
import com.aveonix.core.FileKind
import java.io.File
import java.util.Date

@Composable
fun QuickAccess(model: AveonixViewModel) {
    val context = LocalContext.current
    model.collection?.let { (title, entries) ->
        Dialog({ model.collection = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.safeDrawingPadding().padding(12.dp)) {
                    TextButton({ model.collection = null }) { Text(stringResource(R.string.close)) }
                    Text(stringResource(title), style = MaterialTheme.typography.headlineMedium)
                    if (entries.isEmpty()) Text(stringResource(R.string.nothing_yet))
                    LazyColumn {
                        items(entries, key = { it.path }) { entry ->
                            ListItem(
                                modifier = Modifier.animateItem().clickable {
                                    val media = entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO || entry.kind == FileKind.AUDIO
                                    when {
                                        entry.isFolder -> {
                                            val root = model.volumes.firstOrNull { entry.path.startsWith(it.path) }
                                            if (root != null) {
                                                model.collection = null
                                                model.browse(root.path, entry.path)
                                            }
                                        }
                                        media -> model.preview = listOf(entry) to 0
                                        !openWithAnotherApp(context, entry) -> model.show(R.string.no_app_for_file)
                                    }
                                },
                                leadingContent = { Thumb(entry, Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))) },
                                headlineContent = { Text(entry.name) },
                                supportingContent = { Text(File(entry.path).parent.orEmpty()) },
                            )
                        }
                    }
                }
            }
            Preview(model)
        }
    }
    model.reading?.let { path ->
        val text by produceState("", path) {
            value = withContext(Dispatchers.IO) {
                // Only the first part, so a huge log cannot exhaust memory.
                runCatching {
                    File(path).reader().use { r ->
                        val buffer = CharArray(60_000)
                        String(buffer, 0, r.read(buffer).coerceAtLeast(0))
                    }
                }.getOrDefault("")
            }
        }
        Dialog({ model.reading = null }, DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.safeDrawingPadding().padding(12.dp)) {
                    TextButton({ model.reading = null }) { Text(stringResource(R.string.close)) }
                    LazyColumn { items(text.lines()) { Text(it, style = MaterialTheme.typography.bodySmall) } }
                }
            }
        }
    }
    model.renaming?.let { paths ->
        var base by remember { mutableStateOf("") }
        val names = com.aveonix.core.BatchRename.names(paths.map { File(it).name }, base)
        AlertDialog(
            onDismissRequest = { model.renaming = null },
            title = { Text(stringResource(R.string.batch_rename)) },
            text = {
                Column {
                    OutlinedTextField(base, { base = it }, singleLine = true, label = { Text(stringResource(R.string.base_name)) })
                    paths.zip(names).take(4).forEach { (old, new) -> Text("${File(old).name} → $new", maxLines = 1) }
                }
            },
            confirmButton = {
                TextButton({ model.batchRename(base) }, enabled = base.isNotBlank()) { Text(stringResource(R.string.batch_rename)) }
            },
            dismissButton = { TextButton({ model.renaming = null }) { Text(stringResource(R.string.close)) } },
        )
    }
    model.details?.let { path ->
        val file = File(path)
        AlertDialog(
            onDismissRequest = { model.details = null },
            title = { Text(file.name) },
            text = {
                val size = if (file.isDirectory) "${file.list()?.size ?: 0} items" else Formatter.formatFileSize(context, file.length())
                val date = DateFormat.getMediumDateFormat(context).format(Date(file.lastModified()))
                Text("$size\n$date\n$path")
            },
            confirmButton = {
                TextButton({ model.toggleFavorite(path) }) {
                    Text(stringResource(if (path in model.favorites) R.string.unfavorite else R.string.favorite))
                }
            },
            dismissButton = { TextButton({ model.details = null }) { Text(stringResource(R.string.close)) } },
        )
    }
}
