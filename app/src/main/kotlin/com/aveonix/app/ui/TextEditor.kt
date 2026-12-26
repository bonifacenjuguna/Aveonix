package com.aveonix.app.ui

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileKinds
import com.aveonix.core.FileNames
import com.aveonix.core.TextEdit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MOST_EDIT = 300_000L

/** One file being edited. Held by the view model so turning the phone keeps the work. */
class TextSession(val path: String, text: String, private val bom: Boolean, private val crlf: Boolean, var stamp: Long) {
    var value by mutableStateOf(TextFieldValue(text))
    var saved by mutableStateOf(text)
    var past by mutableStateOf(listOf<TextFieldValue>())
    var future by mutableStateOf(listOf<TextFieldValue>())
    var leaving by mutableStateOf(false)
    private var last = 0L
    val dirty get() = value.text != saved

    fun change(next: TextFieldValue, group: Boolean = true) {
        if (next.text != value.text) {
            val now = System.currentTimeMillis()
            // Quick typing undoes as one step.
            if (!group || past.isEmpty() || now - last > 800) past = (past + value).takeLast(100)
            last = if (group) now else 0
            future = emptyList()
        }
        value = next
    }

    fun undo() { past.lastOrNull()?.let { future = future + value; value = it; past = past.dropLast(1); last = 0 } }
    fun redo() { future.lastOrNull()?.let { past = past + value; value = it; future = future.dropLast(1); last = 0 } }

    fun onDisk() = (if (bom) "\uFEFF" else "") + (if (crlf) value.text.replace("\n", "\r\n") else value.text)

    companion object {
        fun open(file: File): TextSession? {
            if (file.length() > MOST_EDIT) return null
            val stamp = file.lastModified()
            val raw = TextEdit.decode(file.readBytes()) ?: return null
            val body = raw.removePrefix("\uFEFF")
            return TextSession(file.path, body.replace("\r\n", "\n"), body.length < raw.length, "\r\n" in body, stamp)
        }
    }
}

