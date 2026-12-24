package com.aveonix.app.ui.screens

import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.grid.items
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.Editing
import com.aveonix.app.R
import com.aveonix.app.data.openWithAnotherApp
import com.aveonix.app.data.shareFiles
import com.aveonix.app.ui.actions.CarryDock
import com.aveonix.app.ui.actions.SelectionBar
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import com.aveonix.core.FileEntry
import com.aveonix.core.FileKind
import com.aveonix.core.FileNames
import com.aveonix.core.FolderResult
import com.aveonix.core.FolderStack
import com.aveonix.core.ReadProblem
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun BrowseScreen(model: AveonixViewModel, backEnabled: Boolean, onMenu: () -> Unit) {
    val stack = model.stack ?: return
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val selecting = model.selection.isNotEmpty()
    val carry = model.carry
    val editing = model.editing

    // Folder rows report where they are, so the carry stack can find them.
    val targets = remember { mutableMapOf<String, LayoutCoordinates>() }
    var hovered by remember { mutableStateOf<String?>(null) }
    var dockBounds by remember { mutableStateOf(Rect.Zero) }

    // The sheet follows the back gesture and springs home if the finger returns.
    val back = remember { Animatable(0f) }
    var backPath by remember { mutableStateOf<String?>(null) }
    PredictiveBackHandler(enabled = backEnabled && stack.canGoUp && !selecting && editing == null) { events ->
        back.snapTo(0f)
        backPath = stack.current.path
        try {
            events.collect { back.snapTo(it.progress) }
            model.up()
        } catch (cancelled: CancellationException) {
            scope.launch { back.animateTo(0f, Motion.quick()) }
            throw cancelled
        }
    }
    // The leaving sheet keeps its size while it folds; reset only if it is opened again.
    LaunchedEffect(stack.current.path) {
        if (stack.current.path == backPath) {
            backPath = null
            back.snapTo(0f)
        }
    }
    BackHandler(enabled = backEnabled && (selecting || editing != null)) {
        when {
            model.confirmingDelete -> model.keepAfterAll()
            editing != null -> model.stopEditing()
            else -> model.clearSelection()
        }
    }
    BackHandler(enabled = backEnabled && carry != null && !stack.canGoUp && !selecting && editing == null) {
        model.cancelCarry()
    }

    fun openFile(entry: FileEntry) {
        when {
            entry.kind == FileKind.APP -> model.show(R.string.apk_later)
            entry.extension in setOf("txt", "md", "markdown", "json", "xml", "csv", "log", "kt", "java", "html") -> model.reading = entry.path
            entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO || entry.kind == FileKind.AUDIO -> {
                val all = (model.listings[stack.current.path] as? FolderResult.Success)?.entries.orEmpty()
                val media = model.shown(all).filter { it.kind == entry.kind }
                val at = media.indexOfFirst { it.path == entry.path }.coerceAtLeast(0)
                if (entry.kind == FileKind.AUDIO) model.player.play(media, at) else model.preview = media to at
            }
            !openWithAnotherApp(context, entry) -> model.show(R.string.no_app_for_file)
        }
    }

    Preview(model)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            if (selecting) {
                SelectionHeader(model.selection.size, model::clearSelection, model::selectAll)
            } else {
                ScreenHeader(folderName(model, stack.current.path), onMenu, summary(model, stack.current.path))
                Breadcrumbs(model, stack)
                FindBar(model)
            }
            if (model.selection.size > 1) {
                androidx.compose.material3.TextButton({ model.renaming = model.selection.sorted() }) {
                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.batch_rename))
                }
            }
            model.selection.singleOrNull()?.let { path ->
                androidx.compose.material3.TextButton({ model.details = path }) {
                    androidx.compose.material3.Text(androidx.compose.ui.res.stringResource(R.string.details))
                }
            }
            AnimatedContent(
                targetState = stack,
                contentKey = { it.current.path },
                transitionSpec = { unfold(initialState, targetState, reduced) },
                label = "folders",
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { shown ->
                val path = shown.current.path
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = if (path == backPath && !reduced) back.value else 0f
                            scaleX = 1f - 0.12f * p
                            scaleY = 1f - 0.12f * p
                            transformOrigin = TransformOrigin(shown.current.originX, shown.current.originY)
                            shape = RoundedCornerShape((32 * p).dp)
                            clip = p > 0f
                        }
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    FolderSheet(
                        model = model,
                        path = path,
                        canGoUp = shown.canGoUp,
                        targets = targets,
                        hovered = hovered,
                        onOpenFolder = { entry, x, y -> model.openFolder(entry.path, x, y) },
                        onOpenFile = ::openFile,
                    )
                }
            }
        }

        if (!selecting && carry == null && editing == null) {
            ExtendedFloatingActionButton(
                onClick = model::startNewFolder,
                icon = { Icon(Glyphs.Plus, contentDescription = null) },
                text = { Text(stringResource(R.string.new_folder)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = 96.dp),
            )
        }
        if (selecting) {
            val chosen = model.selection.toList()
            // From the listing already in memory, not the disk: Select all can mean hundreds.
            val shown = (model.listings[stack.current.path] as? FolderResult.Success)?.entries.orEmpty()
            val hasFolder = shown.any { it.isFolder && it.path in model.selection }
            SelectionBar(
                canRename = chosen.size == 1,
                canShare = !hasFolder,
                onCopy = { model.startCarry(move = false) },
                onMove = { model.startCarry(move = true) },
                onRename = model::startRename,
                onShare = { if (!shareFiles(context, chosen)) model.show(R.string.share_failed) },
                onDelete = model::askDelete,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            )
        } else if (carry != null && editing == null) {
            CarryDock(
                carry = carry,
                onDrag = { finger ->
                    // Never drop into a row hidden behind the dock.
                    val found = if (dockBounds.contains(finger)) {
                        null
                    } else {
                        targets.entries.firstOrNull {
                            it.key !in carry.paths && it.value.isAttached && it.value.boundsInRoot().contains(finger)
                        }?.key
                    }
                    if (found != hovered) {
                        hovered = found
                        if (found != null) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                },
                onRelease = {
                    hovered?.let(model::drop)
                    hovered = null
                },
                onPlaced = { dockBounds = it },
                onNewFolder = model::startNewFolder,
                onCancel = model::cancelCarry,
                onDrop = { model.drop(stack.current.path) },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
            )
        }
    }
}

