@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aveonix.app.ui.actions

import android.content.ClipData
import android.content.ClipboardManager
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import com.aveonix.app.ui.Pick
import com.aveonix.app.ui.screens.Thumb
import com.aveonix.core.*
import java.io.File
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

@Composable
internal fun ToolSheet(close: () -> Unit, locked: () -> Boolean = { false }, content: @Composable ColumnScope.() -> Unit) = ModalBottomSheet(
    onDismissRequest = close,
    // While a job runs, a swipe or Back cannot drop it half way.
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !locked() }),
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
) { Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp).imePadding(), content = content) }

@Composable
internal fun <T> Picks(label: String, options: List<Pair<T, String>>, chosen: T, pick: (T) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(76.dp))
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) { options.forEach { (value, name) -> Pick(chosen == value, name) { pick(value) } } }
    }
}

@Composable
internal fun Field(value: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), change: (String) -> Unit) =
    OutlinedTextField(value, change, modifier, singleLine = true, label = { Text(label) }, shape = CircleShape)

private val places = listOf(Place.OFF to "Off", Place.BEFORE to "Before", Place.AFTER to "After")

@Composable
fun RenameSheet(model: AveonixViewModel, paths: List<String>) {
    var rule by remember(paths) { mutableStateOf(RenameRule()) }
    var start by remember(paths) { mutableStateOf("1") }
    val files = remember(paths) { paths.map(::File) }
    val plan = remember(rule, model.revision) { BatchRename.plan(files, rule) }
    val ready = plan.count { it.state == RenameState.READY }
    val blocked = plan.count { it.state == RenameState.TAKEN || it.state == RenameState.INVALID }
    val colors = MaterialTheme.colorScheme
    ToolSheet({ model.renaming = null }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Rename ${files.size} items", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            if (rule != RenameRule()) com.aveonix.app.ui.IconAct({ rule = RenameRule(); start = "1" }, label = "Reset")
        }
        // Options and preview scroll together; the button stays put.
        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Field(rule.base, "New name (empty keeps each name)") { v ->
                    // One shared name needs numbers, so switch them on.
                    rule = rule.copy(base = v, number = if (rule.base.isEmpty() && v.isNotEmpty() && rule.number == Place.OFF) Place.AFTER else rule.number)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(rule.find, "Find", Modifier.weight(1f)) { rule = rule.copy(find = it) }
                    Field(rule.replace, "Replace with", Modifier.weight(1f)) { rule = rule.copy(replace = it) }
                }
                if (rule.find.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Match capitals", Modifier.weight(1f))
                    Switch(rule.matchCase, { rule = rule.copy(matchCase = it) })
                }
                Picks("Letters", listOf(LetterCase.KEEP to "Keep", LetterCase.LOWER to "abc", LetterCase.UPPER to "ABC", LetterCase.TITLE to "Abc"), rule.case) { rule = rule.copy(case = it) }
                Picks("Date", places, rule.date) { rule = rule.copy(date = it) }
                if (rule.date != Place.OFF) Picks("Format", listOf("yyyy-MM-dd" to "Y-M-D", "dd-MM-yyyy" to "D-M-Y", "yyyyMMdd_HHmm" to "With time"), rule.datePattern) { rule = rule.copy(datePattern = it) }
                Picks("Number", places, rule.number) { rule = rule.copy(number = it) }
                if (rule.number != Place.OFF) {
                    Picks("Digits", listOf(1 to "1", 2 to "01", 3 to "001", 4 to "0001"), rule.digits) { rule = rule.copy(digits = it) }
                    Field(start, "Start at") { v -> start = v.filter(Char::isDigit).take(6); rule = rule.copy(start = start.toIntOrNull() ?: 1) }
                    Text("Numbers follow the order below.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                HorizontalDivider(Modifier.padding(top = 8.dp), color = colors.outlineVariant)
            }
            items(plan, key = { it.from.path }) { item ->
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(item.from.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    val (text, ink) = when (item.state) {
                        RenameState.READY -> item.to.name to colors.primary
                        RenameState.SAME -> "No change" to colors.onSurfaceVariant
                        RenameState.TAKEN -> "${item.to.name} · name already used" to colors.error
                        RenameState.INVALID -> "Name not allowed. Avoid / \\ : * ? \" < > |" to colors.error
                    }
                    Text(text, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (blocked > 0) Text("$blocked will be skipped. Nothing gets overwritten.", color = colors.error, style = MaterialTheme.typography.bodySmall)
        Button({ model.batchRename(rule) }, Modifier.fillMaxWidth().padding(top = 8.dp).height(52.dp), enabled = ready > 0) {
            Text(if (ready == 1) "Rename 1 item" else "Rename $ready items")
        }
    }
}

@Composable
fun CompareSheet(model: AveonixViewModel, paths: List<String>) {
    val context = LocalContext.current
    val files = remember(paths) { paths.map(::File) }
    var progress by remember(paths) { mutableFloatStateOf(0f) }
    var failed by remember(paths) { mutableStateOf(false) }
    // Closing the sheet cancels the read.
    val result by produceState<Comparison?>(null, paths) {
        value = withContext(Dispatchers.IO) {
            val job = this
            runCatching { Compare.files(files[0], files[1], { job.ensureActive(); false }) { progress = it } }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) failed = true else throw it }.getOrNull()
        }
    }
    val colors = MaterialTheme.colorScheme
    val close = { model.comparing = null }
    ToolSheet(close) {
        val found = result
        Text(
            when {
                failed -> "Couldn\u2019t read a file"
                found == null -> "Comparing\u2026 ${(progress * 100).toInt()}%"
                found.same -> "Identical"
                else -> "Different"
            },
            style = MaterialTheme.typography.headlineSmall,
        )
        if (found == null && !failed) LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().padding(vertical = 8.dp))
        if (found != null) Text(
            if (found.same) "Every byte matches, even if names or dates differ."
            else "First difference at byte ${"%,d".format(found.firstDifference!! + 1)}. ${"%,d".format(found.differing)} positions differ.",
            color = colors.onSurfaceVariant,
        )
        files.forEachIndexed { i, file ->
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumb(model.entry(file), Modifier.size(48.dp).clip(CircleShape))
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(file.name, maxLines = 2, overflow = TextOverflow.MiddleEllipsis)
                    Text(file.parent.orEmpty(), maxLines = 1, overflow = TextOverflow.StartEllipsis, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Text(
                        "${Formatter.formatFileSize(context, file.length())} (${"%,d".format(file.length())} B) · ${DateFormat.getMediumDateFormat(context).format(Date(file.lastModified()))}",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    )
                }
                if (found?.same == true) com.aveonix.app.ui.WordButton({ close(); model.askDelete(setOf(file.path)) }, com.aveonix.app.ui.icons.Glyphs.Trash, "Delete this copy")
            }
            if (found != null) {
                val hash = if (i == 0) found.hashA else found.hashB
                Text(
                    "SHA-256 ${hash.take(16)}\u2026  Tap to copy",
                    Modifier.fillMaxWidth().clickable {
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("SHA-256", hash))
                    }.padding(vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        com.aveonix.app.ui.IconAct(close, Modifier.align(Alignment.End), label = if (found == null && !failed) "Cancel" else "Done")
    }
}
