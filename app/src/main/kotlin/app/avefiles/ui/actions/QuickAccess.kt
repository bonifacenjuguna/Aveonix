package app.avefiles.ui.actions

import kotlinx.coroutines.ensureActive
import app.avefiles.Words
import app.avefiles.ui.DocumentViewer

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
import app.avefiles.ui.icons.Glyphs
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.avefiles.AveFilesViewModel
import app.avefiles.R
import app.avefiles.ui.screens.Preview
import java.io.File
import java.util.Date

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun QuickAccess(model: AveFilesViewModel) {
    val context = LocalContext.current
    if (model.collection?.first == R.string.apps) AppsPage(model) else CollectionPage(model)
    Preview(model, fromPage = true)
    DocumentViewer(model)
    model.renaming?.let { RenameSheet(model, it) }
    NameSheet(model)
    model.imageTool?.let { (tool, paths) -> ImageSheet(model, tool, paths) }
    model.comparing?.let { CompareSheet(model, it) }
    DetailsSheet(model)
}

/** What a file is, asked for from any screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsSheet(model: AveFilesViewModel) {
    val context = LocalContext.current
    model.details?.let { path ->
        val file = File(path)
        ModalBottomSheet(onDismissRequest = { model.details = null }) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp), Arrangement.spacedBy(8.dp)) {
                val colors = MaterialTheme.colorScheme
                Text(file.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                // A folder's weight is added up in the background and joins the count when ready.
                val inside by androidx.compose.runtime.produceState<Long?>(null, file.path) {
                    value = if (!file.isDirectory) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        file.walk().onEnter { !java.nio.file.Files.isSymbolicLink(it.toPath()) }.filter { it.isFile }.sumOf { coroutineContext.ensureActive(); it.length() }
                    }
                }
                val size = if (!file.isDirectory) Formatter.formatFileSize(context, file.length()) else
                    Words.count(R.plurals.item_count, file.list()?.size ?: 0) + (inside?.let { " \u00b7 " + Formatter.formatFileSize(context, it) } ?: "")
                val date = dateAndTime(context, file.lastModified())
                listOf(
                    R.string.info_size to size,
                    R.string.info_type to if (file.isDirectory) Words.of(R.string.w_folder) else file.extension.uppercase(),
                    R.string.info_changed to date,
                    R.string.info_location to file.parent.orEmpty(),
                ).forEach { (label, value) ->
                    Row {
                        Text(stringResource(label), Modifier.width(88.dp), color = colors.onSurfaceVariant)
                        Text(value, Modifier.weight(1f))
                        // Exactly what is shown goes to the clipboard; the search field understands it.
                        if (label == R.string.info_location && !path.startsWith(context.cacheDir.path)) CopyPath(value)
                    }
                }
                if (!path.startsWith(context.cacheDir.path)) {
                    val tags = app.avefiles.data.TagStore.book.of(path)
                    FilledTonalButton({ model.details = null; model.tagging = listOf(path) }, Modifier.fillMaxWidth()) {
                        Icon(Glyphs.Tag, null, Modifier.size(22.dp))
                        Text(
                            tags.joinToString { it.name }.ifEmpty { stringResource(R.string.tg_tags) },
                            Modifier.padding(start = 8.dp), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
                val liked = path in model.favorites
                FilledTonalButton({ model.toggleFavorite(path) }, Modifier.fillMaxWidth()) {
                    Icon(if (liked) Glyphs.StarFilled else Glyphs.Star, null, Modifier.size(22.dp), tint = if (liked) Glyphs.LikedBlue else colors.onSurface)
                    Text(stringResource(if (liked) R.string.starred else R.string.favorite), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
internal fun CopyPath(path: String) {
    val context = LocalContext.current
    var copied by remember(path) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(1500)
            copied = false
        }
    }
    FilledTonalIconButton({
        context.getSystemService(android.content.ClipboardManager::class.java)
            ?.setPrimaryClip(android.content.ClipData.newPlainText(path, path))
        copied = true
    }) {
        Icon(if (copied) Glyphs.Check else Glyphs.Copy, stringResource(if (copied) R.string.path_copied else R.string.copy_path), Modifier.size(20.dp))
    }
}

internal fun dateAndTime(context: android.content.Context, at: Long): String =
    DateFormat.getMediumDateFormat(context).format(Date(at)) + " \u00b7 " + DateFormat.getTimeFormat(context).format(Date(at))
