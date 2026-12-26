package com.aveonix.app.ui.lock

import com.aveonix.app.ui.autoFocus
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.aveonix.app.ui.fastScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import android.graphics.BitmapFactory
import android.text.format.DateFormat
import android.text.format.Formatter
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.ui.SelectMark
import com.aveonix.app.ui.actions.HoldButton
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.FileKind
import com.aveonix.core.NaturalOrder
import com.aveonix.core.VaultSecret
import com.aveonix.core.VaultItem
import java.util.Date

internal enum class Shelf(val title: String, val kind: FileKind) {
    PHOTOS("Photos", FileKind.IMAGE),
    VIDEOS("Videos", FileKind.VIDEO),
    AUDIO("Audio", FileKind.AUDIO),
    DOCUMENTS("Documents", FileKind.DOCUMENT),
    APPS("Apps", FileKind.APP),
    ARCHIVES("Archives", FileKind.ARCHIVE),
    OTHER("Other", FileKind.OTHER),
}

private enum class Order(val label: String) { NEWEST("Newest first"), OLDEST("Oldest first"), NAME("Name"), LARGEST("Largest first") }

/** Everything behind the password: categories, their files, adding and viewing. */
@Composable
internal fun VaultContents(model: AveonixViewModel, lock: () -> Unit) {
    val vault = model.vault
    var shelf by remember { mutableStateOf<Shelf?>(null) }
    var adding by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<VaultItem?>(null) }
    var deleting by remember { mutableStateOf(emptyList<VaultItem>()) }

    BlockScreenshots()

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                val item = viewing
                val open = shelf
                when {
                    item != null -> VaultViewer(model, item, { viewing = null }, { deleting = listOf(item) })
                    adding -> VaultPicker(model, open?.kind) { adding = false }
                    password -> ChangePassword(model) { password = false }
                    open != null -> ShelfPage(model, open, { shelf = null }, { adding = true }, { viewing = it }, { deleting = it })
                    else -> Home(model, lock, { shelf = it }, { adding = true }, { password = true })
                }
            }
            Progress(model)
        }
        if (deleting.isNotEmpty()) {
            BackHandler { deleting = emptyList() }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { deleting = emptyList() })
            Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), tonalElevation = 3.dp) {
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    Text(
                        if (deleting.size == 1) "Delete “${deleting[0].name}”?" else "Delete ${deleting.size} files?",
                        style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text("This is permanent. Nothing goes to Trash.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HoldButton("Hold to delete", Modifier.fillMaxWidth()) {
                        vault.delete(deleting)
                        deleting = emptyList()
                        viewing = null
                    }
                    com.aveonix.app.ui.IconAct({ deleting = emptyList() }, label = "Cancel")
                }
            }
        }
    }
}

/**
 * No screenshots, screen recording or recent-apps preview while the vault is open.
 * Its menus and dialogs inherit this; leaving the vault lifts it for the rest of the app.
 */
@Composable
private fun BlockScreenshots() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}

