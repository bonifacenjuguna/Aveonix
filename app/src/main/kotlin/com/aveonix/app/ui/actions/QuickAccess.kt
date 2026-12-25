package com.aveonix.app.ui.actions

import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import com.aveonix.app.ui.icons.Glyphs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.screens.Preview
import java.io.File
import java.util.Date

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun QuickAccess(model: AveonixViewModel) {
    val context = LocalContext.current
    if (model.collection?.first == R.string.apps) AppsPage(model) else CollectionPage(model)
    Preview(model, fromPage = true)
    com.aveonix.app.ui.DocumentViewer(model)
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
        ModalBottomSheet(onDismissRequest = { model.details = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp), Arrangement.spacedBy(8.dp)) {
                val colors = MaterialTheme.colorScheme
                Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                val size = if (file.isDirectory) "${file.list()?.size ?: 0} items" else Formatter.formatFileSize(context, file.length())
                val date = DateFormat.getMediumDateFormat(context).format(Date(file.lastModified()))
                listOf(
                    R.string.info_size to size,
                    R.string.info_type to if (file.isDirectory) "Folder" else file.extension.uppercase(),
                    R.string.info_changed to date,
                    R.string.info_location to file.parent.orEmpty(),
                ).forEach { (label, value) ->
                    Row {
                        Text(stringResource(label), Modifier.width(88.dp), color = colors.onSurfaceVariant)
                        Text(value, Modifier.weight(1f))
                    }
                }
                val liked = path in model.favorites
                FilledTonalButton({ model.toggleFavorite(path) }, Modifier.fillMaxWidth()) {
                    Icon(if (liked) Glyphs.StarFilled else Glyphs.Star, null, Modifier.size(18.dp), tint = if (liked) Color(0xFF3B82F6) else colors.onSurface)
                    Text(stringResource(if (liked) R.string.starred else R.string.favorite), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
