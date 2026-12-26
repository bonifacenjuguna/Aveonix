package com.aveonix.app.ui

import com.aveonix.app.ui.fastScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileKind
import com.aveonix.core.FileKinds
import com.aveonix.core.Hidden
import com.aveonix.core.Trashed
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class Secret(val entry: Trashed, val folder: Boolean, val bytes: Long)

/** A full page of hidden items: tick what should come back. */
@Composable
fun HiddenFiles(model: AveonixViewModel, close: () -> Unit) {
    val context = LocalContext.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var round by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    val list by produceState<List<Secret>?>(null, round) {
        value = withContext(Dispatchers.IO) {
            model.volumes.flatMap { Hidden.list(File(it.path)) }.sortedByDescending { it.at }.map { entry ->
                Secret(entry, entry.item.isDirectory, entry.item.walkTopDown().filter { it.isFile }.sumOf { it.length() })
            }
        }
    }
    BackHandler(onBack = close)
    val items = list.orEmpty()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            com.aveonix.app.ui.WordButton(close, Glyphs.Back, "Back")
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                Text("Hidden files", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                if (items.isNotEmpty()) {
                    val total = Formatter.formatFileSize(context, items.sumOf { it.bytes })
                    Text("${items.size} ${if (items.size == 1) "item" else "items"} · $total", style = MaterialTheme.typography.bodySmall, color = muted)
                }
            }
            if (items.isNotEmpty()) {
                val all = picked.size == items.size
                com.aveonix.app.ui.WordButton({ picked = if (all) emptySet() else items.map { it.entry.box.path }.toSet() }, if (all) com.aveonix.app.ui.icons.Glyphs.Close else com.aveonix.app.ui.icons.Glyphs.SelectAll, if (all) "Clear" else "Select all", words = false)
            }
        }
        when {
            list == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            items.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, bottom = 120.dp),
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), Alignment.Center) {
                    Icon(Glyphs.EyeOff, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Text("Nothing hidden", Modifier.padding(top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.titleLarge)
                Text("Choose Hide on a file or folder and it will wait here, out of sight.", color = muted, textAlign = TextAlign.Center)
            }
            else -> {
                val scroll = rememberLazyListState()
                LazyColumn(Modifier.weight(1f).fastScroll(scroll), state = scroll) {
                    items(items, key = { it.entry.box.path }) { secret ->
                        val key = secret.entry.box.path
                        val on = key in picked
                        val from = secret.entry.from
                        Row(
                            Modifier.fillMaxWidth().background(if (on) SelectionWash else Color.Transparent)
                                .toggleable(on) { picked = if (it) picked + key else picked - key }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
                        ) {
                            Icon(
                                Glyphs.of(if (secret.folder) FileKind.FOLDER else FileKinds.of(from.name)), null,
                                Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(Modifier.weight(1f)) {
                                Text(from.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                Text(
                                    "From ${from.parentFile?.name.orEmpty()}", style = MaterialTheme.typography.bodySmall,
                                    color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${Formatter.formatFileSize(context, secret.bytes)} · hidden ${DateUtils.getRelativeTimeSpanString(secret.entry.at)}",
                                    style = MaterialTheme.typography.bodySmall, color = muted,
                                )
                            }
                            SelectMark(on)
                        }
                        HorizontalDivider(Modifier.padding(start = 64.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                // Raised so that the floating bottom bar does not cover it.
                Button(
                    {
                        val chosen = items.filter { it.entry.box.path in picked }
                        picked = emptySet()
                        chosen.forEach { model.unhide(it.entry) { round++ } }
                    },
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 92.dp, top = 8.dp).heightIn(min = 56.dp),
                    enabled = picked.isNotEmpty(),
                ) {
                    Icon(Glyphs.Eye, null, Modifier.size(20.dp))
                    Text(if (picked.isEmpty()) "Select items to unhide" else "Unhide ${picked.size}", Modifier.padding(start = 10.dp))
                }
            }
        }
    }
}