@Composable
private fun SelectionHeader(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose) {
            Icon(Glyphs.Close, contentDescription = stringResource(R.string.action_cancel))
        }
        Text(
            pluralStringResource(R.plurals.selected_count, count, count),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        IconButton(onClick = onSelectAll) {
            Icon(Glyphs.SelectAll, contentDescription = stringResource(R.string.action_select_all))
        }
    }
}

/** "12 folders · 4 files", or nothing while loading. */
@Composable
private fun summary(model: AveonixViewModel, path: String): String? {
    val entries = (model.listings[path] as? FolderResult.Success)?.entries ?: return null
    val folders = entries.count { it.isFolder }
    val files = entries.size - folders
    return stringResource(
        R.string.folder_summary,
        pluralStringResource(R.plurals.folder_count, folders, folders),
        pluralStringResource(R.plurals.file_count, files, files),
    )
}

/** Opening grows the sheet out of the tapped row; going back folds it into the same row. */
private fun unfold(from: FolderStack, to: FolderStack, reduced: Boolean): ContentTransform {
    if (reduced) return fadeIn(Motion.fade()) togetherWith fadeOut(Motion.fade())
    val forward = to.depth > from.depth
    val level = if (forward) to.current else from.current
    val origin = TransformOrigin(level.originX, level.originY)
    val transform = if (forward) {
        (scaleIn(Motion.smooth(), initialScale = 0.7f, transformOrigin = origin) + fadeIn(Motion.quick())) togetherWith
            fadeOut(Motion.smooth())
    } else {
        fadeIn(Motion.smooth()) togetherWith
            (scaleOut(Motion.smooth(), targetScale = 0.7f, transformOrigin = origin) + fadeOut(Motion.smooth()))
    }
    transform.targetContentZIndex = to.depth.toFloat()
    return transform
}

@Composable
private fun folderName(model: AveonixViewModel, path: String): String {
    val volume = model.volumes.firstOrNull { it.path == path }
    return when {
        volume == null -> File(path).name
        volume.removable -> stringResource(R.string.storage_removable)
        else -> stringResource(R.string.storage_internal)
    }
}

@Composable
private fun Breadcrumbs(model: AveonixViewModel, stack: FolderStack) {
    if (!stack.canGoUp) return
    val state = rememberLazyListState()
    LaunchedEffect(stack.depth) { state.animateScrollToItem(stack.depth - 1) }
    LazyRow(state = state, verticalAlignment = Alignment.CenterVertically) {
        item {
            TextButton(onClick = model::up) {
                Icon(Glyphs.Back, contentDescription = stringResource(R.string.up), modifier = Modifier.size(18.dp))
            }
        }
        itemsIndexed(stack.levels) { index, level ->
            TextButton(onClick = { model.jumpTo(index) }, enabled = index < stack.depth - 1) {
                Text(folderName(model, level.path), maxLines = 1)
            }
        }
    }
}