@Composable
fun TextEditor(model: AveonixViewModel, session: TextSession, close: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("reader", 0) }
    var wrap by remember { mutableStateOf(prefs.getBoolean("wrap", true)) }
    var numbers by remember { mutableStateOf(prefs.getBoolean("numbers", true)) }
    var size by remember { mutableIntStateOf(prefs.getInt("textSize", 14)) }
    var finding by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var going by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var jump by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    val down = rememberScrollState()
    val across = rememberScrollState()
    val scope = rememberCoroutineScope()
    val text = session.value.text
    val found = remember(text, query, finding) { if (finding) TextEdit.matches(text, query) else emptyList() }
    var current by remember(query) { mutableIntStateOf(0) }
    val file = File(session.path)
    val json = FileKinds.extensionOf(session.path) == "json"

    fun say(message: String) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    fun save(copy: Boolean, then: () -> Unit = {}) {
        if (busy) return
        if (!copy && file.lastModified() != session.stamp) return say("This file changed elsewhere. Save a copy instead.")
        busy = true
        val snapshot = session.value.text
        val out = session.onDisk()
        scope.launch {
            val target = withContext(Dispatchers.IO) {
                runCatching {
                    val to = if (!copy) file else FileNames.free(file.parentFile!!, "${file.nameWithoutExtension} (copy).${file.extension}", false)
                    TextEdit.safeWrite(to, out)
                    to
                }.getOrNull()
            }
            busy = false
            if (target == null) return@launch say("Could not save. The original is unchanged.")
            // A copy leaves the original unsaved, so only a real save clears the warning.
            if (!copy) { session.saved = snapshot; session.stamp = target.lastModified() }
            say(if (copy) "Saved ${target.name}" else "Saved")
            model.refresh()
            then()
        }
    }

    fun show(at: Int, length: Int) {
        session.value = session.value.copy(selection = TextRange(at, at + length))
        jump = at
    }

    fun step(by: Int) {
        if (found.isEmpty()) return
        current = (current + by + found.size) % found.size
        show(found[current], query.length)
    }

    fun replace(all: Boolean) {
        if (found.isEmpty()) return
        val next = if (all) text.replace(query, replacement, ignoreCase = true)
        else found[current.coerceAtMost(found.lastIndex)].let { text.replaceRange(it, it + query.length, replacement) }
        session.change(TextFieldValue(next, TextRange(session.value.selection.start.coerceAtMost(next.length))), group = false)
    }

    LaunchedEffect(jump, layout) {
        val at = jump ?: return@LaunchedEffect
        val l = layout ?: return@LaunchedEffect
        val safe = at.coerceAtMost(l.layoutInput.text.length)
        down.animateScrollTo((l.getLineTop(l.getLineForOffset(safe)) - 100).toInt().coerceAtLeast(0))
        if (!wrap) across.animateScrollTo((l.getHorizontalPosition(safe, true) - 100).toInt().coerceAtLeast(0))
        jump = null
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            BarIcon(Glyphs.Back, "Back") { if (session.dirty) session.leaving = true else close() }
            Text(
                (if (session.dirty) "\u2022 " else "") + file.name,
                Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
            )
            BarIcon(Glyphs.Undo, "Undo") { session.undo() }
            BarIcon(Glyphs.Redo, "Redo") { session.redo() }
            BarIcon(Glyphs.Search, "Find and replace") { finding = !finding }
            BarIcon(Glyphs.Save, "Save") { if (session.dirty) save(false) }
            Box {
                BarIcon(Glyphs.More, "More") { menu = true }
                DropdownMenu(menu, { menu = false }) {
                    fun pick(act: () -> Unit) = { menu = false; act() }
                    MenuRow("Save a copy", Glyphs.Copy, pick { save(true) })
                    MenuRow("Go to line", Glyphs.Down, pick { going = "" })
                    MenuRow(if (wrap) "Turn wrap off" else "Wrap lines", Glyphs.Rows, pick { wrap = !wrap; prefs.edit().putBoolean("wrap", wrap).apply() })
                    MenuRow(if (numbers) "Hide line numbers" else "Line numbers", if (numbers) Glyphs.EyeOff else Glyphs.Eye, pick { numbers = !numbers; prefs.edit().putBoolean("numbers", numbers).apply() })
                    MenuRow("Text size: $size", Glyphs.Resize, pick { size = if (size >= 22) 10 else size + 2; prefs.edit().putInt("textSize", size).apply() })
                    if (json) MenuRow("Check and format JSON", Glyphs.Code, pick {
                        TextEdit.formatJson(text).fold(
                            { session.change(TextFieldValue(it), group = false); say("Valid JSON, formatted") },
                            { say(it.message ?: "Not valid JSON") },
                        )
                    })
                }
            }
        }
        if (finding) {
            Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(query, { query = it }, Modifier.weight(1f), placeholder = { Text("Find") }, singleLine = true,
                    suffix = { Text(if (found.isEmpty()) "0" else "${current.coerceAtMost(found.lastIndex) + 1}/${found.size}") })
                BarIcon(Glyphs.Previous, "Previous match") { step(-1) }
                BarIcon(Glyphs.Next, "Next match") { step(1) }
            }
            Row(Modifier.padding(start = 12.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(replacement, { replacement = it }, Modifier.weight(1f), placeholder = { Text("Replace with") }, singleLine = true)
                BarIcon(Glyphs.Check, "Replace this match", words = true) { replace(false) }
                BarIcon(Glyphs.SelectAll, "Replace all", words = true) { replace(true) }
            }
        }
        val style = TextStyle(MaterialTheme.colorScheme.onSurface, size.sp, fontFamily = FontFamily.Monospace)
        val faint = style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
        val mark = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        val measurer = rememberTextMeasurer()
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val height = constraints.maxHeight
            val tall = maxHeight - 16.dp
            val digits = text.count { it == '\n' }.plus(1).toString().length
            val gutter = with(LocalDensity.current) { measurer.measure("0".repeat(digits), faint).size.width.toDp() } + 12.dp
            Row(Modifier.fillMaxSize().verticalScroll(down).padding(8.dp)) {
                if (numbers) Box(Modifier.width(gutter).drawBehind {
                    val l = layout ?: return@drawBehind
                    val body = l.layoutInput.text
                    var number = 0
                    for (row in 0 until l.lineCount) {
                        val start = l.getLineStart(row)
                        if (start > 0 && body[start - 1] != '\n') continue
                        number++
                        val top = l.getLineTop(row)
                        if (top > down.value + height) break
                        if (l.getLineBottom(row) >= down.value) drawText(measurer.measure(number.toString(), faint), topLeft = androidx.compose.ui.geometry.Offset(0f, top))
                    }
                })
                Box(if (wrap) Modifier.weight(1f) else Modifier.weight(1f).horizontalScroll(across)) {
                    BasicTextField(
                        session.value, { session.change(it) },
                        (if (wrap) Modifier.fillMaxWidth() else Modifier).heightIn(min = tall).drawBehind {
                            val l = layout ?: return@drawBehind
                            val at = found.getOrNull(current) ?: return@drawBehind
                            if (at + query.length <= l.layoutInput.text.length) drawPath(l.getPathForRange(at, at + query.length), mark)
                        },
                        textStyle = style, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        onTextLayout = { layout = it },
                    )
                }
            }
        }
    }

    going?.let { typed ->
        fun go() { typed.toIntOrNull()?.let { show(TextEdit.lineStart(text, it), 0) }; going = null }
        AlertDialog(
            { going = null },
            confirmButton = { IconAct({ go() }, label = "Go", icon = Glyphs.Check) },
            dismissButton = { IconAct({ going = null }, label = "Cancel") },
            title = { Text("Go to line") },
            text = { OutlinedTextField(typed, { going = it.filter(Char::isDigit) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) },
        )
    }
    if (session.leaving) AlertDialog(
        { session.leaving = false },
        confirmButton = { IconAct({ session.leaving = false; save(false, close) }, label = "Save") },
        dismissButton = {
            Row {
                IconAct({ close() }, label = "Discard", icon = Glyphs.Trash)
                IconAct({ session.leaving = false }, label = "Keep editing", icon = Glyphs.Edit)
            }
        },
        title = { Text("Unsaved changes") },
        text = { Text("Save changes to ${file.name}?") },
    )
}
