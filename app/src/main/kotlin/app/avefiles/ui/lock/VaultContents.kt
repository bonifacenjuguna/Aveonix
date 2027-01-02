package app.avefiles.ui.lock

import androidx.compose.foundation.layout.width
import androidx.activity.compose.LocalActivity
import android.view.WindowManager
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import app.avefiles.ui.rememberChoice

import app.avefiles.Words
import app.avefiles.ui.IconAct
import app.avefiles.ui.WordButton
import androidx.compose.ui.res.stringResource
import app.avefiles.R

import app.avefiles.ui.autoFocus
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import app.avefiles.ui.fastScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import android.graphics.BitmapFactory
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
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
import app.avefiles.AveFilesViewModel
import app.avefiles.ui.SelectMark
import app.avefiles.ui.actions.RedButton
import app.avefiles.ui.icons.Glyphs
import app.avefiles.ui.theme.kindTint
import app.avefiles.core.FileKind
import app.avefiles.core.NaturalOrder
import app.avefiles.core.VaultSecret
import app.avefiles.core.VaultItem
import java.util.Date

internal enum class Shelf(val titleId: Int, val kind: FileKind) {
    PHOTOS(R.string.w_photos, FileKind.IMAGE),
    VIDEOS(R.string.w_videos, FileKind.VIDEO),
    AUDIO(R.string.w_audio, FileKind.AUDIO),
    DOCUMENTS(R.string.w_documents, FileKind.DOCUMENT),
    APPS(R.string.apk_files, FileKind.APP),
    ARCHIVES(R.string.w_archives, FileKind.ARCHIVE),
    OTHER(R.string.w_other, FileKind.OTHER);
    val title: String get() = Words.of(titleId)
}

private enum class Order(val labelId: Int) { NEWEST(R.string.w_newest_first), OLDEST(R.string.w_oldest_first), NAME(R.string.w_name), LARGEST(R.string.w_largest_first);
    val label: String get() = Words.of(labelId)
}

