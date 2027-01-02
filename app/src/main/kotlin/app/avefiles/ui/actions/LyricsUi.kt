package app.avefiles.ui.actions

import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import android.content.ClipboardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
import app.avefiles.Words
import app.avefiles.ui.icons.Glyphs
import app.avefiles.ui.screens.shortNumber
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.TextStyle
import app.avefiles.Player
import app.avefiles.R
import app.avefiles.core.LyricLine
import app.avefiles.core.Lyrics
import app.avefiles.data.Options
import app.avefiles.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import java.io.File

/** The words of one song, kept inside the app so the song itself is never changed. */
class SongLyrics(private val own: File, private val song: File) {
    var lines by mutableStateOf(read())
        private set
    var held by mutableStateOf<Int?>(null)
    /** The next line to stamp while syncing by tapping, or -1. */
    var syncing by mutableIntStateOf(-1)
    var delay by mutableIntStateOf(0)
        private set
    var speed by mutableFloatStateOf(1f)
        private set
    private var before = emptyList<LyricLine>()

    private val beside get() = File(song.parentFile, song.nameWithoutExtension + ".lrc")
    private val timing get() = File(own.path + ".sync")

    init {
        runCatching {
            val (d, s) = timing.readText().split(' ')
            delay = d.toInt(); speed = s.toFloat()
        }
    }

    private fun read(): List<LyricLine> = runCatching {
        val file = if (own.isFile) own else beside
        if (file.isFile && file.length() < LIMIT) Lyrics.parse(file.readText()) else emptyList()
    }.getOrDefault(emptyList())

    fun keep(new: List<LyricLine>) {
        lines = new
        runCatching { own.parentFile?.mkdirs(); own.writeText(Lyrics.write(new)) }
    }

    fun time(newDelay: Int, newSpeed: Float) {
        delay = newDelay
        speed = (Math.round(newSpeed * 100) / 100f).coerceIn(0.5f, 2f)
        runCatching { own.parentFile?.mkdirs(); timing.writeText("$delay $speed") }
    }

    /** The lines as they play. Words without timing are spread over the song. */
    fun shown(length: Int): List<LyricLine> {
        val timed = Lyrics.timed(lines)
        return lines.mapIndexed { i, line ->
            val at = if (timed) line.at else (i.toLong() * length / lines.size).toInt()
            line.copy(at = (at / speed + delay).toInt().coerceAtLeast(0))
        }
    }

    private fun export(length: Int) = Lyrics.write(if (Lyrics.timed(lines) || delay != 0 || speed != 1f) shown(length) else lines)

    fun replace(new: List<LyricLine>) { keep(new); time(0, 1f); held = null; syncing = -1 }

    /** An empty file of our own also hides a lyrics file lying beside the song. */
    fun delete() = replace(emptyList())

    private var total = 0

    fun startSync(length: Int) { before = lines; total = length; held = null; syncing = 0 }

    /** Stopping early keeps every tap; lines not reached follow the last one, a few seconds apart. */
    fun finishSync() {
        val done = syncing
        if (done < 0) return
        if (done == 0) { cancelSync(); return }
        val last = lines[done - 1].at
        val step = ((total - last) / (lines.size - done + 1)).coerceIn(0, 4000)
        replace(lines.mapIndexed { n, line -> if (n < done) line else line.copy(at = last + (n - done + 1) * step) })
    }

    /** With nothing tapped, the words stay as they were. */
    fun cancelSync() { lines = before; syncing = -1 }

    fun tap(position: Int) {
        val i = syncing
        if (i !in lines.indices) return
        val new = lines.mapIndexed { n, line -> if (n == i) line.copy(at = position) else line }
        if (i == new.lastIndex) replace(new) else { lines = new; syncing = i + 1 }
    }

    /** Where to play from after taking back the last tap. */
    fun undoTap(): Int {
        if (syncing <= 0) return 0
        syncing -= 1
        return (lines[syncing].at - 3000).coerceAtLeast(0)
    }

    /** 0: not saved, 1: saved and current, 2: saved but changed since. */
    fun saved(length: Int): Int = runCatching {
        if (!beside.isFile) return 0
        val there = beside.readText()
        if (there == export(length)) 1 else 2
    }.getOrDefault(0)

    /** The panel asks before this replaces a file. */
    fun save(length: Int): Boolean = runCatching {
        beside.writeText(export(length))
        true
    }.getOrDefault(false)

