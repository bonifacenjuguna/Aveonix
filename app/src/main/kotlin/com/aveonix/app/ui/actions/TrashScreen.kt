package com.aveonix.app.ui.actions

import com.aveonix.app.ui.fastScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import com.aveonix.app.ui.Pick
import com.aveonix.app.ui.SelectMark
import com.aveonix.app.ui.SelectionWash
import com.aveonix.app.ui.rememberChoice
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.screens.Thumb
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import com.aveonix.core.FileEntry
import com.aveonix.core.Trash
import com.aveonix.core.Trashed
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private enum class TrashOrder(val label: Int) {
    SOON(R.string.trash_sort_soon),
    NEW(R.string.trash_sort_new),
    BIG(R.string.trash_sort_big),
    NAME(R.string.trash_sort_name),
}

private sealed interface TrashSheet {
    data object Settings : TrashSheet
    data class Details(val entry: Trashed) : TrashSheet
    data class Remove(val entries: List<Trashed>) : TrashSheet
}

@Composable
fun TrashScreen(model: AveonixViewModel) {
    val entries = model.trash ?: return
    Dialog(model::closeTrash, DialogProperties(usePlatformDefaultWidth = false)) {
        val context = LocalContext.current
        val reduced = LocalReducedMotion.current
        var orderAt by rememberChoice("trash_order", TrashOrder.SOON.ordinal)
        val order = TrashOrder.entries.getOrElse(orderAt) { TrashOrder.SOON }
        var selecting by remember { mutableStateOf(false) }
        var chosen by remember { mutableStateOf(emptySet<String>()) }
        var sheet by remember { mutableStateOf<TrashSheet?>(null) }
        var leaving by remember { mutableStateOf(emptyList<Trashed>()) }
        val now = remember(entries, model.trashDays) { System.currentTimeMillis() }
        val picked = entries.filter { it.box.path in chosen }
        fun amount(bytes: Long) = Formatter.formatShortFileSize(context, bytes)
        fun stop() {
            selecting = false
            chosen = emptySet()
        }
        fun toggle(list: List<Trashed>) {
            val keys = list.map { it.box.path }.toSet()
            chosen = if (chosen.containsAll(keys)) chosen - keys else chosen + keys
            selecting = true
        }
        BackHandler(sheet != null || selecting) { if (sheet != null) sheet = null else stop() }

        // Rows slide away first, then the files are removed.
        LaunchedEffect(leaving) {
            if (leaving.isNotEmpty()) {
                if (!reduced) delay(550)
                model.purge(leaving)
                leaving = emptyList()
                stop()
            }
        }

        val sorted = remember(entries, order) {
            when (order) {
                TrashOrder.SOON -> entries.sortedBy { it.at }
                TrashOrder.NEW -> entries.sortedByDescending { it.at }
                TrashOrder.BIG -> entries.sortedByDescending { it.size }
                TrashOrder.NAME -> entries.sortedBy { it.from.name.lowercase() }
            }
        }
        // Ending soon is split into batches that can be picked together.
        val groups: List<Pair<Int?, List<Trashed>>> = if (order != TrashOrder.SOON) listOf(null to sorted) else {
            sorted.groupBy {
                val left = Trash.daysLeft(it, model.trashDays, now)
                if (left <= 1) R.string.trash_group_today else if (left <= 7) R.string.trash_group_week else R.string.trash_group_later
            }.map { it.key to it.value }
        }.map { (title, list) -> title to list.sortedByDescending { it.item.isDirectory } }

        Surface(Modifier.fillMaxSize()) {
            Box {
                Column(Modifier.safeDrawingPadding()) {
                    Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        com.aveonix.app.ui.WordButton({ if (selecting) stop() else model.closeTrash() }, if (selecting) Glyphs.Close else Glyphs.Back, stringResource(R.string.close))
                        Text(
                            if (selecting) pluralStringResource(R.plurals.trash_items, picked.size, picked.size) else stringResource(R.string.drawer_trash),
                            Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.headlineSmall,
                        )
                        if (selecting) com.aveonix.app.ui.WordButton({ toggle(entries) }, Glyphs.SelectAll, stringResource(R.string.trash_select_all), words = false)
                        else {
                            if (entries.isNotEmpty()) com.aveonix.app.ui.WordButton({ selecting = true }, Glyphs.Check, stringResource(R.string.trash_select), words = false)
                            com.aveonix.app.ui.WordButton({ sheet = TrashSheet.Settings }, Glyphs.Gear, stringResource(R.string.trash_settings), words = false)
                        }
                    }
                    // The rule in force, tappable to change it.
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer).clickable { sheet = TrashSheet.Settings }.padding(18.dp),
                    ) {
                        Text(amount(entries.sumOf { it.size }), style = MaterialTheme.typography.headlineLarge)
                        Text(pluralStringResource(R.plurals.trash_items, entries.size, entries.size))
                        Text(
                            if (model.trashOn) stringResource(R.string.trash_keeps) + " " + pluralStringResource(R.plurals.trash_days, model.trashDays, model.trashDays)
                            else stringResource(R.string.trash_off_short),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (entries.size > 1) Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        Arrangement.spacedBy(8.dp),
                    ) {
                        TrashOrder.entries.forEach { Pick(order == it, stringResource(it.label)) { orderAt = it.ordinal } }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (entries.isEmpty()) Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Glyphs.Trash, null, Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
                            Text(stringResource(R.string.trash_empty), Modifier.padding(top = 12.dp))
                        }
                        val scroll = rememberLazyListState()
                var sortedBy by remember { mutableStateOf(orderAt) }
                LaunchedEffect(orderAt) { if (sortedBy != orderAt) { sortedBy = orderAt; scroll.scrollToItem(0) } }
                        LazyColumn(Modifier.fillMaxSize().fastScroll(scroll), state = scroll, contentPadding = PaddingValues(vertical = 8.dp)) {
                            groups.forEach { (title, list) ->
                                if (title != null) item(key = title) {
                                    Row(
                                        Modifier.fillMaxWidth().clickable { toggle(list) }.padding(start = 20.dp, end = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                        Checkbox(list.all { it.box.path in chosen }, { toggle(list) })
                                    }
                                }
                                items(list, key = { it.box.path }) { entry ->
                                    val at = leaving.indexOfFirst { it.box.path == entry.box.path }
                                    val away by animateFloatAsState(
                                        if (at >= 0 && !reduced) 1f else 0f,
                                        tween(320, delayMillis = at.coerceIn(0, 7) * 30, easing = FastOutLinearInEasing), label = "away",
                                    )
                                    Line(
                                        entry, model.trashDays, now, amount(entry.size), selecting, entry.box.path in chosen,
                                        Modifier.animateItem().graphicsLayer {
                                            translationX = away * size.width
                                            rotationZ = away * 8f
                                            alpha = 1f - away
                                        },
                                        onTap = { if (selecting) toggle(listOf(entry)) else sheet = TrashSheet.Details(entry) },
                                        onHold = { toggle(listOf(entry)) },
                                    )
                                }
                            }
                        }
                    }
                    if (entries.isNotEmpty()) Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        Arrangement.spacedBy(12.dp),
                    ) {
                        if (selecting) {
                            FilledTonalButton({ model.restore(picked); stop() }, Modifier.weight(1f), enabled = picked.isNotEmpty()) {
                                Text(stringResource(R.string.restore))
                            }
                            Danger(stringResource(R.string.trash_forever), Modifier.weight(1f), picked.isNotEmpty()) { sheet = TrashSheet.Remove(picked) }
                        } else {
                            Danger(stringResource(R.string.empty_trash), Modifier.fillMaxWidth(), true) { sheet = TrashSheet.Remove(entries) }
                        }
                    }
                }

                when (val open = sheet) {
                    null -> {}
                    TrashSheet.Settings -> Panel({ sheet = null }) {
                        var on by remember { mutableStateOf(model.trashOn) }
                        var days by remember { mutableIntStateOf(model.trashDays) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.trash_use), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                            Switch(on, { on = it })
                        }
                        if (!on) Text(stringResource(R.string.trash_off_note))
                        Text(stringResource(R.string.trash_keeps) + " " + pluralStringResource(R.plurals.trash_days, days, days))
                        com.aveonix.app.ui.SeekBar(days.toFloat(), { days = it.roundToInt() }, valueRange = 1f..90f)
                        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                            listOf(1, 7, 30, 60, 90).forEach { Pick(days == it, "$it") { days = it } }
                        }
                        val lost = entries.count { Trash.expired(it, days, now) }
                        Button({ model.chooseTrash(on, days); sheet = null }, Modifier.fillMaxWidth()) {
                            Text(if (lost > 0) stringResource(R.string.trash_save_delete, lost) else stringResource(R.string.trash_save))
                        }
                    }
                    is TrashSheet.Details -> Panel({ sheet = null }) {
                        val entry = open.entry
                        Text(entry.from.name, style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.trash_from, entry.from.parent.orEmpty()), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val date = DateFormat.getMediumDateFormat(context).format(Date(Trash.deadline(entry, model.trashDays)))
                        Text(stringResource(R.string.trash_on_date, date))
                        Button({ model.restore(listOf(entry)); sheet = null }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.restore)) }
                        FilledTonalButton({ model.keepLonger(listOf(entry)); sheet = null }, Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.trash_keep))
                        }
                        Danger(stringResource(R.string.trash_forever), Modifier.fillMaxWidth(), true) { sheet = TrashSheet.Remove(listOf(entry)) }
                    }
                    is TrashSheet.Remove -> Panel({ sheet = null }) {
                        val list = open.entries
                        DeleteSummary(
                            pluralStringResource(R.plurals.delete_forever_title, list.size, list.size),
                            list.map { it.item.path },
                            stringResource(R.string.trash_cancel_note),
                            true,
                        )
                        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                            FilledTonalButton({ sheet = null }, Modifier.weight(1f).height(54.dp)) {
                                Text(stringResource(R.string.action_cancel))
                            }
                            Button(
                                { sheet = null; leaving = list },
                                Modifier.weight(1.4f).height(54.dp), enabled = model.busy == null,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                            ) { Text(stringResource(R.string.trash_forever), maxLines = 1) }
                        }
                    }
                }

                Clearing(model, ::amount)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Line(
    entry: Trashed,
    days: Int,
    now: Long,
    size: String,
    selecting: Boolean,
    chosen: Boolean,
    modifier: Modifier,
    onTap: () -> Unit,
    onHold: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val left = Trash.daysLeft(entry, days, now)
    val urgent = left <= 3
    val tint = if (urgent) colors.error else colors.primary
    val date = DateFormat.getMediumDateFormat(context).format(Date(Trash.deadline(entry, days)))
    val preview = remember(entry.box.path) {
        FileEntry(entry.from.name, entry.item.path, entry.item.isDirectory, entry.size, entry.item.lastModified(), null)
    }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clip(RoundedCornerShape(18.dp))
            .background(colors.surfaceContainerLow).background(if (chosen) SelectionWash else Color.Transparent)
            .combinedClickable(onClick = onTap, onLongClick = onHold).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Thumb(preview, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(entry.from.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(size, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Text(stringResource(R.string.trash_on_date, date), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        // While selecting, the mark takes the far end; otherwise a ring runs out as the deadline nears.
        if (selecting) SelectMark(chosen) else Box(Modifier.size(52.dp), Alignment.Center) {
            val track = colors.outlineVariant
            Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                drawCircle(track, style = Stroke(3.dp.toPx()))
                drawArc(tint, -90f, 360f * (left.toFloat() / days).coerceIn(0f, 1f), false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
            Text(if (left <= 1) "<1d" else "${left}d", style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
private fun Danger(text: String, modifier: Modifier, enabled: Boolean, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Button(
        click, modifier.height(52.dp), enabled,
        colors = ButtonDefaults.buttonColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer),
    ) {
        Icon(Glyphs.Trash, null, Modifier.size(18.dp))
        Text(text, Modifier.padding(start = 8.dp), maxLines = 1)
    }
}

/** A sheet drawn inside the Trash window, so it is always on top of it. */
@Composable
private fun Panel(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val rise = remember { MutableTransitionState(false).apply { targetState = true } }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).pointerInput(Unit) { detectTapGestures { onDismiss() } }) {
        AnimatedVisibility(rise, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(Motion.smooth()) { it }) {
            Surface(
                Modifier.fillMaxWidth().pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(
                    Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    Arrangement.spacedBy(10.dp),
                    content = content,
                )
            }
        }
    }
}

/** While files go, pieces spiral into a closing ring; a tick then draws itself. */
@Composable
private fun Clearing(model: AveonixViewModel, amount: (Long) -> String) {
    val done = model.trashDone
    val working = model.busy
    if (done == null && working == null) return
    val reduced = LocalReducedMotion.current
    val colors = MaterialTheme.colorScheme
    val spin = if (reduced) 0f else rememberInfiniteTransition(label = "vortex").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "spin",
    ).value
    val finish = remember { Animatable(0f) }
    LaunchedEffect(done) {
        finish.snapTo(if (reduced) 1f else 0f)
        if (done != null) {
            finish.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            delay(900)
            model.trashDone = null
        }
    }
    Column(
        Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.94f)).pointerInput(Unit) { detectTapGestures { } },
        Arrangement.Center,
        Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(200.dp)) {
            val radius = size.minDimension / 2
            if (done == null) {
                repeat(36) {
                    val t = (spin + it / 36f) % 1f
                    val angle = (it * 2.4f + t * 3f) * PI.toFloat()
                    val from = center + Offset(cos(angle), sin(angle)) * (radius * (1f - t))
                    drawCircle(colors.primary, 5.dp.toPx() * (1f - t) + 1f, from, alpha = t.coerceAtLeast(0.2f))
                }
            } else {
                val t = finish.value
                drawCircle(colors.primary, radius * 0.55f, style = Stroke(5.dp.toPx()))
                drawCircle(colors.primary, radius * (0.55f + 0.45f * t), style = Stroke(3.dp.toPx()), alpha = 1f - t)
                val a = center + Offset(-radius * 0.24f, 0f)
                val b = center + Offset(-radius * 0.06f, radius * 0.18f)
                val c = center + Offset(radius * 0.27f, -radius * 0.17f)
                val first = (t * 2).coerceAtMost(1f)
                val second = (t * 2 - 1).coerceAtLeast(0f)
                drawLine(colors.primary, a, a + (b - a) * first, 7.dp.toPx(), StrokeCap.Round)
                if (second > 0f) drawLine(colors.primary, b, b + (c - b) * second, 7.dp.toPx(), StrokeCap.Round)
            }
        }
        if (done == null) {
            Text(stringResource(R.string.trash_clearing) + " " + ((working?.fraction ?: 0f) * 100).roundToInt() + "%")
        } else {
            Text(
                if (done.restored) stringResource(R.string.trash_back) else stringResource(R.string.trash_freed, amount(done.bytes)),
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(pluralStringResource(R.plurals.trash_items, done.count, done.count))
            if (done.failed > 0) Text(stringResource(R.string.trash_partial, done.failed), color = colors.error)
        }
    }
}
