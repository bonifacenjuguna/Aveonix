package com.aveonix.app.ui.actions

import androidx.compose.material3.TextButton
import androidx.compose.material3.HorizontalDivider
import com.aveonix.app.ui.autoFocus
import com.aveonix.app.ui.fastScroll
import androidx.compose.foundation.lazy.rememberLazyListState
import com.aveonix.app.ui.rememberChoice
import com.aveonix.app.ui.SelectMark
import com.aveonix.app.ui.SelectionWash
import com.aveonix.app.ui.SortButton
import com.aveonix.app.ui.sortLabel
import com.aveonix.core.Arrange
import com.aveonix.core.SortOrder
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Environment
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.data.AppSize
import com.aveonix.app.data.AppStats
import com.aveonix.app.data.shareFiles
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileEntry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One row on either page. [id] is the package for an app and the path for an APK file. */
private class Row1(
    val id: String, val name: String, val note: String, val logo: Bitmap?, val bytes: Long,
    val updated: Long, val installed: Long, val system: Boolean = false, val entry: FileEntry? = null,
    val status: String = "", val version: String = "", val size: AppSize? = null, val source: String = "", val split: Boolean = false,
)

private fun bitmap(icon: Drawable?): Bitmap? = icon?.let {
    Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).also { b ->
        it.setBounds(0, 0, 96, 96)
        it.draw(Canvas(b))
    }
}

private fun loadApps(context: Context): List<Row1> {
    val manager = context.packageManager
    val exact = AppStats.allowed(context)
    return AppStats.installed(context).mapNotNull { info ->
        val app = info.applicationInfo ?: return@mapNotNull null
        val size = if (exact) AppStats.size(context, info.packageName) else null
        val bytes = size?.total ?: File(app.sourceDir).length()
        Row1(
            info.packageName, app.loadLabel(manager).toString(),
            if (size == null) "Version ${info.versionName.orEmpty()}" else Formatter.formatFileSize(context, bytes),
            bitmap(app.loadIcon(manager)), bytes, info.lastUpdateTime, info.firstInstallTime,
            // A system app without a launcher icon is a "system file" the person did not choose.
            system = AppStats.isSystem(info) && manager.getLaunchIntentForPackage(info.packageName) == null,
            version = info.versionName.orEmpty(), size = size, source = app.sourceDir,
            split = !app.splitSourceDirs.isNullOrEmpty(),
        )
    }
}

private fun loadApks(context: Context, files: List<FileEntry>): List<Row1> = files.map { file ->
    val found = AppStats.compare(context, file.path)
    val info = found?.first
    info?.applicationInfo?.let { it.sourceDir = file.path; it.publicSourceDir = file.path }
    val mine = info?.let { PackageInfoCompat.getLongVersionCode(it) }
    val have = found?.second
    val status = when {
        mine == null -> "Unreadable"
        have == null -> "Not installed"
        mine > have -> "Update"
        mine < have -> "Older than installed"
        else -> "Installed"
    }
    Row1(
        file.path, file.name, "$status · ${Formatter.formatFileSize(context, file.size)}",
        bitmap(info?.applicationInfo?.loadIcon(context.packageManager)), file.size, file.modified, file.modified,
        entry = file, status = status, version = info?.versionName.orEmpty(),
    )
}

/** A private copy for sharing, or a kept one in Download/Aveonix. */
private fun copyApk(context: Context, row: Row1, keep: Boolean): File? {
    return runCatching {
    val folder = if (keep) File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Aveonix")
    else context.externalCacheDir!!
    val name = "${row.name}_${row.version}".replace(Regex("[^A-Za-z0-9._-]"), "_")
    File(row.source).copyTo(File(folder, "$name.apk"), overwrite = true)
    }.getOrNull()
}

// Installed apps have no file type, so those two orders are left out.
private val appSorts = SortOrder.entries.filter { it != SortOrder.TYPE_AZ && it != SortOrder.TYPE_ZA }
private const val RECENTLY_INSTALLED = "Installed (newest first)"

