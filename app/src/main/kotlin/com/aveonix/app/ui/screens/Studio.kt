package com.aveonix.app.ui.screens

import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import com.aveonix.core.FileEntry
import androidx.compose.foundation.background
import androidx.compose.runtime.CompositionLocalProvider
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
    val colors = MaterialTheme.colorScheme
    var changes by remember { mutableIntStateOf(0) }
    var clearing by remember { mutableStateOf(false) }
    var order by remember { mutableIntStateOf(0) } // newest, largest, name
    var about by remember { mutableStateOf<File?>(null) }
    changes // Read so the list redraws after a removal.
    val files = context.getSharedPreferences("studio", 0).getStringSet(kind, emptySet()).orEmpty().map { File(it) }.filter { it.exists() }
        .let { all -> when (order) { 1 -> all.sortedByDescending { it.length() }; 2 -> all.sortedBy { it.name.lowercase() }; else -> all.sortedByDescending { it.lastModified() } } }
    // Tools that change many pictures at once keep no history, so they explain themselves instead.
    val steps = when (kind) {
        "resize" -> listOf("Pick one photo or many", "Choose a size, format and quality", "Save new copies")
        "pdf" -> listOf("Pick photos in page order", "Choose how the pages look", "Save them as one PDF")
        "clean" -> listOf("Pick the photos to share", "Location and camera details are removed", "Send the clean copies")
        else -> emptyList()
    }
    fun start(path: String?, action: String = "") { startWith = action; open(path) }

    @Composable
    fun More(file: File) = Box {
        var shown by remember { mutableStateOf(false) }
        Text("⋮", Modifier.clip(CircleShape).clickable { shown = true }.padding(horizontal = 14.dp, vertical = 6.dp), style = MaterialTheme.typography.titleLarge)
        DropdownMenu(shown, { shown = false }) {
            DropdownMenuItem({ Text("Open") }, { shown = false; start(file.path) })
            DropdownMenuItem({ Text("Share") }, { shown = false; com.aveonix.app.data.shareFiles(context, listOf(file.path)) })
            DropdownMenuItem({ Text("Details") }, { shown = false; about = file })
            DropdownMenuItem({ Text("Remove from history") }, { shown = false; forget(context, kind, file.path); changes++ })
        }
    }

    @Composable
    fun Picture(file: File, shape: Modifier) =
        Thumb(FileEntry(file.name, file.path, false, file.length(), file.lastModified(), null), shape, max = 512)

    fun facts(file: File) = "${size(file.length())} · ${android.text.format.DateUtils.getRelativeTimeSpanString(file.lastModified())}"

    if (clearing) AlertDialog(
        onDismissRequest = { clearing = false },
        title = { Text("Clear all history?") },
        text = { Text("Your saved files stay on the phone.") },
        confirmButton = { com.aveonix.app.ui.IconAct({ forget(context, kind, null); clearing = false; changes++ }, label = "Clear") },
        dismissButton = { com.aveonix.app.ui.IconAct({ clearing = false }, label = "Cancel") },
    )
    about?.let { file ->
        AlertDialog({ about = null }, { TextButton({ about = null }) { Text("Close") } }, title = { Text(file.name) },
            text = { Text("${facts(file)}\n${file.extension.uppercase()}\n${file.parent}") })
    }
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            LazyVerticalGrid(com.aveonix.app.ui.Fit(if (kind == "photo") 3 else 1, if (kind == "photo") 140.dp else 360.dp), Modifier.safeDrawingPadding()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            com.aveonix.app.ui.WordButton(close, Glyphs.Back, "Back")
                            Spacer(Modifier.weight(1f))
                            if (files.isNotEmpty()) Box {
                                var shown by remember { mutableStateOf(false) }
                                Text("⋮", Modifier.clip(CircleShape).clickable { shown = true }.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.headlineSmall)
                                DropdownMenu(shown, { shown = false }) {
                                    listOf("Newest first", "Largest first", "By name").forEachIndexed { n, label ->
                                        DropdownMenuItem({ Text(label) }, { order = n; shown = false }, trailingIcon = { if (order == n) Icon(com.aveonix.app.ui.icons.Glyphs.Check, null) })
                                    }
                                    DropdownMenuItem({ Text("Clear history") }, { shown = false; clearing = true })
                                }
                            }
                        }
                        Column(Modifier.padding(horizontal = 20.dp)) {
                            Text(title, style = MaterialTheme.typography.headlineMedium)
                            Text(when (kind) {
                                "photo" -> "Your gallery of edits · ${files.size}"
                                "video" -> "Cut, layer and export"
                                "audio" -> "${files.size} tracks in your library"
                                "resize" -> "Smaller files, any format"
                                "pdf" -> "Photos into a tidy document"
                                else -> "Share photos without the private details"
                            }, color = colors.primary)
                        }
                        Button({ startWith = ""; open(null) }, Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).height(52.dp)) {
                            Icon(Glyphs.Plus, null)
                            Text("Import", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
                        }
                        if (shortcuts.isNotEmpty()) Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp)) {
                            shortcuts.forEach { (name, action) ->
                                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(colors.surfaceVariant).clickable { start(null, action) }.padding(14.dp),
                                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                    Icon(toolIcon(action), null, tint = colors.primary)
                                    Text(name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        steps.forEachIndexed { n, step ->
                            Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Box(Modifier.size(34.dp).background(colors.primary, CircleShape), androidx.compose.ui.Alignment.Center) { Text("${n + 1}", color = colors.onPrimary) }
                                Text(step, Modifier.padding(start = 14.dp))
                            }
                        }
                        if (steps.isEmpty()) Text(if (files.isEmpty()) "Nothing yet. What you save shows up here." else if (kind == "video") "Your videos" else "Recent work",
                            Modifier.padding(20.dp), style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (steps.isEmpty()) itemsIndexed(files, key = { _, f -> f.path }) { n, file ->
                    when {
                        kind == "photo" -> Box(Modifier.aspectRatio(1f).padding(2.dp).clip(RoundedCornerShape(12.dp)).clickable { start(file.path) }) {
                            Picture(file, Modifier.fillMaxSize())
                            Box(Modifier.align(androidx.compose.ui.Alignment.TopEnd).padding(4.dp).background(Color(0x99000000), CircleShape)) {
                                CompositionLocalProvider(LocalContentColor provides Color.White) { More(file) }
                            }
                        }
                        // The first video gets a wide poster; the rest are a compact list.
                        kind == "video" && n == 0 -> Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).clickable { start(file.path) }) {
                            Picture(file, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(20.dp)))
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(top = 8.dp)) {
                                    Text(file.name, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                                    Text(facts(file), style = MaterialTheme.typography.labelMedium)
                                }
                                More(file)
                            }
                        }
                        else -> Row(Modifier.clickable { start(file.path) }.padding(start = 20.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Picture(file, if (kind == "video") Modifier.size(112.dp, 64.dp).clip(RoundedCornerShape(12.dp)) else Modifier.size(56.dp).clip(CircleShape))
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(file.name, maxLines = 1)
                                Text(facts(file), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            }
                            More(file)
                        }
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

/** A picture shrunk to a sensible cover size, as JPEG. Null if it cannot be read. */
internal fun coverBytes(picture: android.graphics.Bitmap): ByteArray {
    val scale = minOf(1f, 1024f / maxOf(picture.width, picture.height))
    val small = android.graphics.Bitmap.createScaledBitmap(picture, (picture.width * scale).toInt().coerceAtLeast(1), (picture.height * scale).toInt().coerceAtLeast(1), true)
    return java.io.ByteArrayOutputStream().also { small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
}

internal fun coverBytes(file: File): ByteArray? = runCatching {
    // BitmapFactory, because ImageDecoder needs Android 9 and the app runs on 8.
    val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(file.path, options)
    options.inSampleSize = maxOf(1, maxOf(options.outWidth, options.outHeight) / 1024)
    options.inJustDecodeBounds = false
    android.graphics.BitmapFactory.decodeFile(file.path, options)?.let { coverBytes(it) }
}.getOrNull()