@Composable
private fun FolderSheet(
    model: AveonixViewModel,
    path: String,
    canGoUp: Boolean,
    targets: MutableMap<String, LayoutCoordinates>,
    hovered: String?,
    onOpenFolder: (FileEntry, Float, Float) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
) {
    // Where this sheet sits, so a tapped row can be located inside it.
    var sheet by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val haptics = LocalHapticFeedback.current
    val editing = model.editing.takeIf { model.stack?.current?.path == path }
    val error = model.editError?.let { stringResource(it) }

    Box(Modifier.fillMaxSize().onGloballyPositioned { sheet = it }) {
        when (val result = model.listings[path]) {
            null -> Placeholders()
            is FolderResult.Failure -> Message(
                title = File(path).name,
                body = stringResource(
                    when (result.problem) {
                        ReadProblem.MISSING -> R.string.error_missing
                        ReadProblem.NOT_A_FOLDER -> R.string.error_not_folder
                        ReadProblem.NO_ACCESS -> R.string.error_no_access
                    },
                ),
                action = stringResource(if (canGoUp) R.string.error_go_up else R.string.error_retry),
                onAction = { if (canGoUp) model.up() else model.load(path) },
            )

            is FolderResult.Success ->
                if (result.entries.isEmpty() && editing != Editing.NewFolder) {
                    Message(
                        title = stringResource(R.string.folder_empty_title),
                        body = stringResource(R.string.folder_empty_body),
                        action = if (model.carry == null) stringResource(R.string.new_folder) else null,
                        onAction = model::startNewFolder,
                    )
                } else {
                    val entries = model.shown(result.entries)
                    val list = model.scrollState(path)
                    // Bring the name being typed into view.
                    LaunchedEffect(editing) {
                        val index = when (editing) {
                            Editing.NewFolder -> 0
                            is Editing.Rename -> entries.indexOfFirst { it.path == editing.path }
                            null -> -1
                        }
                        if (index >= 0) list.animateScrollToItem(index)
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(if (model.grid) 3 else 1),
                        state = list,
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 240.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (editing == Editing.NewFolder) {
                            item(key = "new-folder", span = { GridItemSpan(maxLineSpan) }) {
                                NameRow(
                                    kind = FileKind.FOLDER,
                                    initial = "",
                                    selectTo = 0,
                                    error = error,
                                    onChange = model::nameChanged,
                                    onDone = model::commitName,
                                    onCancel = model::stopEditing,
                                )
                            }
                        }
                        items(entries, key = { it.path }) { entry ->
                            if (model.grid && !(editing is Editing.Rename && editing.path == entry.path)) {
                                GridCell(
                                    entry, entry.path in model.selection, Modifier.animateItem(),
                                    onClick = {
                                        if (model.selection.isNotEmpty()) model.toggle(entry.path)
                                        else if (entry.isFolder) onOpenFolder(entry, 0.5f, 0.5f)
                                        else if (model.carry == null) onOpenFile(entry)
                                    },
                                    onLongClick = { if (model.carry == null) model.toggle(entry.path) },
                                )
                                return@items
                            }
                            if (editing is Editing.Rename && editing.path == entry.path) {
                                NameRow(
                                    kind = entry.kind,
                                    initial = entry.name,
                                    selectTo = FileNames.stemLength(entry.name, entry.isFolder),
                                    error = error,
                                    onChange = model::nameChanged,
                                    onDone = model::commitName,
                                    onCancel = model::stopEditing,
                                )
                                return@items
                            }
                            if (entry.isFolder) {
                                DisposableEffect(entry.path) { onDispose { targets.remove(entry.path) } }
                            }
                            EntryRow(
                                entry = entry,
                                selected = entry.path in model.selection,
                                target = hovered == entry.path,
                                carried = model.carry?.paths?.contains(entry.path) == true,
                                modifier = Modifier
                                    .animateItem()
                                    .onGloballyPositioned {
                                        if (entry.isFolder) targets[entry.path] = it
                                    },
                                onLongClick = {
                                    if (model.carry == null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        model.toggle(entry.path)
                                    }
                                },
                                onClick = { row ->
                                    val parent = sheet?.boundsInRoot()
                                    if (model.selection.isNotEmpty()) {
                                        model.toggle(entry.path)
                                    } else if (!entry.isFolder) {
                                        if (model.carry == null) onOpenFile(entry)
                                    } else if (parent == null || row == null || parent.height <= 0f) {
                                        onOpenFolder(entry, 0.5f, 0.5f)
                                    } else {
                                        val tapped = row.boundsInRoot().center
                                        onOpenFolder(
                                            entry,
                                            (tapped.x - parent.left) / parent.width,
                                            (tapped.y - parent.top) / parent.height,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
        }
    }
}

/** Loading rows in the final layout, replaced in place by the real ones. */
@Composable
private fun Placeholders() {
    val block = MaterialTheme.colorScheme.surfaceContainerHigh
    Column(Modifier.fillMaxSize().padding(ListPadding)) {
        repeat(7) { index ->
            Row(Modifier.fillMaxWidth().height(68.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(block))
                Spacer(Modifier.width(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth(if (index % 2 == 0) 0.7f else 0.5f)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(block),
                )
            }
        }
    }
}
