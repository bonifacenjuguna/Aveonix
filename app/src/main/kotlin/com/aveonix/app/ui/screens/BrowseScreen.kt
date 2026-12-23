package com.aveonix.app.ui.screens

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.data.openWithAnotherApp
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.FileEntry
import com.aveonix.core.FileKind
import com.aveonix.core.FolderResult
import com.aveonix.core.FolderStack
import com.aveonix.core.Format
import com.aveonix.core.ReadProblem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun BrowseScreen(model: AveonixViewModel, backEnabled: Boolean, onMenu: () -> Unit) {
    val stack = model.stack ?: return
    val reduced = LocalReducedMotion.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val noApp = stringResource(R.string.no_app_for_file)
    val apkLater = stringResource(R.string.apk_later)

    // The sheet follows the back gesture and springs home if the finger returns.
    val back = remember { Animatable(0f) }
    var backPath by remember { mutableStateOf<String?>(null) }
    PredictiveBackHandler(enabled = backEnabled && stack.canGoUp) { events ->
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

    fun openFile(entry: FileEntry) {
        val message = when {
            entry.kind == FileKind.APP -> apkLater
            openWithAnotherApp(context, entry) -> null
            else -> noApp
        }
        if (message != null) scope.launch { snackbar.showSnackbar(message) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            ScreenHeader(folderName(model, stack.current.path), onMenu)
            Breadcrumbs(model, stack)
            AnimatedContent(
                targetState = stack,
                contentKey = { it.current.path },
                transitionSpec = { unfold(initialState, targetState, reduced) },
                label = "folders",
                modifier = Modifier.fillMaxSize(),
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
                        onOpenFolder = { entry, x, y -> model.openFolder(entry.path, x, y) },
                        onOpenFile = ::openFile,
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 104.dp))
    }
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
    onOpenFolder: (FileEntry, Float, Float) -> Unit,
    onOpenFile: (FileEntry) -> Unit,
) {
    // Where this sheet sits, so a tapped row can be located inside it.
    var sheet by remember { mutableStateOf<LayoutCoordinates?>(null) }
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
                if (result.entries.isEmpty()) {
                    Message(
                        title = stringResource(R.string.folder_empty_title),
                        body = stringResource(R.string.folder_empty_body),
                    )
                } else {
                    LazyColumn(
                        state = model.scrollState(path),
                        contentPadding = ListPadding,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(result.entries, key = { it.path }) { entry ->
                            EntryRow(entry) { row ->
                                val parent = sheet?.boundsInRoot()
                                if (!entry.isFolder) {
                                    onOpenFile(entry)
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
                            }
                        }
                    }
                }
        }
    }
}

@Composable
private fun EntryRow(entry: FileEntry, onClick: (LayoutCoordinates?) -> Unit) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val tint = kindTint(entry.kind)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .onGloballyPositioned { coordinates = it }
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick(coordinates?.takeIf { it.isAttached }) }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Glyphs.of(entry.kind), contentDescription = null, tint = tint)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                details(entry),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun details(entry: FileEntry): String {
    val first = if (!entry.isFolder) {
        Format.size(entry.size)
    } else {
        when (val count = entry.childCount) {
            null -> stringResource(R.string.restricted)
            0 -> stringResource(R.string.item_count_zero)
            else -> pluralStringResource(R.plurals.item_count, count, count)
        }
    }
    if (entry.modified <= 0L) return first
    val date = remember(entry.modified) { DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(entry.modified)) }
    return "$first  ·  $date"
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