/** Everything behind the password: categories, their files, adding and viewing. */
@Composable
internal fun VaultContents(model: AveFilesViewModel, lock: () -> Unit) {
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
                    // A fresh viewer for each item, so nothing of the last one is ever shown as the next.
                    item != null -> key(item.id) { VaultViewer(model, item, { viewing = null }, { deleting = listOf(item) }, { viewing = it }) }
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
            Surface(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp).fillMaxWidth(),
                shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 16.dp,
            ) {
                Column(Modifier.padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    Text(
                        if (deleting.size == 1) Words.of(R.string.m_134_delete, deleting[0].name) else Words.count(R.plurals.delete_files, deleting.size),
                        style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(stringResource(R.string.ui_this_is_permanent_nothing_goes_to_trash), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
                        androidx.compose.material3.FilledTonalButton({ deleting = emptyList() }, Modifier.weight(1f).heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.s_22_cancel), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        }
                        RedButton(stringResource(R.string.w_delete), Modifier.weight(1f)) {
                            vault.delete(deleting) { model.burstCentre = false; model.burst++ }
                            deleting = emptyList()
                            viewing = null
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Progress(model: AveFilesViewModel) {
    val job = model.vault.job ?: return
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${job.title} · ${job.index} / ${job.count}", style = MaterialTheme.typography.labelLarge)
            Text(job.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LinearProgressIndicator({ job.fraction }, Modifier.fillMaxWidth().padding(top = 6.dp))
        }
        WordButton(model.vault::cancelJob, Glyphs.Close, stringResource(R.string.s_71_stop))
    }
}

@Composable
private fun Home(model: AveFilesViewModel, lock: () -> Unit, open: (Shelf) -> Unit, add: () -> Unit, password: () -> Unit) {
    val context = LocalContext.current
    val files = model.vault.items
    var menu by remember { mutableStateOf(false) }
    val groups = remember(files) { files.groupBy { it.kind } }
    Column(Modifier.fillMaxSize()) {
        VaultBar(stringResource(R.string.s_72_vault), lock) {
            WordButton(lock, Glyphs.Lock, stringResource(R.string.s_73_lock_vault), words = false)
            Box {
                WordButton({ menu = true }, Glyphs.More, stringResource(R.string.s_3_more))
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text(stringResource(R.string.ui_change_password)) }, { menu = false; password() })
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
                            model.vault.damaged -> Words.of(R.string.m_136_the_vault_list_cannot_be_read)
                            files.isEmpty() -> Words.of(R.string.m_137_nothing_hidden_yet)
                            else -> Words.of(R.string.z_enc, Words.count(R.plurals.file_count, files.size))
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
            Text(stringResource(R.string.ui_add_files), Modifier.padding(start = 8.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfPage(
    model: AveFilesViewModel,
    shelf: Shelf,
    back: () -> Unit,
    add: () -> Unit,
    view: (VaultItem) -> Unit,
    delete: (List<VaultItem>) -> Unit,
) {
    val context = LocalContext.current
    val visual = shelf == Shelf.PHOTOS || shelf == Shelf.VIDEOS
    var gridAt by rememberChoice("vault_grid_$visual", if (visual) 1 else 0)
    val grid = gridAt == 1
    var orderAt by rememberChoice("vault_order_$visual", Order.NEWEST.ordinal)
    val order = Order.entries.getOrElse(orderAt) { Order.NEWEST }
    var sorting by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf<String?>(null) }
    var chosenIds by remember { mutableStateOf(emptySet<String>()) }
    var renaming by remember { mutableStateOf<VaultItem?>(null) }
    var details by remember { mutableStateOf<VaultItem?>(null) }

    val all = model.vault.items
    val shown = remember(all, order, search) {
        val mine = all.filter { it.kind == shelf.kind && (search == null || app.avefiles.core.Letters.contains(it.name, search.orEmpty())) }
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
        if (selecting) VaultBar(Words.count(R.plurals.selected_count, chosen.size), { chosenIds = emptySet() }) {
            WordButton({ chosenIds = shown.map { it.id }.toSet() }, Glyphs.SelectAll, stringResource(R.string.s_19_select_all), words = false)
        } else VaultBar(shelf.title, back, "${shown.size} · ${Formatter.formatShortFileSize(context, shown.sumOf { it.size })}") {
            WordButton({ search = if (search == null) "" else null }, Glyphs.Search, stringResource(R.string.s_43_search))
            Box {
                WordButton({ sorting = true }, Glyphs.Sort, stringResource(R.string.s_74_sort), words = false)
                DropdownMenu(sorting, { sorting = false }) {
                    Order.entries.forEach { choice ->
                        DropdownMenuItem(
                            { Text(choice.label) }, { orderAt = (choice).ordinal; sorting = false },
                            trailingIcon = if (choice == order) ({ Icon(Glyphs.Check, stringResource(R.string.s_75_chosen)) }) else null,
                        )
                    }
                }
            }
            if (visual) WordButton({ gridAt = 1 - gridAt }, if (grid) Glyphs.Rows else Glyphs.Grid, if (grid) stringResource(R.string.s_76_list) else stringResource(R.string.s_77_grid), words = false)
            WordButton(add, Glyphs.Plus, stringResource(R.string.s_78_add_files), words = false)
        }
        search?.let { typed ->
            OutlinedTextField(
                typed, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).autoFocus(),
                singleLine = true, shape = CircleShape, placeholder = { Text(Words.of(R.string.m_138_search, shelf.title.lowercase(Words.locale()))) },
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(32.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                    Hero(Glyphs.of(shelf.kind), if (search == null) Words.of(R.string.m_139_no_yet, shelf.title.lowercase(Words.locale())) else stringResource(R.string.s_79_no_matches), if (search == null) stringResource(R.string.s_80_files_you_move_in_appear_here) else stringResource(R.string.s_81_try_another_name))
                    if (search == null) FilledTonalButton(add) { Text(stringResource(R.string.ui_add_files)) }
                }
            } else if (grid) {
                val grid = rememberLazyGridState()
                LazyVerticalGrid(GridCells.Adaptive(110.dp), Modifier.fastScroll(grid), grid, contentPadding = PaddingValues(4.dp)) {
                    items(shown, key = { it.id }) { item ->
                        val picked = item.id in chosenIds
                        Box(
                            Modifier.padding(2.dp).aspectRatio(1f).clip(RoundedCornerShape(if (picked) 36.dp else 8.dp))
                                .combinedClickable(hapticFeedbackEnabled = app.avefiles.ui.Haptics.on, onClick = { if (selecting) toggle(item) else view(item) }, onLongClick = { toggle(item) }),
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
                                .combinedClickable(hapticFeedbackEnabled = app.avefiles.ui.Haptics.on, onClick = { if (selecting) toggle(item) else view(item) }, onLongClick = { toggle(item) })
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
                                WordButton({ more = true }, Glyphs.More, stringResource(R.string.s_3_more))
                                DropdownMenu(more, { more = false }) {
                                    @Composable
                                    fun entry(label: String, icon: ImageVector, act: () -> Unit) =
                                        DropdownMenuItem({ Text(label) }, { more = false; act() }, leadingIcon = { Icon(icon, null) })
                                    entry(stringResource(R.string.s_82_open), Glyphs.Eye) { view(item) }
                                    entry(stringResource(R.string.s_83_move_out), Glyphs.Unlock) { model.vault.moveOut(listOf(item)) }
                                    entry(stringResource(R.string.s_84_rename), Glyphs.Rename) { renaming = item }
                                    entry(stringResource(R.string.s_85_info), Glyphs.Info) { details = item }
                                    entry(stringResource(R.string.s_11_delete), Glyphs.Trash) { delete(listOf(item)) }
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
                Text(stringResource(R.string.ui_move_out), Modifier.padding(start = 8.dp))
            }
            if (chosen.size == 1) {
                TextButton({ renaming = chosen[0] }) { Icon(Glyphs.Rename, null, Modifier.size(20.dp)); Text(stringResource(R.string.ui_rename), Modifier.padding(start = 8.dp)) }
            }
            TextButton({ delete(chosen) }) {
                Icon(Glyphs.Trash, null, Modifier.size(20.dp))
                Text(stringResource(R.string.ui_delete), Modifier.padding(start = 8.dp))
            }
        }
    }

    renaming?.let { item ->
        var bad by remember(item.id) { mutableStateOf(false) }
        app.avefiles.ui.actions.ToolSheet({ renaming = null }) {
            Text(stringResource(R.string.ui_rename), Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleLarge)
            app.avefiles.ui.screens.NameRow(
                kind = item.kind,
                initial = item.name,
                selectTo = app.avefiles.core.FileNames.stemLength(item.name, false),
                error = if (bad) stringResource(R.string.ui_that_name_cannot_be_used) else null,
                onChange = { bad = false },
                onDone = { name -> model.vault.rename(item, name) { ok -> if (ok) { app.avefiles.ui.screens.releaseNameField(); renaming = null; chosenIds = emptySet() } else bad = true } },
                onCancel = { renaming = null },
            )
        }
    }
    details?.let { item -> Details(item, { view(item) }, { model.vault.moveOut(listOf(item)) }) { details = null } }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun Details(item: VaultItem, open: (() -> Unit)? = null, moveOut: (() -> Unit)? = null, close: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp), Arrangement.spacedBy(8.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
            listOf(
                R.string.info_size to Formatter.formatFileSize(context, item.size),
                R.string.info_type to item.name.substringAfterLast('.', "").uppercase(),
                R.string.info_changed to app.avefiles.ui.actions.dateAndTime(context, item.modified),
                R.string.info_location to item.from,
            ).forEach { (label, value) ->
                Row {
                    Text(stringResource(label), Modifier.width(88.dp), color = colors.onSurfaceVariant)
                    Text(value, Modifier.weight(1f))
                }
            }
            Text(Words.of(R.string.m_141_added_n, app.avefiles.ui.actions.dateAndTime(context, item.added)).trim(), color = colors.onSurfaceVariant)
            listOfNotNull(
                open?.let { Triple(R.string.s_82_open, Glyphs.Eye, it) },
                moveOut?.let { Triple(R.string.s_83_move_out, Glyphs.Unlock, it) },
            ).forEach { (label, icon, act) ->
                androidx.compose.material3.FilledTonalButton({ close(); act() }, Modifier.fillMaxWidth()) {
                    Icon(icon, null, Modifier.size(22.dp))
                    Text(stringResource(label), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun VaultThumb(model: AveFilesViewModel, item: VaultItem, modifier: Modifier) {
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
private fun ChangePassword(model: AveFilesViewModel, back: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf(false) }
    BackHandler(onBack = back)
    Door(stringResource(R.string.s_86_change_password), back) {
        Secret(current, stringResource(R.string.s_87_current_password), show, { show = !show }) { current = it; problem = false }
        Secret(password, stringResource(R.string.s_88_new_password), showNew, { showNew = !showNew }) { password = it }
        Secret(again, stringResource(R.string.s_89_type_it_again), showNew, null) { again = it }
        val same = password.isNotEmpty() && password == current
        Text(
            if (same) stringResource(R.string.pw_same) else if (problem) stringResource(R.string.s_90_the_current_password_is_not_ri) else lengthHint(password, again),
            style = MaterialTheme.typography.bodySmall,
            color = if (problem || same) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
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
            enabled = !working && !same && VaultSecret.fits(current) && VaultSecret.fits(password) && password == again,
        ) { Text(stringResource(R.string.ui_change_password)) }
    }
}

/** Keeps the vault, with its menus, out of screenshots and the recent apps preview while the setting is on. */
@Composable
private fun BlockScreenshots() {
    val window = LocalActivity.current?.window ?: return
    val on = app.avefiles.data.Options.blockScreenshots
    DisposableEffect(window, on) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}