    fun unsave(): Boolean {
        if (!own.isFile) keep(lines)
        return beside.delete()
    }

    companion object { const val LIMIT = 512 * 1024 }
}

@Composable
fun rememberLyrics(path: String): SongLyrics {
    val context = LocalContext.current
    return remember(path) {
        val name = java.security.MessageDigest.getInstance("SHA-1").digest(path.toByteArray()).joinToString("") { "%02x".format(it) }
        SongLyrics(File(context.filesDir, "lyrics/$name.lrc"), File(path))
    }
}


/** How strong a line is, by how many lines it is from the one being sung. */
private fun shadeOf(away: Int) = when (away) { 0 -> 1f; 1 -> 0.58f; 2 -> 0.42f; 3 -> 0.3f; 4 -> 0.22f; else -> 0.16f }

/** Takes more width than its place on both sides. The height stays. */
private fun Modifier.wider(side: androidx.compose.ui.unit.Dp) = layout { measurable, limits ->
    val extra = side.roundToPx() * 2
    val placed = measurable.measure(limits.copy(minWidth = limits.maxWidth + extra, maxWidth = limits.maxWidth + extra))
    layout(limits.maxWidth, placed.height) { placed.place(-extra / 2, 0) }
}

/** Lies over the cover and takes no touches, so the gestures underneath keep working. */
@Composable
fun LyricsOverlay(lyrics: SongLyrics, player: Player, modifier: Modifier) {
    val lines = lyrics.lines
    if (lines.isEmpty() || !Options.lyricsShow || lyrics.syncing >= 0) return
    val now by produceState(player.position, player) { while (true) { value = player.position; delay(100) } }
    val shown = lyrics.shown(player.duration)
    val live = shown.indexOfLast { it.at <= now }
    val down = Options.lyricsDown
    val still = LocalReducedMotion.current
    val colors = MaterialTheme.colorScheme
    val at = (lyrics.held ?: live).coerceAtLeast(0)
    // Plain over the player; artwork still shows faintly through.
    BoxWithConstraints(modifier.wider(16.dp).background(colors.background.copy(alpha = if (player.art == null) 1f else 0.9f))) {
        val rows = rememberLazyListState(at)
        LaunchedEffect(at, down, maxHeight) { if (still) rows.scrollToItem(at) else rows.animateScrollToItem(at) }
        LazyColumn(
            Modifier.fillMaxSize(),
            state = rows,
            reverseLayout = down,
            userScrollEnabled = false,
            contentPadding = PaddingValues(vertical = maxHeight * 0.38f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(lines) { i, line ->
                val away = kotlin.math.abs(i - at)
                val speed = if (still) 0 else 350
                val shade by animateFloatAsState(shadeOf(away), tween(speed), label = "shade")
                val grow by animateFloatAsState(if (away == 0) 1f else 0.82f, tween(speed), label = "size")
                // One weight for every line, so a line never re-wraps as it becomes current.
                Text(
                    line.text.ifEmpty { "\u2022  \u2022  \u2022" },
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp).graphicsLayer {
                        // A line fades out as it meets the top or bottom, so none is shown cut in half.
                        val view = rows.layoutInfo
                        val item = view.visibleItemsInfo.firstOrNull { it.index == i }
                        val room = item?.let { minOf(it.offset - view.viewportStartOffset, view.viewportEndOffset - it.offset - it.size) }
                        val edge = if (item == null || room == null) 0f else (0.5f + room.toFloat() / item.size).coerceIn(0f, 1f)
                        alpha = shade * edge
                        scaleX = grow
                        scaleY = grow
                    },
                    color = colors.onBackground,
                    style = TextStyle(
                        fontWeight = FontWeight.Bold,
                        fontSize = Options.lyricsSize.sp,
                        lineHeight = (Options.lyricsSize * 1.22f).sp,
                        letterSpacing = (-0.01).em,
                        textAlign = TextAlign.Center,
                        lineBreak = LineBreak.Heading,
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsPanel(lyrics: SongLyrics, player: Player, open: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    var note by remember(open) { mutableStateOf<Int?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val found = runCatching {
            context.contentResolver.openInputStream(uri)!!.use { input ->
                val buffer = ByteArray(SongLyrics.LIMIT)
                var size = 0
                while (size < buffer.size) { val n = input.read(buffer, size, buffer.size - size); if (n < 0) break; size += n }
                val wide = size > 1 && (buffer[0] == (-1).toByte() || buffer[0] == (-2).toByte())
                val text = String(buffer, 0, size, if (wide) Charsets.UTF_16 else Charsets.UTF_8)
                // A binary file picked by mistake has zero bytes.
                if ('\u0000' in text) emptyList() else Lyrics.parse(text)
            }
        }.getOrDefault(emptyList())
        if (found.isEmpty()) note = R.string.lyrics_bad
        else { lyrics.replace(found); Options.lyricsShow = true; close() }
    }

    if (lyrics.syncing >= 0) {
        ModalBottomSheet({ lyrics.finishSync() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            val i = lyrics.syncing
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("${i + 1} / ${lyrics.lines.size}", style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.lyrics_tap_hint))
                Text(lyrics.lines.getOrNull(i)?.text.orEmpty(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(lyrics.lines.getOrNull(i + 1)?.text.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Button({ lyrics.tap(player.position) }, Modifier.fillMaxWidth().height(72.dp)) {
                    Icon(Glyphs.Tap, null)
                    Text(stringResource(R.string.lyrics_tap), Modifier.padding(start = 12.dp))
                }
                TextButton({ player.seek(lyrics.undoTap()) }, enabled = i > 0) { Text(stringResource(R.string.lyrics_undo)) }
                TextButton({ lyrics.finishSync() }, enabled = i > 0) { Text(stringResource(R.string.s_23_done)) }
            }
        }
    } else if (open) {
        var all by remember { mutableStateOf(false) }
        var ask by remember { mutableIntStateOf(0) }
        var removing by remember { mutableStateOf(false) }
        if (removing) AlertDialog(
            onDismissRequest = { removing = false },
            title = { Text(stringResource(R.string.lyrics_delete)) },
            text = { Text(player.title, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton({ removing = false; lyrics.delete(); note = null; close() }) {
                    Text(stringResource(R.string.delete_label), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton({ removing = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
        // A list reaching its end must not start dragging the window, which made it shake.
        val steady = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = available
                override suspend fun onPostFling(consumed: Velocity, available: Velocity) = available
            }
        }
        ToolSheet(close) {
            val has = lyrics.lines.isNotEmpty()
            val length = player.duration
            Text(stringResource(if (all) R.string.lyrics_lines else R.string.lyrics), Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.titleLarge)
            Text(player.title, Modifier.padding(horizontal = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            note?.let { Text(stringResource(it), Modifier.padding(8.dp), color = MaterialTheme.colorScheme.primary) }

            @Composable
            fun RowScope.tool(label: Int, icon: ImageVector, act: () -> Unit) =
                Column(Modifier.weight(1f).clickable(onClick = act).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null)
                    Text(stringResource(label), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                tool(R.string.lyrics_add, Glyphs.Plus) { pick.launch(arrayOf("*/*")) }
                tool(R.string.lyrics_paste, Glyphs.Clipboard) {
                    val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                    val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    val found = Lyrics.parse(text.take(SongLyrics.LIMIT))
                    if (found.isEmpty()) note = R.string.lyrics_no_clip
                    else { lyrics.replace(found); Options.lyricsShow = true; note = null }
                }
                if (has) {
                    tool(if (all) R.string.lyrics else R.string.lyrics_lines, if (all) Glyphs.Sliders else Glyphs.Lyrics) { all = !all }
                    tool(if (Options.lyricsShow) R.string.lyrics_hide else R.string.lyrics_show, if (Options.lyricsShow) Glyphs.EyeOff else Glyphs.Eye) { Options.lyricsShow = !Options.lyricsShow }
                    tool(if (lyrics.held == null) R.string.lyrics_hold else R.string.lyrics_follow, if (lyrics.held == null) Glyphs.Pause else Glyphs.Play) {
                        lyrics.held = if (lyrics.held == null) lyrics.shown(length).indexOfLast { it.at <= player.position }.coerceAtLeast(0) else null
                    }
                }
            }
            if (has) HorizontalDivider()

            if (has && all) {
                // Every line: tap one to play from there.
                val shown = lyrics.shown(length)
                val now by produceState(player.position, player) { while (true) { value = player.position; delay(250) } }
                val current = shown.indexOfLast { it.at <= now }
                val rows = rememberLazyListState((current - 2).coerceAtLeast(0))
                LazyColumn(Modifier.heightIn(max = 420.dp).nestedScroll(steady), state = rows) {
                    itemsIndexed(shown) { i, line ->
                        Row(Modifier.fillMaxWidth().clickable { lyrics.held = null; player.seek(line.at) }.padding(horizontal = 8.dp, vertical = 12.dp)) {
                            Text("%d:%02d".format(Words.locale(), line.at / 60000, line.at / 1000 % 60), Modifier.width(52.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(line.text, fontWeight = if (i == current) FontWeight.Bold else FontWeight.Light)
                        }
                    }
                }
            } else Column(Modifier.nestedScroll(steady).verticalScroll(rememberScrollState())) {
                @Composable
                fun row(label: Int, icon: ImageVector, tint: Color = LocalContentColor.current, act: () -> Unit) =
                    Row(Modifier.fillMaxWidth().clickable(onClick = act).heightIn(min = 52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, null, tint = tint)
                        Text(stringResource(label), Modifier.padding(start = 20.dp), color = tint)
                    }
                if (has) {
                    @Composable
                    fun stepper(label: Int, value: String, less: () -> Unit, more: () -> Unit) =
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(label), Modifier.weight(1f))
                            TextButton(less) { Text("\u2212", fontSize = 22.sp) }
                            Text(value, Modifier.widthIn(min = 64.dp), textAlign = TextAlign.Center)
                            TextButton(more) { Text("+", fontSize = 22.sp) }
                        }
                    val late = (if (lyrics.delay > 0) "+" else "") + shortNumber(lyrics.delay / 1000.0)
                    stepper(R.string.lyrics_timing, Words.of(R.string.z_unit_seconds, late), { lyrics.time(lyrics.delay - 500, lyrics.speed) }, { lyrics.time(lyrics.delay + 500, lyrics.speed) })
                    stepper(R.string.lyrics_speed, shortNumber(lyrics.speed) + "x", { lyrics.time(lyrics.delay, lyrics.speed - 0.01f) }, { lyrics.time(lyrics.delay, lyrics.speed + 0.01f) })
                    // Line up by ear: press as a line is sung.
                    fun match(next: Boolean) {
                        val shown = lyrics.shown(length)
                        val now = player.position
                        val line = shown.getOrNull(shown.indexOfLast { it.at <= now } + if (next) 1 else 0) ?: return
                        lyrics.time(lyrics.delay + now - line.at, lyrics.speed)
                    }
                    Row(Modifier.fillMaxWidth()) {
                        TextButton({ match(false) }, Modifier.weight(1f)) { Text(stringResource(R.string.lyrics_this_now), textAlign = TextAlign.Center) }
                        TextButton({ match(true) }, Modifier.weight(1f)) { Text(stringResource(R.string.lyrics_next_now), textAlign = TextAlign.Center) }
                    }
                    if (lyrics.delay != 0 || lyrics.speed != 1f) row(R.string.lyrics_reset, Glyphs.History) { lyrics.time(0, 1f) }
                    HorizontalDivider()
                    Row(Modifier.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.lyrics_size))
                        Slider(Options.lyricsSize, { Options.lyricsSize = it }, Modifier.weight(1f).padding(horizontal = 16.dp), valueRange = 18f..36f)
                        IconButton({ Options.lyricsSize = 27f }, enabled = Options.lyricsSize != 27f) { Icon(Glyphs.History, stringResource(R.string.lyrics_size_reset)) }
                    }
                    HorizontalDivider()
                    row(R.string.lyrics_sync, Glyphs.Tap) { player.seek(0); if (!player.playing) player.toggle(); lyrics.startSync(length) }
                    var state by remember(lyrics.lines, lyrics.delay, lyrics.speed) { mutableIntStateOf(lyrics.saved(length)) }
                    if (state == 1) row(R.string.lyrics_remove_file, Glyphs.Close) {
                        if (lyrics.unsave()) { state = 0; note = null }
                    } else row(if (state == 2) R.string.lyrics_update_file else R.string.lyrics_save, Glyphs.Save) {
                        if (state == 2 && ask != 1) { ask = 1; note = R.string.lyrics_replace_ask }
                        else if (lyrics.save(length)) { state = 1; ask = 0; note = R.string.lyrics_saved } else note = R.string.lyrics_not_saved
                    }
                    row(R.string.lyrics_delete, Glyphs.Trash, MaterialTheme.colorScheme.error) {
                        removing = true
                    }
                }
            }
        }
    }
}
