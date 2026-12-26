@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aveonix.app.ui.actions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.res.stringResource
import com.aveonix.app.R
import com.aveonix.core.ZipItem
import com.aveonix.core.Zips
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.text.format.Formatter
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Tab
import com.aveonix.app.data.openWithAnotherApp
import com.aveonix.app.data.shareFiles
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileKind
import com.aveonix.core.FileKinds
import java.io.File

/** One line of an action sheet. */
class Act(val label: String, val icon: ImageVector, val run: () -> Unit = {})

/** A compact list docked to the bottom: what the thing is, then what can be done with it. */
@Composable
fun ActionCard(title: String, subtitle: String, lead: @Composable () -> Unit, actions: List<Act>, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                lead()
                Column(Modifier.padding(start = 14.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            actions.forEach { act ->
                Row(
                    Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp))
                        .clickable { onDismiss(); act.run() }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(act.icon, null, Modifier.size(20.dp))
                    Text(act.label, Modifier.padding(start = 18.dp), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                }
            }
        }
    }
}

/** The sheet for archives and APK files, wherever they are tapped. */
@Composable
fun FileCard(model: AveonixViewModel) {
    model.archive?.let { ArchivePage(model, it) }
    val path = model.quick ?: return
    val context = LocalContext.current
    val file = File(path)
    val apk = FileKinds.of(file.name) == FileKind.APP
    val zip = FileKinds.extensionOf(file.name) == "zip"
    val close = { model.quick = null }
    fun open() {
        if (!openWithAnotherApp(context, model.entry(file))) model.show(R.string.no_app_for_file)
    }
    val first = if (apk) listOf(Act("Install", Glyphs.Download) { open() })
    else listOf(
        Act("View contents", Glyphs.Eye) { if (zip) model.archive = path else model.show(R.string.zip_only) },
        Act("Extract here", Glyphs.Extract) { if (zip) model.extract(path) else model.show(R.string.zip_only) },
        Act("Open with", Glyphs.OpenOut) { open() },
    )
    val rest = listOf(
        Act("Info", Glyphs.Info) { model.details = path },
        Act("Share", Glyphs.Share) { shareFiles(context, listOf(path)) },
        Act("Show in folder", Glyphs.Browse) {
            val root = model.volumes.firstOrNull { path.startsWith(it.path) }
            if (root != null) {
                model.collection = null
                model.select(Tab.BROWSE)
                model.browse(root.path, file.parent ?: root.path)
            }
        },
        Act(stringResource(R.string.move_to_vault), Glyphs.Lock) { model.moveToVault(listOf(path)) },
        Act(stringResource(R.string.hide), Glyphs.Lock) { close(); model.hideFiles(listOf(path)) },
        Act("Delete", Glyphs.Trash) { model.askDelete(setOf(path)) },
    )
    ActionCard(
        file.name, Formatter.formatFileSize(context, file.length()),
        { Icon(Glyphs.of(FileKinds.of(file.name)), null, Modifier.size(36.dp)) }, first + rest, close,
    )
}

/** What is inside a ZIP, without unpacking it. */
@Composable
private fun ArchivePage(model: AveonixViewModel, path: String) {
    val context = LocalContext.current
    val read by produceState<Result<List<ZipItem>>?>(null, path) {
        value = withContext(Dispatchers.IO) { runCatching { Zips.list(File(path)) } }
    }
    Dialog({ model.archive = null }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding()) {
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.aveonix.app.ui.WordButton({ model.archive = null }, Glyphs.Back, stringResource(R.string.back))
                    Text(File(path).name, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                val list = read?.getOrNull()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        read == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        list == null -> Text(stringResource(R.string.extract_failed), Modifier.padding(16.dp))
                        else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                            items(list) { item ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Glyphs.of(if (item.isFolder) FileKind.FOLDER else FileKinds.of(item.name)), null, Modifier.size(24.dp))
                                    Column(Modifier.padding(start = 14.dp)) {
                                        Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        if (!item.isFolder) Text(Formatter.formatFileSize(context, item.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                Button(
                    { model.archive = null; model.extract(path) },
                    Modifier.fillMaxWidth().padding(16.dp).height(52.dp), enabled = list != null,
                ) { Text("Extract here") }
            }
        }
    }
}