@Composable
private fun Progress(model: AveonixViewModel) {
    val job = model.vault.job ?: return
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${job.title} · ${job.index} of ${job.count}", style = MaterialTheme.typography.labelLarge)
            Text(job.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator({ job.fraction }, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        com.aveonix.app.ui.WordButton(model.vault::cancelJob, Glyphs.Close, "Stop")
    }
}

@Composable
private fun Home(model: AveonixViewModel, lock: () -> Unit, open: (Shelf) -> Unit, add: () -> Unit, password: () -> Unit) {
    val context = LocalContext.current
    val files = model.vault.items
    var menu by remember { mutableStateOf(false) }
    val groups = remember(files) { files.groupBy { it.kind } }
    Column(Modifier.fillMaxSize()) {
        VaultBar("Vault", lock) {
            com.aveonix.app.ui.WordButton(lock, Glyphs.Lock, "Lock vault", words = false)
            Box {
                com.aveonix.app.ui.WordButton({ menu = true }, Glyphs.More, "More")
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Change password") }, { menu = false; password() })
                }
            }
        }
        val scroll = rememberLazyListState()
        LazyColumn(Modifier.weight(1f).fastScroll(scroll), state = scroll) {
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Text(Formatter.formatFileSize(context, files.sumOf { it.size }), style = MaterialTheme.typography.displaySmall)
                    Text(
                        when {
                            model.vault.damaged -> "The vault list cannot be read. Nothing has been changed."
                            files.isEmpty() -> "Nothing hidden yet"
                            files.size == 1 -> "1 file, encrypted"
                            else -> "${files.size} files, encrypted"
                        },
                        color = if (model.vault.damaged) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(Shelf.entries) { shelf ->
                val inside = groups[shelf.kind].orEmpty()
                Row(
                    Modifier.fillMaxWidth().clickable { open(shelf) }.padding(horizontal = 24.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val tint = kindTint(shelf.kind)
                    Box(Modifier.size(46.dp).background(tint.copy(alpha = 0.14f), CircleShape), Alignment.Center) {
                        Icon(Glyphs.of(shelf.kind), null, Modifier.size(22.dp), tint = tint)
                    }
                    Text(shelf.title, Modifier.weight(1f).padding(start = 16.dp), style = MaterialTheme.typography.titleMedium)
                    Text("${inside.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Icon(Glyphs.Chevron, null, Modifier.padding(start = 8.dp).size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Button(add, Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).height(54.dp)) {
            Icon(Glyphs.Plus, null, Modifier.size(20.dp))
            Text("Add files", Modifier.padding(start = 8.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfPage(
    model: AveonixViewModel,
    shelf: Shelf,
    back: () -> Unit,
    add: () -> Unit,
    view: (VaultItem) -> Unit,
    delete: (List<VaultItem>) -> Unit,
) {
    val context = LocalContext.current
    val visual = shelf == Shelf.PHOTOS || shelf == Shelf.VIDEOS
    var gridAt by com.aveonix.app.ui.rememberChoice("vault_grid_$visual", if (visual) 1 else 0)
    val grid = gridAt == 1
    var orderAt by com.aveonix.app.ui.rememberChoice("vault_order_$visual", Order.NEWEST.ordinal)
    val order = Order.entries.getOrElse(orderAt) { Order.NEWEST }
    var sorting by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf<String?>(null) }
    var chosenIds by remember { mutableStateOf(emptySet<String>()) }
    var renaming by remember { mutableStateOf<VaultItem?>(null) }
    var details by remember { mutableStateOf<VaultItem?>(null) }

    val all = model.vault.items
    val shown = remember(all, order, search) {
        val mine = all.filter { it.kind == shelf.kind && (search == null || it.name.contains(search.orEmpty(), ignoreCase = true)) }
        when (order) {
            Order.NEWEST -> mine.sortedByDescending { it.added }
            Order.OLDEST -> mine.sortedBy { it.added }
            Order.NAME -> mine.sortedWith { a, b -> NaturalOrder.compare(a.name, b.name) }
            Order.LARGEST -> mine.sortedByDescending { it.size }
        }
    }
    val chosen = shown.filter { it.id in chosenIds }
    val selecting = chosen.isNotEmpty()
    fun toggle(item: VaultItem) {
        chosenIds = if (item.id in chosenIds) chosenIds - item.id else chosenIds + item.id
    }
    BackHandler {
        when {
            selecting -> chosenIds = emptySet()
            search != null -> search = null
            else -> back()
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (selecting) VaultBar("${chosen.size} selected", { chosenIds = emptySet() }) {
            com.aveonix.app.ui.WordButton({ chosenIds = shown.map { it.id }.toSet() }, Glyphs.SelectAll, "Select all", words = false)
        } else VaultBar(shelf.title, back, "${shown.size} · ${Formatter.formatShortFileSize(context, shown.sumOf { it.size })}") {
            com.aveonix.app.ui.WordButton({ search = if (search == null) "" else null }, Glyphs.Search, "Search")
            Box {
                com.aveonix.app.ui.WordButton({ sorting = true }, Glyphs.Sort, "Sort", words = false)
                DropdownMenu(sorting, { sorting = false }) {
                    Order.entries.forEach { choice ->
                        DropdownMenuItem(
                            { Text(choice.label) }, { orderAt = (choice).ordinal; sorting = false },
                            trailingIcon = if (choice == order) ({ Icon(Glyphs.Check, "Chosen") }) else null,
                        )
                    }
                }
            }
            if (visual) com.aveonix.app.ui.WordButton({ gridAt = 1 - gridAt }, if (grid) Glyphs.Rows else Glyphs.Grid, if (grid) "List" else "Grid", words = false)
            com.aveonix.app.ui.WordButton(add, Glyphs.Plus, "Add files", words = false)
        }
        search?.let { typed ->
            OutlinedTextField(
                typed, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).autoFocus(),
                singleLine = true, shape = CircleShape, placeholder = { Text("Search ${shelf.title.lowercase()}") },
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(32.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                    Hero(Glyphs.of(shelf.kind), if (search == null) "No ${shelf.title.lowercase()} yet" else "No matches", if (search == null) "Files you move in appear here." else "Try another name.")
                    if (search == null) FilledTonalButton(add) { Text("Add files") }
                }
            } else if (grid) {
                val grid = rememberLazyGridState()
                LazyVerticalGrid(GridCells.Adaptive(110.dp), Modifier.fastScroll(grid), grid, contentPadding = PaddingValues(4.dp)) {
                    items(shown, key = { it.id }) { item ->
                        val picked = item.id in chosenIds
                        Box(
                            Modifier.padding(2.dp).aspectRatio(1f).clip(RoundedCornerShape(if (picked) 36.dp else 8.dp))
                                .combinedClickable(onClick = { if (selecting) toggle(item) else view(item) }, onLongClick = { toggle(item) }),
                        ) {
                            VaultThumb(model, item, Modifier.fillMaxSize())
                            if (picked) SelectMark(true, Modifier.align(Alignment.TopEnd))
                        }
                    }
                }
            } else {
                val rows = rememberLazyListState()
                LazyColumn(Modifier.fastScroll(rows), state = rows) {
                    items(shown, key = { it.id }) { item ->
                        var more by remember { mutableStateOf(false) }
                        val picked = item.id in chosenIds
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (picked) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                .combinedClickable(onClick = { if (selecting) toggle(item) else view(item) }, onLongClick = { toggle(item) })
                                .padding(start = 20.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VaultThumb(model, item, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(item.name, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                Text(
                                    "${Formatter.formatShortFileSize(context, item.size)} · ${DateFormat.getMediumDateFormat(context).format(Date(item.added))}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (selecting) SelectMark(picked, Modifier.padding(end = 12.dp)) else Box {
                                com.aveonix.app.ui.WordButton({ more = true }, Glyphs.More, "More")
                                DropdownMenu(more, { more = false }) {
                                    @Composable
                                    fun entry(label: String, icon: ImageVector, act: () -> Unit) =
                                        DropdownMenuItem({ Text(label) }, { more = false; act() }, leadingIcon = { Icon(icon, null) })
                                    entry("Open", Glyphs.Eye) { view(item) }
                                    entry("Move out", Glyphs.Unlock) { model.vault.moveOut(listOf(item)) }
                                    entry("Rename", Glyphs.Rename) { renaming = item }
                                    entry("Info", Glyphs.Info) { details = item }
                                    entry("Delete", Glyphs.Trash) { delete(listOf(item)) }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (selecting) Row(Modifier.fillMaxWidth().padding(8.dp), Arrangement.SpaceEvenly) {
            TextButton({ model.vault.moveOut(chosen); chosenIds = emptySet() }, enabled = model.vault.job == null) {
                Icon(Glyphs.Unlock, null, Modifier.size(20.dp))
                Text("Move out", Modifier.padding(start = 8.dp))
            }
            if (chosen.size == 1) {
                TextButton({ renaming = chosen[0] }) { Icon(Glyphs.Rename, null, Modifier.size(20.dp)); Text("Rename", Modifier.padding(start = 8.dp)) }
            }
            TextButton({ delete(chosen) }) {
                Icon(Glyphs.Trash, null, Modifier.size(20.dp))
                Text("Delete", Modifier.padding(start = 8.dp))
            }
        }
    }

    renaming?.let { item ->
        var name by remember(item.id) { mutableStateOf(item.name) }
        var bad by remember(item.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename") },
            text = {
                OutlinedTextField(
                    name, { name = it; bad = false }, singleLine = true, isError = bad,
                    supportingText = if (bad) ({ Text("That name cannot be used") }) else null,
                )
            },
            confirmButton = {
                com.aveonix.app.ui.IconAct({ model.vault.rename(item, name) { ok -> if (ok) { renaming = null; chosenIds = emptySet() } else bad = true } }, label = "Rename")
            },
            dismissButton = { com.aveonix.app.ui.IconAct({ renaming = null }, label = "Cancel") },
        )
    }
    details?.let { item -> Details(item) { details = null } }
}

@Composable
internal fun Details(item: VaultItem, close: () -> Unit) {
    val context = LocalContext.current
    val format = DateFormat.getMediumDateFormat(context)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(item.name) },
        text = {
            Text(
                "Size: ${Formatter.formatFileSize(context, item.size)}\n" +
                    "Added: ${format.format(Date(item.added))}\n" +
                    "Modified: ${format.format(Date(item.modified))}\n" +
                    "Came from: ${item.from}",
            )
        },
        confirmButton = { com.aveonix.app.ui.IconAct(close, label = "Close") },
    )
}

@Composable
private fun VaultThumb(model: AveonixViewModel, item: VaultItem, modifier: Modifier) {
    val picture by produceState<android.graphics.Bitmap?>(null, item.id) {
        value = model.vault.thumbnail(item)?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }
    val tint = kindTint(item.kind)
    Box(modifier.background(tint.copy(alpha = 0.14f)), Alignment.Center) {
        val shown = picture
        if (shown == null) Icon(Glyphs.of(item.kind), null, tint = tint)
        else Image(shown.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (shown != null && item.kind == FileKind.VIDEO) Icon(Glyphs.Play, null, tint = Color.White)
    }
}

@Composable
private fun ChangePassword(model: AveonixViewModel, back: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf(false) }
    BackHandler(onBack = back)
    Door("Change password", back) {
        Secret(current, "Current password", show, { show = !show }) { current = it; problem = false }
        Secret(password, "New password", show, { show = !show }) { password = it }
        Secret(again, "Type it again", show, { show = !show }) { again = it }
        Text(
            if (problem) "The current password is not right, or you must wait before trying again" else lengthHint(password, again),
            style = MaterialTheme.typography.bodySmall,
            color = if (problem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            {
                working = true
                model.vault.changePassword(current, password) { ok ->
                    working = false
                    if (ok) back() else problem = true
                }
            },
            Modifier.fillMaxWidth().height(54.dp),
            enabled = !working && VaultSecret.fits(current) && VaultSecret.fits(password) && password == again,
        ) { Text("Change password") }
    }
}
