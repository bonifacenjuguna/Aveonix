package com.aveonix.app.ui.actions

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.data.openWithAnotherApp
import com.aveonix.app.data.shareFiles
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.screens.Thumb
import com.aveonix.app.ui.theme.Motion
import com.aveonix.core.FileEntry
import com.aveonix.core.FileKind
import java.io.File
import java.text.DateFormat
import java.util.Date

private enum class Order(val label: Int) {
    NEWEST(R.string.sort_newest), OLDEST(R.string.sort_oldest), LARGEST(R.string.sort_largest), NAME(R.string.sort_name)
}

/** Folder tabs, date sections, list or zoomable grid, and actions on a selection. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CollectionPage(model: AveonixViewModel) {
    var last by remember { mutableStateOf<Pair<Int, List<FileEntry>>?>(null) }
    model.collection?.let { last = it }
    fun leave() {
        model.clearSelection()
        model.collection = null
    }
    BackHandler(enabled = model.collection != null) {
        if (model.selection.isNotEmpty()) model.clearSelection() else leave()
    }
    AnimatedVisibility(
        model.collection != null,
        enter = scaleIn(Motion.smooth(), 0.85f, TransformOrigin(0.5f, 0.7f)) + fadeIn(Motion.quick()),
        exit = scaleOut(Motion.quick(), 0.9f) + fadeOut(Motion.quick()),
    ) {
        val (title, all) = last ?: return@AnimatedVisibility
        val context = LocalContext.current
        var query by remember(title) { mutableStateOf("") }
        var searching by remember(title) { mutableStateOf(false) }
        var folder by remember(title) { mutableStateOf<String?>(null) }
        var order by remember(title) { mutableStateOf(Order.NEWEST) }
        var columns by remember(title) { mutableIntStateOf(3) }
        var grid by remember(title) { mutableStateOf<Boolean?>(null) }
        var menu by remember { mutableStateOf(false) }

        // Deleted files drop out as soon as the storage changes.
        val present = remember(all, model.revision) { all.filter { File(it.path).exists() } }
        val folders = remember(present) {
            present.groupingBy { File(it.path).parent.orEmpty() }.eachCount().entries.sortedByDescending { it.value }
        }
        val entries = remember(present, folder, query, order) {
            val kept = present.filter {
                (folder == null || File(it.path).parent == folder) && it.name.contains(query.trim(), ignoreCase = true)
            }
            when (order) {
                Order.NEWEST -> kept.sortedByDescending { it.modified }
                Order.OLDEST -> kept.sortedBy { it.modified }
                Order.LARGEST -> kept.sortedByDescending { it.size }
                Order.NAME -> kept.sortedBy { it.name.lowercase() }
            }
        }
        val today = stringResource(R.string.today)
        val yesterday = stringResource(R.string.yesterday)
        val sections = remember(entries, order) {
            if (order == Order.LARGEST || order == Order.NAME) {
                listOf("" to entries)
            } else {
                val format = DateFormat.getDateInstance(DateFormat.LONG)
                entries.groupBy {
                    when {
                        DateUtils.isToday(it.modified) -> today
                        DateUtils.isToday(it.modified + DateUtils.DAY_IN_MILLIS) -> yesterday
                        else -> format.format(Date(it.modified))
                    }
                }.toList()
            }
        }
        val visual = present.isNotEmpty() && present.all { it.kind == FileKind.IMAGE || it.kind == FileKind.VIDEO }
        val tiles = grid ?: visual
        val songs = entries.filter { it.kind == FileKind.AUDIO }
        val selecting = model.selection.isNotEmpty()

        fun open(entry: FileEntry) {
            when {
                selecting -> model.toggle(entry.path)
                entry.isFolder -> model.volumes.firstOrNull { entry.path.startsWith(it.path) }?.let {
                    leave()
                    model.browse(it.path, entry.path)
                }
                entry.kind == FileKind.AUDIO -> model.player.play(songs, songs.indexOf(entry))
                entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO -> {
                    val same = entries.filter { it.kind == entry.kind }
                    model.preview = same to same.indexOf(entry)
                }
                !openWithAnotherApp(context, entry) -> model.show(R.string.no_app_for_file)
            }
        }

        // The Surface also stops touches reaching the screen underneath.
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding()) {
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ if (selecting) model.clearSelection() else leave() }) {
                        Icon(if (selecting) Glyphs.Close else Glyphs.Back, stringResource(R.string.back))
                    }
                    Text(
                        if (selecting) "${model.selection.size}" else stringResource(title),
                        Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall,
                    )
                    if (selecting) {
                        IconButton({
                            if (!shareFiles(context, model.selection.toList())) model.show(R.string.problem_failed)
                        }) { Icon(Glyphs.Share, stringResource(R.string.share)) }
                        IconButton(model::askDelete) { Icon(Glyphs.Trash, stringResource(R.string.action_delete)) }
                    } else {
                        TextButton({ searching = !searching; query = "" }) { Text(stringResource(R.string.find)) }
                        TextButton({ grid = !tiles }) { Text(stringResource(if (tiles) R.string.view_list else R.string.view_grid)) }
                        Box {
                            TextButton({ menu = true }) { Text(stringResource(order.label)) }
                            DropdownMenu(menu, { menu = false }) {
                                Order.entries.forEach {
                                    DropdownMenuItem({ Text(stringResource(it.label)) }, { order = it; menu = false })
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(searching) {
                    OutlinedTextField(
                        query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp), singleLine = true,
                        shape = RoundedCornerShape(16.dp), placeholder = { Text(stringResource(R.string.search_hint)) },
                    )
                }
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(folder == null, { folder = null }, { Text("${stringResource(R.string.all)}  ${present.size}") })
                    }
                    items(folders.size) { i ->
                        val (path, count) = folders[i]
                        FilterChip(folder == path, { folder = path }, { Text("${File(path).name}  $count") })
                    }
                }
                if (songs.isNotEmpty() && !selecting) Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ model.player.play(songs, 0) }) { Text(stringResource(R.string.play_all)) }
                    OutlinedButton({ model.player.play(songs.shuffled(), 0) }) { Text(stringResource(R.string.shuffle)) }
                }
                if (model.pageLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (entries.isEmpty()) Text(stringResource(R.string.nothing_yet), Modifier.padding(16.dp))

                LazyVerticalGrid(
                    GridCells.Fixed(if (tiles) columns else 1),
                    // Pinch to change how many tiles fit across.
                    modifier = Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var zoom = 1f
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.size > 1) {
                                    zoom *= event.calculateZoom()
                                    if (zoom > 1.25f || zoom < 0.8f) {
                                        columns = (columns + if (zoom > 1f) -1 else 1).coerceIn(2, 5)
                                        zoom = 1f
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    },
                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 200.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    sections.forEach { (heading, files) ->
                        if (heading.isNotEmpty()) item(key = "h:$heading", span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.animateItem().padding(start = 10.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(heading, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                IconButton({
                                    val missing = files.filter { it.path !in model.selection }
                                    (if (missing.isEmpty()) files else missing).forEach { model.toggle(it.path) }
                                }) { Icon(Glyphs.SelectAll, stringResource(R.string.select_day)) }
                            }
                        }
                        items(files, key = { it.path }) { entry ->
                            val selected = entry.path in model.selection
                            val size = Formatter.formatShortFileSize(context, entry.size)
                            val press = Modifier.animateItem().combinedClickable(
                                onClick = { open(entry) }, onLongClick = { model.toggle(entry.path) },
                            )
                            if (tiles) {
                                Box(press.aspectRatio(1f).clip(RoundedCornerShape(if (selected) 32.dp else 14.dp))) {
                                    Thumb(entry, Modifier.fillMaxSize())
                                    Text(
                                        size,
                                        Modifier.align(Alignment.TopEnd).padding(6.dp)
                                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                        color = Color.White, style = MaterialTheme.typography.labelSmall,
                                    )
                                    if (selected) Box(
                                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center,
                                    ) { Icon(Glyphs.Check, null, tint = MaterialTheme.colorScheme.onPrimary) }
                                }
                            } else {
                                Row(
                                    press.clip(RoundedCornerShape(18.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Thumb(entry, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
                                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                        Text(entry.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                        Text(
                                            "$size, ${DateUtils.getRelativeTimeSpanString(entry.modified)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    TextButton({ model.details = entry.path }) { Text(stringResource(R.string.info)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
