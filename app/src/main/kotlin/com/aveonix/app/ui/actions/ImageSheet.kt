@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aveonix.app.ui.actions

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.ImageTool
import com.aveonix.app.data.*
import com.aveonix.app.ui.SeekBar
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.screens.Photos
import com.aveonix.app.ui.screens.Thumb
import com.aveonix.core.FileNames
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.*

private class Outcome(val made: List<File>, val failed: List<String>, val before: Long, val stopped: Boolean)

/** One sheet for the three picture tools: the pictures, the choices, then progress and the result. */
@Composable
fun ImageSheet(model: AveonixViewModel, tool: ImageTool, paths: List<String>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var files by remember(tool, paths) { mutableStateOf(paths.map(::File)) }
    var rule by remember { mutableStateOf(PictureRule()) }
    var pdf by remember { mutableStateOf(PdfRule()) }
    var job by remember { mutableStateOf<Job?>(null) }
    var at by remember { mutableIntStateOf(0) }
    var outcome by remember(tool, paths) { mutableStateOf<Outcome?>(null) }
    var adding by remember { mutableStateOf(false) }
    val running = job != null
    val busy = rememberUpdatedState(running)
    val colors = MaterialTheme.colorScheme
    fun size(bytes: Long) = Formatter.formatFileSize(context, bytes)
    val close = { if (!busy.value) model.imageTool = null }

    val view = LocalView.current
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    fun start() {
        job = scope.launch {
            val source = files
            val made = mutableListOf<File>()
            val failed = mutableListOf<String>()
            var stopped = false
            try {
                withContext(Dispatchers.IO) {
                    if (tool == ImageTool.PDF) {
                        try {
                            savePdf(context, source, pdf) { at = it; isActive }?.let(made::add)
                        } catch (e: Exception) {
                            failed += "PDF: ${e.message ?: "could not be saved"}"
                        } catch (_: OutOfMemoryError) {
                            failed += "PDF: not enough memory, try Small size"
                        }
                    } else source.forEachIndexed { i, file ->
                        ensureActive()
                        at = i
                        try {
                            made += if (tool == ImageTool.CLEAN) saveClean(file) else saveConverted(file, rule)
                        } catch (_: Exception) {
                            failed += file.name
                        } catch (_: OutOfMemoryError) {
                            failed += file.name
                        }
                    }
                }
            } catch (e: CancellationException) {
                stopped = true
                throw e
            } finally {
                // Whatever was finished before Cancel is still listed and can be undone.
                outcome = Outcome(made.toList(), failed, source.sumOf { it.length() }, stopped)
                job = null
                model.filesMade(made.map { it.path })
            }
        }
    }

    ToolSheet(close, locked = { busy.value }) {
        val count = files.size
        val pictures = if (count == 1) "1 picture" else "$count pictures"
        Text(
            when (tool) { ImageTool.RESIZE -> "Resize & convert"; ImageTool.PDF -> "Images to PDF"; ImageTool.CLEAN -> "Remove details" },
            style = MaterialTheme.typography.titleLarge,
        )
        val done = outcome
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
            Text("$pictures · ${size(files.sumOf { it.length() })}", color = colors.primary)
            if (done == null) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(files, key = { _, f -> f.path }) { i, file ->
                    Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Thumb(model.entry(file), Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)))
                        if (tool == ImageTool.PDF) Text("Page ${i + 1}", style = MaterialTheme.typography.labelSmall)
                        Row {
                            if (tool == ImageTool.PDF) com.aveonix.app.ui.WordButton({ files = files.toMutableList().also { it.add(i - 1, it.removeAt(i)) } }, Glyphs.Back, "Move earlier", modifier = Modifier.size(36.dp), enabled = i > 0 && !running)
                            com.aveonix.app.ui.WordButton({ files = files - file }, Glyphs.Close, "Leave out", modifier = Modifier.size(36.dp), enabled = count > 1 && !running)
                        }
                    }
                }
                item { com.aveonix.app.ui.WordButton({ adding = true }, Glyphs.Plus, "Add pictures", modifier = Modifier.size(72.dp), enabled = !running) }
            }
            when {
                done != null -> {
                    val after = done.made.sumOf { it.length() }
                    Text(
                        when { done.stopped -> "Stopped"; done.made.isEmpty() -> "Nothing was saved"; else -> "Saved ${done.made.size} ${if (done.made.size == 1) "file" else "files"}" },
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (done.made.isNotEmpty()) {
                        Text("${size(done.before)} before · ${size(after)} now", color = colors.onSurfaceVariant)
                        Text("In ${done.made.first().parent}. Originals are unchanged.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    done.failed.forEach { Text("Couldn\u2019t do $it", color = colors.error) }
                }
                tool == ImageTool.RESIZE -> {
                    Picks("Format", listOf(PictureFormat.KEEP to "Keep", PictureFormat.JPG to "JPG", PictureFormat.PNG to "PNG", PictureFormat.WEBP to "WebP"), rule.format) { rule = rule.copy(format = it) }
                    Picks("Scale", listOf(100 to "100%", 75 to "75%", 50 to "50%", 25 to "25%"), rule.percent) { rule = rule.copy(percent = it) }
                    Picks("Max side", listOf(0 to "Any", 3840 to "3840", 1920 to "1920", 1280 to "1280", 800 to "800"), rule.longest) { rule = rule.copy(longest = it) }
                    if (rule.format != PictureFormat.PNG) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Quality", Modifier.width(76.dp))
                        SeekBar(rule.quality.toFloat(), { rule = rule.copy(quality = it.roundToInt()) }, Modifier.weight(1f), 30f..100f)
                        Text("${rule.quality}%", Modifier.padding(start = 10.dp))
                    }
                    // A real trial on the first picture, after the finger rests.
                    val trial by produceState("Working out the size\u2026", rule, files.first()) {
                        value = "Working out the size\u2026"
                        delay(350)
                        value = withContext(Dispatchers.IO) {
                            try {
                                "First picture: ${size(files.first().length())} \u2192 ${size(convert(files.first(), rule).first.size.toLong())}"
                            } catch (_: Exception) { "Can\u2019t preview the first picture" } catch (_: OutOfMemoryError) { "Too large to preview" }
                        }
                    }
                    Text(trial, color = colors.onSurfaceVariant)
                    Text("New copies carry no location or camera details. Animations keep only the first frame.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                tool == ImageTool.PDF -> {
                    Field(pdf.name, "File name") { pdf = pdf.copy(name = it) }
                    Picks("Page", listOf(PagePaper.A4 to "A4", PagePaper.LETTER to "Letter", PagePaper.PICTURE to "Fit picture"), pdf.paper) { pdf = pdf.copy(paper = it) }
                    Picks("Margin", listOf(0 to "None", 18 to "Small", 54 to "Wide"), pdf.margin) { pdf = pdf.copy(margin = it) }
                    Picks("Detail", listOf(1240 to "Small", 2480 to "Sharp", 0 to "Full"), pdf.longest) { pdf = pdf.copy(longest = it) }
                }
                else -> {
                    val found by produceState<List<Pair<String, List<String>>>?>(null, files) {
                        value = withContext(Dispatchers.IO) { files.map { it.name to hiddenDetails(it) } }
                    }
                    val located = found?.count { "location" in it.second } ?: 0
                    Text(if (found == null) "Looking\u2026" else if (located > 0) "$located with a location" else "No locations found")
                    found?.take(30)?.forEach { (name, details) ->
                        Text("$name: ${details.joinToString().ifEmpty { "nothing obvious" }}", maxLines = 2, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Text("JPG, PNG and WebP. Picture quality is untouched. Motion-photo video is removed too.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        if (running) {
            Text("${at + 1} of $count", Modifier.padding(top = 8.dp))
            LinearProgressIndicator({ (at + 1f) / count }, Modifier.fillMaxWidth().padding(vertical = 6.dp))
            com.aveonix.app.ui.IconAct({ job?.cancel() }, Modifier.align(Alignment.End), label = "Cancel")
        } else if (done != null) {
            Row(Modifier.fillMaxWidth(), Arrangement.End) {
                if (done.made.isNotEmpty()) {
                    com.aveonix.app.ui.IconAct({
                        done.made.forEach { it.delete() }
                        model.filesMade(done.made.map { it.path })
                        outcome = null
                    }, label = "Undo")
                    com.aveonix.app.ui.IconAct({ shareFiles(context, done.made.map { it.path }) }, label = "Share")
                    com.aveonix.app.ui.IconAct({ model.showInFolder(done.made.first()) }, label = "Show")
                }
                com.aveonix.app.ui.IconAct(close, label = "Done")
            }
        } else Button(
            ::start, Modifier.fillMaxWidth().padding(top = 8.dp).height(52.dp),
            enabled = tool != ImageTool.PDF || FileNames.problem(pdf.name.trim()) == null,
        ) { Text(when (tool) { ImageTool.RESIZE -> "Save $pictures"; ImageTool.PDF -> "Make PDF"; ImageTool.CLEAN -> "Save clean copies" }) }
    }
    if (adding) Photos({ adding = false }) { more -> adding = false; files = (files + more).distinct() }
}
