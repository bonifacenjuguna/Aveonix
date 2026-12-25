package com.aveonix.app.ui.screens

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.ui.icons.Glyphs
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/** What a shortcut asks the editor to do as soon as it opens. */
internal var startWith = ""

internal fun addRecent(context: Context, kind: String, path: String) {
    val store = context.getSharedPreferences("studio", 0)
    store.edit().putStringSet(kind, store.getStringSet(kind, emptySet()).orEmpty() + path).apply()
}

/** Takes entries off the list only. The files themselves stay. */
private fun forget(context: Context, kind: String, path: String?) {
    val store = context.getSharedPreferences("studio", 0)
    val left = if (path == null) emptySet() else store.getStringSet(kind, emptySet()).orEmpty() - path
    store.edit().putStringSet(kind, left).apply()
}

private fun size(bytes: Long) = if (bytes < 1_000_000) "${bytes / 1000} KB" else "%.1f MB".format(bytes / 1e6)

@Composable
internal fun Studio(kind: String, title: String, shortcuts: List<Pair<String, String>>, close: () -> Unit, open: (String?) -> Unit) {
    val context = LocalContext.current
    var changes by remember { mutableIntStateOf(0) }
    var clearing by remember { mutableStateOf(false) }
    if (clearing) AlertDialog(
        onDismissRequest = { clearing = false },
        title = { Text("Clear all history?") },
        text = { Text("Your saved files stay on the phone.") },
        confirmButton = { TextButton({ forget(context, kind, null); clearing = false; changes++ }) { Text("Clear") } },
        dismissButton = { TextButton({ clearing = false }) { Text("Cancel") } },
    )
    changes // Read so the list redraws after a removal.
    val files = context.getSharedPreferences("studio", 0).getStringSet(kind, emptySet()).orEmpty()
        .map { File(it) }.filter { it.exists() }.sortedByDescending { it.lastModified() }
    val biggest = files.maxOfOrNull { it.length() } ?: 1L
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.safeDrawingPadding()) {
                item {
                    IconButton(close) { Icon(Glyphs.Back, "Back") }
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        Text(title, style = MaterialTheme.typography.headlineSmall)
                        Text("${files.size} creations · ${size(files.sumOf { it.length() })}", color = MaterialTheme.colorScheme.primary)
                    }
                    Button({ startWith = ""; open(null) }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).height(52.dp)) {
                        Icon(Glyphs.Plus, null)
                        Text("Import", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    Row(Modifier.padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                        shortcuts.forEach { (name, action) ->
                            TextButton({ startWith = action; open(null) }) {
                                Icon(toolIcon(action), null, Modifier.size(18.dp))
                                Text(name, Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                    Row(Modifier.padding(start = 20.dp, end = 12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Recent work", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        if (files.isNotEmpty()) TextButton({ clearing = true }) { Text("Clear all") }
                    }
                    if (files.isEmpty()) Text("Nothing yet. What you save shows up here.", Modifier.padding(20.dp))
                }
                items(files, key = { it.path }) { file ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { startWith = ""; open(file.path) }.padding(start = 20.dp, top = 7.dp, bottom = 7.dp)) {
                        Text(file.name, maxLines = 1)
                        Text("${size(file.length())} · ${file.extension.uppercase()} · ${android.text.format.DateUtils.getRelativeTimeSpanString(file.lastModified())}", style = MaterialTheme.typography.labelSmall)
                        // The line shows how big this file is beside your largest one.
                        Box(Modifier.padding(top = 6.dp).fillMaxWidth((file.length().toFloat() / biggest).coerceIn(0.02f, 1f)).height(3.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    }
                        IconButton({ forget(context, kind, file.path); changes++ }) { Icon(Glyphs.Close, "Remove from history") }
                    }
                }
            }
        }
    }
}

private fun toolIcon(action: String) = when (action) {
    "compress" -> Glyphs.Resize
    "export" -> Glyphs.Download
    "tags", "text" -> Glyphs.Type
    "ringtone" -> Glyphs.Volume
    "crop" -> Glyphs.Crop
    "adjust", "bass" -> Glyphs.Sliders
    "filters" -> Glyphs.Wand
    "cutout" -> Glyphs.Scissors
    "draw" -> Glyphs.Brush
    "frame" -> Glyphs.Frame
    "slowed" -> Glyphs.Gauge
    "nightcore" -> Glyphs.Sparkles
    "karaoke" -> Glyphs.Audio
    "8d" -> Glyphs.Rotate
    else -> Glyphs.Plus
}

internal class Tags(val title: String, val artist: String, val album: String, val cover: ByteArray?)

private fun box(type: String, vararg parts: ByteArray): ByteArray {
    val size = 8 + parts.sumOf { it.size }
    val out = ByteBuffer.allocate(size).putInt(size).put(type.toByteArray(Charsets.ISO_8859_1))
    parts.forEach { out.put(it) }
    return out.array()
}

/** Writes names and cover into an M4A. The sound is not touched. */
internal fun writeTags(file: File, tags: Tags) = RandomAccessFile(file, "rw").use { f ->
    var at = 0L
    while (at + 8 <= f.length()) {
        f.seek(at)
        val length = f.readInt().toLong() and 0xffffffffL
        val type = f.readInt()
        if (length < 8) break
        if (type == 0x6d6f6f76) { // moov
            val body = ByteArray((length - 8).toInt()).also { f.readFully(it) }
            val kept = mutableListOf<ByteArray>()
            var i = 0
            while (i + 8 <= body.size) {
                val n = ByteBuffer.wrap(body, i, 4).int
                if (n < 8) break
                if (String(body, i + 4, 4) != "udta") kept.add(body.copyOfRange(i, i + n))
                i += n
            }
            fun item(name: String, kind: Int, value: ByteArray) =
                box(name, box("data", ByteBuffer.allocate(8).putInt(kind).array(), value))
            val list = listOf("\u00a9nam" to tags.title, "\u00a9ART" to tags.artist, "\u00a9alb" to tags.album)
                .filter { it.second.isNotBlank() }.map { item(it.first, 1, it.second.toByteArray()) }.toMutableList()
            tags.cover?.let { list.add(item("covr", if (it[0] == 0x89.toByte()) 14 else 13, it)) }
            val handler = box("hdlr", ByteArray(8), "mdirappl".toByteArray(), ByteArray(9))
            val udta = box("udta", box("meta", ByteArray(4), handler, box("ilst", *list.toTypedArray())))
            // The new index goes at the end, so the sound never moves.
            val end = f.length()
            f.seek(end)
            f.write(box("moov", *kept.toTypedArray(), udta))
            f.seek(at + 4)
            f.writeBytes("free")
            break
        }
        at += length
    }
}
