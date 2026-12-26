package com.aveonix.app.ui.actions

import com.aveonix.app.ui.autoFocus
import com.aveonix.app.ui.fastScroll
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.aveonix.app.ui.rememberChoice
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.openFile
import com.aveonix.core.SizeBands
import com.aveonix.app.data.shareFiles
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.screens.Thumb
import com.aveonix.app.ui.NowPlayingName
import com.aveonix.app.ui.SelectMark
import com.aveonix.app.ui.SelectionWash
import com.aveonix.app.ui.SortButton
import com.aveonix.app.ui.sortLabel
import com.aveonix.core.Arrange
import com.aveonix.core.SortOrder
import com.aveonix.app.ui.theme.Motion
import com.aveonix.core.FileEntry
import com.aveonix.core.FileKind
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Folder tabs, date sections, list or zoomable grid, and actions on a selection. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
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
        var searching by remember(title) { mutableStateOf(title == R.string.find) }
        var folder by remember(title) { mutableStateOf<String?>(null) }
        // Kept per page, by name because resource numbers change between builds.
        val key = context.resources.getResourceEntryName(title)
        var orderAt by rememberChoice("sort_$key", SortOrder.NEWEST.ordinal)
        val order = SortOrder.entries.getOrElse(orderAt) { SortOrder.NEWEST }
        var columns by rememberChoice("columns_$key", 3)
        var layout by rememberChoice("layout_$key", -1) // -1 automatic, 0 list, 1 tiles

        // Deleted files drop out as soon as the storage changes.
        // Checked off the main thread, so a large library does not stall the page.
        val checked by androidx.compose.runtime.key(title) {
            produceState<Pair<List<FileEntry>, List<FileEntry>>?>(null, all, model.revision) {
                value = all to kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { all.filter { File(it.path).exists() } }
            }
        }
        // Until the check has caught up with a new list, show that list rather than the old, empty one.
        val present = checked?.takeIf { it.first === all }?.second ?: all
        val search = title == R.string.find
        var kind by remember(title) { mutableStateOf<FileKind?>(null) }
        // Search stays on its history until something is typed or a type is picked.
        val idle = search && query.isBlank() && kind == null
        val history = remember { context.getSharedPreferences("search", 0) }
        var past by remember { mutableStateOf(history.getString("past", "").orEmpty().split('\n').filter { it.isNotBlank() }) }
        fun keep(list: List<String>) {
            past = list
            history.edit().putString("past", list.joinToString("\n")).apply()
        }
        fun savePast() {
            val text = query.trim()
            if (search && text.isNotEmpty()) keep((listOf(text) + past.filter { !it.equals(text, true) }).take(20))
        }
        val folders = remember(present) {
            present.groupingBy { File(it.path).parent.orEmpty() }.eachCount().entries.sortedByDescending { it.value }
        }
        val entries = remember(present, folder, query, order, kind, idle) {
            val kept = if (idle) emptyList() else present.filter {
                (kind == null || it.kind == kind) && (folder == null || File(it.path).parent == folder) && it.name.contains(query.trim(), ignoreCase = true)
            }
            kept.sortedWith(Arrange.files(order))
        }
        val today = stringResource(R.string.today)
        val yesterday = stringResource(R.string.yesterday)
        val sections = remember(entries, order) {
            if (order == SortOrder.LARGEST || order == SortOrder.SMALLEST) {
                entries.groupBy { SizeBands.label(it.size) }.toList()
            } else if (order != SortOrder.NEWEST && order != SortOrder.OLDEST) {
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
        val tiles = layout == 1 || (layout == -1 && (title == R.string.only_images || title == R.string.only_videos))
        val songs = entries.filter { it.kind == FileKind.AUDIO }
        val selecting = model.selection.isNotEmpty()

        fun open(entry: FileEntry) {
            if (!selecting) savePast()
            when {
                selecting -> model.toggle(entry.path)
                entry.isFolder -> model.volumes.firstOrNull { entry.path.startsWith(it.path) }?.let {
                    leave()
                    model.browse(it.path, entry.path)
                }
                else -> model.openFile(entry, entries)
            }
        }

        // The Surface also stops touches reaching the screen underneath.
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    com.aveonix.app.ui.WordButton({ if (selecting) model.clearSelection() else leave() }, if (selecting) Glyphs.Close else Glyphs.Back, stringResource(if (selecting) R.string.action_cancel else R.string.back))
                    Column(Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(
                            if (selecting) pluralStringResource(R.plurals.selected_count, model.selection.size, model.selection.size) else stringResource(title),
                            style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (selecting) Text(
                            com.aveonix.app.ui.selectedSize(model.selection.toSet()),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                        )
                        if (!selecting && entries.isNotEmpty()) Text(
                            "${entries.size} items · ${Formatter.formatFileSize(context, entries.sumOf { it.size })}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (!selecting) {
                        com.aveonix.app.ui.WordButton({ searching = !searching; query = "" }, Glyphs.Search, stringResource(R.string.find))
                        SortButton(SortOrder.entries.map(::sortLabel), order.ordinal) { orderAt = it }
                        var options by remember { mutableStateOf(false) }
                        Box {
                            com.aveonix.app.ui.WordButton({ options = true }, Glyphs.More, "More")
                            DropdownMenu(options, { options = false }) {
                                DropdownMenuItem(
                                    { Text(stringResource(if (tiles) R.string.view_list else R.string.view_grid)) },
                                    { options = false; layout = if (tiles) 0 else 1 },
                                    leadingIcon = { Icon(if (tiles) Glyphs.Rows else Glyphs.Grid, null) },
                                )
                                DropdownMenuItem(
                                    { Text(stringResource(R.string.action_select_all)) },
                                    { options = false; entries.forEach { if (it.path !in model.selection) model.toggle(it.path) } },
                                    leadingIcon = { Icon(Glyphs.SelectAll, null) },
                                )
                            }
                        }
                    }
                    if (selecting) {
                        val chosen = entries.filter { it.path in model.selection }
                        val music = chosen.filter { it.kind == FileKind.AUDIO }
                        var more by remember { mutableStateOf(false) }
                        fun carry(move: Boolean) {
                            val paths = chosen.map { it.path }
                            val first = paths.firstOrNull() ?: return
                            val root = model.volumes.firstOrNull { first.startsWith(it.path) } ?: return
                            model.collection = null
                            model.browse(root.path, File(first).parent ?: root.path)
                            paths.forEach { model.toggle(it) }
                            model.startCarry(move)
                        }
                        com.aveonix.app.ui.WordButton({ if (!shareFiles(context, model.selection.toList())) model.show(R.string.problem_failed) }, Glyphs.Share, stringResource(R.string.share))
                        com.aveonix.app.ui.WordButton(model::askDelete, Glyphs.Trash, stringResource(R.string.action_delete))
                        Box {
                            com.aveonix.app.ui.WordButton({ more = true }, Glyphs.More, stringResource(R.string.info))
                            DropdownMenu(more, { more = false }) {
                                @Composable
                                fun item(label: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, act: () -> Unit) =
                                    DropdownMenuItem({ Text(stringResource(label)) }, { more = false; act() }, leadingIcon = { Icon(icon, null) })
                                val liked = chosen.isNotEmpty() && chosen.all { it.path in model.favorites }
                                item(if (liked) R.string.starred else R.string.favorite_short, if (liked) Glyphs.StarFilled else Glyphs.Star) {
                                    chosen.filter { it.path !in model.favorites }.forEach { model.toggleFavorite(it.path) }
                                    model.clearSelection()
                                }
                                if (music.isNotEmpty()) {
                                    item(R.string.play, Glyphs.Play) { model.clearSelection(); model.player.play(music, 0) }
                                    item(R.string.add_to_playlist, Glyphs.Rows) { model.clearSelection(); model.audioPage = AudioPage.AddTo(music.map { it.path }) }
                                    item(R.string.play_next, Glyphs.Plus) { model.clearSelection(); model.player.playNext(music) }
                                    item(R.string.shuffle, Glyphs.Shuffle) { model.clearSelection(); model.player.play(music.shuffled(), 0) }
                                }
                                item(R.string.action_select_all, Glyphs.SelectAll) { entries.forEach { if (it.path !in model.selection) model.toggle(it.path) } }
                                item(R.string.copy_label, Glyphs.Copy) { carry(false) }
                                item(R.string.move_label, Glyphs.Move) { carry(true) }
                                if (chosen.size > 1) item(R.string.batch_rename, Glyphs.Rename) { model.renaming = chosen.map { it.path }.sorted() }
                                if (chosen.isNotEmpty() && chosen.all { com.aveonix.app.data.isPhoto(it.path) }) {
                                    listOf(Triple("Resize & convert", Glyphs.Resize, com.aveonix.app.ImageTool.RESIZE), Triple("Make PDF", Glyphs.Document, com.aveonix.app.ImageTool.PDF), Triple("Remove details", Glyphs.Wand, com.aveonix.app.ImageTool.CLEAN)).forEach { (label, icon, tool) ->
                                        DropdownMenuItem({ Text(label) }, { more = false; model.openImages(tool, chosen.map { it.path }) }, leadingIcon = { Icon(icon, null) })
                                    }
                                }
                                if (chosen.size == 2) DropdownMenuItem({ Text("Compare") }, { more = false; model.compare(chosen.map { it.path }) }, leadingIcon = { Icon(Glyphs.Copy, null) })
                                if (chosen.size == 1) item(R.string.info, Glyphs.Info) { model.details = chosen.first().path }
                                if (chosen.size == 1 && com.aveonix.core.FileKinds.of(chosen.first().path) == com.aveonix.core.FileKind.AUDIO) item(R.string.set_as, Glyphs.Audio) { model.setAs = chosen.first().path }
                                item(R.string.move_to_vault, Glyphs.Lock) { model.moveToVault(chosen.map { it.path }) }
                            }
                        }
                    }
                }
                AnimatedVisibility(searching) {
                    OutlinedTextField(
                        query, { query = it }, Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp).autoFocus(), singleLine = true,
                        shape = androidx.compose.foundation.shape.CircleShape, placeholder = { Text(stringResource(R.string.search_hint)) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { savePast() }),
                    )
                }
                // Albums as small prints.
                if (folders.size > 1 && !idle) LazyRow(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(listOf<String?>(null) + folders.map { it.key }) { path ->
                        Column(Modifier.width(60.dp).clickable { folder = path }, horizontalAlignment = Alignment.CenterHorizontally) {
                            present.firstOrNull { path == null || File(it.path).parent == path }?.let {
                                Thumb(it, Modifier.size(52.dp).border(if (folder == path) 3.dp else 0.dp, if (folder == path) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(10.dp)).padding(3.dp).clip(RoundedCornerShape(8.dp)))
                            }
                            Text(path?.let { File(it).name } ?: stringResource(R.string.all), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                val films = entries.filter { it.kind == FileKind.VIDEO }
                // Pages holding several types get one row of filters instead of stacked play buttons.
                val mixed = search || (present.any { it.kind == FileKind.AUDIO } && present.any { it.kind == FileKind.VIDEO })
                if (mixed && !selecting) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        FileKind.IMAGE to R.string.only_images, FileKind.VIDEO to R.string.only_videos, FileKind.AUDIO to R.string.only_audio,
                        FileKind.DOCUMENT to R.string.only_docs, FileKind.APP to R.string.apps, FileKind.ARCHIVE to R.string.archives,
                    ).forEach { (type, label) ->
                        com.aveonix.app.ui.Pick(kind == type, stringResource(label), Glyphs.of(type)) { kind = if (kind == type) null else type; folder = null }
                    }
                }
                if (!mixed && songs.isNotEmpty() && !selecting) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ model.player.play(songs, 0) }) { Text(stringResource(R.string.play_all)) }
                    OutlinedButton({ model.player.play(songs.shuffled(), 0) }) { Text(stringResource(R.string.shuffle)) }
                    OutlinedButton({ model.audioPage = AudioPage.Playlists }) { Text(stringResource(R.string.playlists)) }
                    OutlinedButton({ model.audioPage = AudioPage.History }) { Text(stringResource(R.string.history)) }
                }
                if (!mixed && films.isNotEmpty() && !selecting) Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ model.video.open(films, 0) }) { Text(stringResource(R.string.play_all)) }
                    OutlinedButton({ model.video.open(films.shuffled(), 0) }) { Text(stringResource(R.string.shuffle)) }
                    OutlinedButton({ model.audioPage = AudioPage.Watching }) { Text(stringResource(R.string.continue_watching)) }
                }
                if (idle && past.isNotEmpty()) Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.history), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    com.aveonix.app.ui.IconAct({ keep(emptyList()) }, label = stringResource(R.string.clear_history))
                }
                if (idle) androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(past, key = { it }) { text ->
                        Row(Modifier.fillMaxWidth().clickable { query = text }.padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(text, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            com.aveonix.app.ui.WordButton({ keep(past - text) }, Glyphs.Close, stringResource(R.string.remove_label))
                        }
                    }
                }
                if (model.pageLoading && !idle) LinearProgressIndicator(Modifier.fillMaxWidth())
                else if (entries.isEmpty() && !idle) Text(stringResource(R.string.nothing_yet), Modifier.padding(16.dp))

                val grid = rememberLazyGridState()
                var sortedBy by remember { mutableStateOf(order) }
                LaunchedEffect(order) { if (sortedBy != order) { sortedBy = order; grid.scrollToItem(0) } }
                LazyVerticalGrid(
                    GridCells.Fixed(if (tiles) columns else 1),
                    state = grid,
                    // Pinch to change how many tiles fit across.
                    modifier = Modifier.weight(1f).fastScroll(grid, if (model.player.current != null) 180.dp else 0.dp).pointerInput(Unit) {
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
                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    sections.forEach { (heading, files) ->
                        if (heading.isNotEmpty()) item(key = "h:$heading", span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.animateItem().padding(start = 10.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(heading, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                com.aveonix.app.ui.WordButton({
                                    val missing = files.filter { it.path !in model.selection }
                                    (if (missing.isEmpty()) files else missing).forEach { model.toggle(it.path) }
                                }, Glyphs.SelectAll, stringResource(R.string.action_select_all))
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
                                    if (selected) Box(Modifier.fillMaxSize().background(SelectionWash))
                                    if (selecting) SelectMark(selected, Modifier.align(Alignment.BottomEnd))
                                }
                            } else {
                                Row(
                                    press.clip(RoundedCornerShape(24.dp))
                                        .background(if (selected) SelectionWash else Color.Transparent)
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Thumb(entry, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
                                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                        if (entry.path == model.player.current?.path) NowPlayingName(entry.name, Modifier.fillMaxWidth())
                                        else Text(entry.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                        com.aveonix.app.ui.screens.DeviceTag(entry.path)
                                        Text(
                                            "$size, ${DateUtils.getRelativeTimeSpanString(entry.modified)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (selecting) {
                                        SelectMark(selected)
                                    } else {
                                        Box {
                                            var more by remember { mutableStateOf(false) }
                                            com.aveonix.app.ui.WordButton({ more = true }, Glyphs.More, stringResource(R.string.info))
                                            DropdownMenu(more, { more = false }) {
                                                @Composable
                                                fun item(label: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, act: () -> Unit) =
                                                    DropdownMenuItem({ Text(stringResource(label)) }, { more = false; act() }, leadingIcon = { Icon(icon, null) })
                                                item(R.string.open_label, Glyphs.PlayLine) { open(entry) }
                                                item(R.string.info, Glyphs.Info) { model.details = entry.path }
                                                if (com.aveonix.core.FileKinds.of(entry.path) == com.aveonix.core.FileKind.AUDIO) item(R.string.set_as, Glyphs.Audio) { model.setAs = entry.path }
                                                if (com.aveonix.core.FileKinds.of(entry.name) == com.aveonix.core.FileKind.AUDIO) item(R.string.edit_audio, Glyphs.Scissors) { model.audioEdit = entry.path }
                                                if (com.aveonix.core.FileKinds.of(entry.name) == com.aveonix.core.FileKind.VIDEO) item(R.string.open_in_editor, Glyphs.Edit) { model.videoEdit = entry.path }
                                                item(R.string.share, Glyphs.Share) { shareFiles(context, listOf(entry.path)) }
                                                item(if (entry.path in model.favorites) R.string.starred else R.string.favorite_short, if (entry.path in model.favorites) Glyphs.StarFilled else Glyphs.Star) { model.toggleFavorite(entry.path) }
                                                item(R.string.move_to_vault, Glyphs.Lock) { model.moveToVault(listOf(entry.path)) }
                                                item(R.string.delete_label, Glyphs.Trash) { model.toggle(entry.path); model.askDelete() }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }
}