private fun isInstalled(context: Context, id: String) =
    runCatching { context.packageManager.getPackageInfo(id, 0) }.isSuccess

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppsPage(model: AveonixViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val pager = rememberPagerState { 2 }
    val apk = pager.currentPage == 1
    var resumed by remember { mutableIntStateOf(0) }
    // Uninstalled apps leave the list at once, before the slower reload finishes.
    var gone by remember { mutableStateOf(emptySet<String>()) }
    var loaded by remember { mutableStateOf<List<Row1>?>(null) }
    LifecycleResumeEffect(Unit) {
        gone = gone + loaded.orEmpty().map { it.id }.filterNot { isInstalled(context, it) }
        resumed++
        onPauseOrDispose { }
    }
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
                intent.data?.schemeSpecificPart?.let { gone = gone + it }
            }
        }
        val filter = IntentFilter(Intent.ACTION_PACKAGE_REMOVED).apply { addDataScheme("package") }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LaunchedEffect(resumed) {
        loaded = withContext(Dispatchers.IO) { loadApps(context) }
        gone = gone.filterNot { isInstalled(context, it) }.toSet()
    }
    val apps = loaded?.filterNot { it.id in gone }
    val files = model.collection?.second.orEmpty()
    val apks by produceState<List<Row1>?>(null, files, model.revision, resumed) {
        value = withContext(Dispatchers.IO) { loadApks(context, files.filter { File(it.path).exists() }) }
    }
    var picked by remember { mutableStateOf(emptySet<String>()) }
    var query by remember { mutableStateOf<String?>(null) }
    var appSort by rememberChoice("apps_order", 0)
    var apkSort by rememberChoice("apk_order", 0)
    var systemAt by rememberChoice("apps_system", 0)
    val showSystem = systemAt == 1
    var details by remember { mutableStateOf<Row1?>(null) }
    var card by remember { mutableStateOf<Row1?>(null) }
    var queue by remember { mutableStateOf(emptyList<String>()) }

    // Android confirms one uninstall at a time, so the next waits for the last.
    val uninstaller = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        queue.firstOrNull()?.let { if (!isInstalled(context, it)) gone = gone + it }
        queue = queue.drop(1)
    }
    LaunchedEffect(queue) {
        queue.firstOrNull()?.let { uninstaller.launch(Intent(Intent.ACTION_DELETE, Uri.parse("package:$it"))) }
    }
    LaunchedEffect(apk) { picked = emptySet(); query = null }
    LaunchedEffect(model.confirmingDelete) { if (!model.confirmingDelete) model.clearSelection() }
    BackHandler {
        when {
            model.confirmingDelete -> model.keepAfterAll()
            picked.isNotEmpty() -> picked = emptySet()
            query != null -> query = null
            else -> model.collection = null
        }
    }

    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun shown(rows: List<Row1>, sort: Int, page: Int) = rows
        .filter { (page == 1 || showSystem || !it.system) && it.name.contains(query.orEmpty().trim(), true) }
        .filter { page == 0 || File(it.id).exists() }
        .let { list ->
            val order = if (page == 1) SortOrder.entries.getOrNull(sort) else appSorts.getOrNull(sort)
            if (order == null) list.sortedByDescending { it.installed }
            else list.sortedWith(Arrange.comparator<Row1>(order, { it.name }, { it.updated }, { it.name.substringAfterLast('.') }, { it.bytes }))
        }
    val visible = shown((if (apk) apks else apps).orEmpty(), if (apk) apkSort else appSort, pager.currentPage)
    val chosen = visible.filter { it.id in picked }

    fun share(rows: List<Row1>) = scope.launch {
        val paths = withContext(Dispatchers.IO) {
            rows.mapNotNull { if (it.entry != null) it.id else copyApk(context, it, false)?.path }
        }
        if (!shareFiles(context, paths)) say("Could not share")
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                com.aveonix.app.ui.WordButton({ if (picked.isEmpty()) model.collection = null else picked = emptySet() }, if (picked.isEmpty()) Glyphs.Back else Glyphs.Close, "Back")
                Text(
                    if (picked.isEmpty()) "Apps" else "${picked.size} selected",
                    Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.titleLarge,
                )
                if (picked.isEmpty()) {
                    com.aveonix.app.ui.WordButton({ query = if (query == null) "" else null }, Glyphs.Search, "Search")
                    SortButton(
                        if (apk) SortOrder.entries.map(::sortLabel) else appSorts.map(::sortLabel) + RECENTLY_INSTALLED,
                        if (apk) apkSort else appSort,
                    ) { if (apk) apkSort = it else appSort = it }
                    Menu(Glyphs.More, "More") { close ->
                        if (!apk) Item(if (showSystem) "Hide system files" else "Show system files", close) { systemAt = 1 - systemAt }
                        Item("Select all", close) { picked = visible.map { it.id }.toSet() }
                        if (apk) {
                            Item("Select installed", close) { picked = visible.filter { it.status == "Installed" }.map { it.id }.toSet() }
                            Item("Select older versions", close) { picked = visible.filter { it.status == "Older than installed" }.map { it.id }.toSet() }
                        }
                        Item("Refresh", close) { resumed++ }
                    }
                } else {
                    com.aveonix.app.ui.WordButton({ share(chosen) }, Glyphs.Share, "Share", words = false)
                    com.aveonix.app.ui.WordButton({
                        if (apk) model.askDelete(picked) else queue = chosen.filter { !it.system }.map { it.id }
                        if (!apk) picked = emptySet()
                    }, Glyphs.Trash, if (apk) "Delete" else "Uninstall", words = false)
                    com.aveonix.app.ui.WordButton({ picked = visible.map { it.id }.toSet() }, Glyphs.SelectAll, "Select all", words = false)
                }
            }
            query?.let { text ->
                OutlinedTextField(
                    text, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp).autoFocus(), singleLine = true,
                    shape = CircleShape, placeholder = { Text(if (apk) "Search APK files" else "Search apps") },
                )
            }
            PrimaryTabRow(pager.currentPage) {
                listOf("Installed", "APK files").forEachIndexed { i, label ->
                    Tab(pager.currentPage == i, { scope.launch { pager.animateScrollToPage(i) } }, text = { Text(label) })
                }
            }
            HorizontalPager(pager, Modifier.weight(1f)) { page ->
                val all = if (page == 1) apks else apps
                if (all == null) {
                    Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                    return@HorizontalPager
                }
                val rows = shown(all, if (page == 1) apkSort else appSort, page)
                val scroll = rememberLazyListState()
                var sortedBy by remember { mutableStateOf(appSort + apkSort * 100) }
                LaunchedEffect(appSort + apkSort * 100) { if (sortedBy != appSort + apkSort * 100) { sortedBy = appSort + apkSort * 100; scroll.scrollToItem(0) } }
                LazyColumn(Modifier.fillMaxSize().fastScroll(scroll), state = scroll, contentPadding = PaddingValues(bottom = 24.dp)) {
                    if (page == 0 && !model.usageAllowed) item {
                        // A flat line at the top, not a card.
                        Column {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("See real app sizes", style = MaterialTheme.typography.titleSmall)
                                    Text("Choose Aveonix, allow usage access, then come back.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                com.aveonix.app.ui.IconAct({ AppStats.openSettings(context) }, label = "Turn on")
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                    item {
                        Text(
                            "${rows.size} items" + if (page == 0 && !model.usageAllowed) "" else " · ${Formatter.formatFileSize(context, rows.sumOf { it.bytes })}",
                            Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val sorting = if (page == 1) SortOrder.entries.getOrNull(apkSort) else appSorts.getOrNull(appSort)
                    // Sizes mean nothing until usage access is allowed.
                    val unknown = (sorting == SortOrder.LARGEST || sorting == SortOrder.SMALLEST) && page == 0 && !model.usageAllowed
                    val groups = com.aveonix.core.Headings.runs(rows) { row ->
                        if (unknown) "" else com.aveonix.app.ui.sortHeading(
                            sorting ?: SortOrder.NEWEST, row.name, row.name.substringAfterLast('.', ""),
                            if (sorting == null) row.installed else row.updated, row.bytes, "Today", "Yesterday",
                        )
                    }
                    groups.forEachIndexed { at, (heading, group) ->
                    if (heading.isNotEmpty()) item(key = "head:$at:$heading") {
                        Text(heading, Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    items(group, key = { it.id }) { row ->
                        val on = row.id in picked
                        fun toggle() { picked = if (on) picked - row.id else picked + row.id }
                        Row(
                            Modifier.fillMaxWidth().combinedClickable(
                                onClick = {
                                    when {
                                        picked.isNotEmpty() -> toggle()
                                        page == 0 -> card = row
                                        else -> model.quick = row.id
                                    }
                                },
                                onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); toggle() },
                            ).background(if (on) SelectionWash else Color.Transparent).heightIn(min = 68.dp).padding(start = 16.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            row.logo?.let { Image(it.asImageBitmap(), null, Modifier.size(44.dp)) }
                                ?: Icon(Glyphs.of(com.aveonix.core.FileKind.APP), null, Modifier.size(44.dp))
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text(row.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(row.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (picked.isNotEmpty()) SelectMark(on)
                            else com.aveonix.app.ui.WordButton({ if (page == 0) card = row else model.quick = row.id }, Glyphs.More, "Options for ${row.name}")
                        }
                    }
                    }
                }
            }
        }
    }
    card?.let { row ->
        ActionCard(
            row.name, row.note,
            { row.logo?.let { Image(it.asImageBitmap(), null, Modifier.size(44.dp)) } },
            listOfNotNull(
                Act("Open", Glyphs.OpenOut) {
                    context.packageManager.getLaunchIntentForPackage(row.id)?.let { context.startActivity(it) }
                        ?: say("This app has no screen to open")
                },
                Act("App settings", Glyphs.Sliders) { AppStats.openInfo(context, row.id) },
                Act("Details", Glyphs.Info) { details = row },
                Act("Share APK", Glyphs.Share) { share(listOf(row)) },
                Act("Save APK", Glyphs.Save) {
                    scope.launch {
                        val saved = withContext(Dispatchers.IO) { copyApk(context, row, true) }
                        say(when {
                            saved == null -> "Could not save"
                            row.split -> "Saved the base APK only; this app has split parts"
                            else -> "Saved to Download/Aveonix"
                        })
                    }
                },
                Act("Play Store", Glyphs.Store) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${row.id}"))) }
                },
                Act("Copy package name", Glyphs.Clipboard) {
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("package", row.id))
                },
                if (row.system) null else Act("Uninstall", Glyphs.Trash) { queue = listOf(row.id) },
            ),
        ) { card = null }
    }
    details?.let { row ->
        fun bytes(n: Long) = Formatter.formatFileSize(context, n)
        AlertDialog(
            onDismissRequest = { details = null },
            confirmButton = { com.aveonix.app.ui.IconAct({ details = null }, label = "Close") },
            title = { Text(row.name) },
            text = {
                Text(
                    "Package: ${row.id}\nVersion: ${row.version}\n" + (row.size?.let {
                        "App: ${bytes(it.app)}\nData: ${bytes(it.data)}\nOf which cache: ${bytes(it.cache)}\nTotal: ${bytes(it.total)}"
                    } ?: "Turn on exact sizes in the top menu to see data and cache."),
                )
            },
        )
    }
}

@Composable
private fun Menu(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, items: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        com.aveonix.app.ui.WordButton({ open = true }, icon, label)
        DropdownMenu(open, { open = false }) { items { open = false } }
    }
}

@Composable
private fun Item(label: String, close: () -> Unit, act: () -> Unit) =
    DropdownMenuItem({ Text(label) }, { close(); act() })
