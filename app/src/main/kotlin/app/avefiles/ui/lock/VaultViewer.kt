package app.avefiles.ui.lock

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import app.avefiles.ui.documentZoom
import app.avefiles.Words
import app.avefiles.ui.SeekBar
import app.avefiles.ui.WordButton
import androidx.compose.ui.res.stringResource
import app.avefiles.R

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaPlayer
import android.os.Build
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.avefiles.AveFilesViewModel
import app.avefiles.ui.icons.Glyphs
import app.avefiles.core.FileKind
import app.avefiles.core.FileKinds
import app.avefiles.core.VaultItem
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

private val textTypes = setOf("txt", "md", "json", "xml", "csv", "log", "html", "srt", "pdf")

/**
 * Opens a file inside the vault, so no other app, history or notification learns its name.
 * The readable copy lives in private cache and is erased on leaving.
 */
@Composable
internal fun VaultViewer(model: AveFilesViewModel, item: VaultItem, back: () -> Unit, delete: () -> Unit, show: (VaultItem) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    var failed by remember(item.id) { mutableStateOf(false) }
    val extension = FileKinds.extensionOf(item.name)
    val previews = item.kind == FileKind.IMAGE || item.kind == FileKind.VIDEO || item.kind == FileKind.AUDIO ||
        extension in textTypes
    val copy by produceState<File?>(null, item.id) {
        if (!previews) return@produceState
        val job = coroutineContext
        value = model.vault.openCopy(item) { !job.isActive }
        if (value == null) failed = true
    }
    DisposableEffect(item.id) {
        model.player.pause()
        onDispose { model.vault.closeCopy(item) }
    }
    BackHandler(onBack = back)

    Column(Modifier.fillMaxSize()) {
        VaultBar(item.name, back) {
            Box {
                WordButton({ menu = true }, Glyphs.More, stringResource(R.string.s_3_more))
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text(stringResource(R.string.ui_move_out)) }, { menu = false; model.vault.moveOut(listOf(item)); back() })
                    DropdownMenuItem({ Text(stringResource(R.string.ui_info)) }, { menu = false; info = true })
                    DropdownMenuItem({ Text(stringResource(R.string.ui_delete)) }, { menu = false; delete() })
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), Alignment.Center) {
            val file = copy
            when {
                !previews -> Note(stringResource(R.string.s_94_no_preview_for_this_kind_of_fi))
                failed -> Note(stringResource(R.string.s_95_this_file_could_not_be_opened))
                file == null -> CircularProgressIndicator()
                item.kind == FileKind.IMAGE -> Picture(file)
                item.kind == FileKind.VIDEO -> Video(file) { failed = true }
                item.kind == FileKind.AUDIO -> Sound(file) { failed = true }
                else -> Words(file)
            }
        }
        // Step through the other items of the same kind without going back to the list.
        val kin = model.vault.items.filter { it.kind == item.kind }
        val at = kin.indexOfFirst { it.id == item.id }
        if (at >= 0 && kin.size > 1) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            WordButton({ show(kin[at - 1]) }, Glyphs.Previous, stringResource(R.string.previous), enabled = at > 0)
            Text("${at + 1} / ${kin.size}", style = MaterialTheme.typography.bodySmall)
            WordButton({ show(kin[at + 1]) }, Glyphs.Next, stringResource(R.string.next), enabled = at < kin.lastIndex)
        }
    }
    if (info) Details(item) { info = false }
}

@Composable
private fun Note(text: String) {
    Text(text, Modifier.padding(32.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Picture(file: File) {
    val picture by produceState<Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    // ImageDecoder turns photos the right way up.
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
                        var sample = 1
                        while (maxOf(info.size.width, info.size.height) / sample > 4096) sample *= 2
                        decoder.setTargetSampleSize(sample)
                    }
                } else {
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.path, o)
                    o.inSampleSize = 1
                    while (maxOf(o.outWidth, o.outHeight) / o.inSampleSize > 4096) o.inSampleSize *= 2
                    o.inJustDecodeBounds = false
                    BitmapFactory.decodeFile(file.path, o)
                }
            }.getOrNull()
        }
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    var turns by remember { mutableIntStateOf(0) }
    val gestures = rememberTransformableState { scale, pan, _ ->
        zoom = (zoom * scale).coerceIn(1f, 6f)
        shift = if (zoom == 1f) Offset.Zero else shift + pan
    }
    val shown = picture ?: return CircularProgressIndicator()
    Box(Modifier.fillMaxSize()) {
        Image(
            shown.asImageBitmap(), null,
            Modifier.fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoom = if (zoom > 1f) 1f else 2.5f; shift = Offset.Zero }) }
                .transformable(gestures)
                .graphicsLayer {
                    // A picture on its side is fitted again to the room there is.
                    val fit = minOf(size.width / shown.width, size.height / shown.height)
                    val side = minOf(size.width / shown.height, size.height / shown.width)
                    val scale = zoom * if (turns % 2 == 1 && fit > 0f) side / fit else 1f
                    scaleX = scale
                    scaleY = scale
                    rotationZ = turns * 90f
                    translationX = shift.x
                    translationY = shift.y
                },
            contentScale = ContentScale.Fit,
        )
        // Only the view turns: the stored picture is never rewritten.
        Box(Modifier.align(Alignment.BottomEnd)) {
            WordButton({ turns = (turns + 1) % 4; zoom = 1f; shift = Offset.Zero }, Glyphs.Rotate, stringResource(R.string.viewer_rotate))
        }
    }
}

@Composable
private fun Video(file: File, fail: () -> Unit) {
    var view by remember { mutableStateOf<VideoView?>(null) }
    var media by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) { onDispose { view?.stopPlayback() } }
    Playing(media, { view?.currentPosition ?: 0 }, { view?.isPlaying == true }, { view?.start() }, { view?.pause() }, { view?.seekTo(it) }) {
        AndroidView({ context ->
            VideoView(context).apply {
                setOnPreparedListener { media = it; it.start() }
                setOnErrorListener { _, _, _ -> fail(); true }
                setVideoPath(file.path)
                view = this
                keepScreenOn = true
            }
        })
    }
}

@Composable
private fun Sound(file: File, fail: () -> Unit) {
    val player = remember(file) { MediaPlayer() }
    var ready by remember { mutableStateOf(false) }
    DisposableEffect(player) {
        runCatching {
            player.setDataSource(file.path)
            player.setOnPreparedListener { ready = true; it.start() }
            player.setOnErrorListener { _, _, _ -> fail(); true }
            player.prepareAsync()
        }.onFailure { fail() }
        onDispose { player.release() }
    }
    Playing(
        if (ready) player else null,
        { if (ready) player.currentPosition else 0 }, { ready && player.isPlaying },
        { if (ready) player.start() }, { if (ready) player.pause() }, { if (ready) player.seekTo(it) },
    ) {
        Icon(Glyphs.Audio, null, Modifier.size(120.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Playback for sound and film: tap to pause, double tap a side to skip ten seconds. */
@Composable
private fun Playing(
    media: MediaPlayer?,
    now: () -> Int,
    running: () -> Boolean,
    play: () -> Unit,
    pause: () -> Unit,
    seek: (Int) -> Unit,
    picture: @Composable () -> Unit,
) {
    var position by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    var repeat by rememberSaveable { mutableStateOf(false) }
    var skipped by remember { mutableStateOf<Pair<Int, Long>?>(null) }
    val length = media?.let { runCatching { it.duration }.getOrDefault(0) } ?: 0
    // Setting a speed starts a paused player, so it is only set while playing.
    fun pace() { runCatching { media?.let { if (it.isPlaying) it.playbackParams = it.playbackParams.setSpeed(speed) } } }
    val toggle by rememberUpdatedState({ if (running()) pause() else { play(); pace() } })
    val skip by rememberUpdatedState({ seconds: Int ->
        seek((now() + seconds * 1000).coerceIn(0, length.coerceAtLeast(0)))
        skipped = seconds to System.nanoTime()
    })
    LaunchedEffect(media) {
        runCatching { media?.isLooping = repeat }
        pace()
        while (isActive) {
            position = now()
            playing = running()
            delay(300)
        }
    }
    LaunchedEffect(skipped) { delay(700); skipped = null }
    val screen = LocalView.current
    DisposableEffect(playing) {
        screen.keepScreenOn = playing
        onDispose { screen.keepScreenOn = false }
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            picture()
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    detectTapGestures(onTap = { toggle() }, onDoubleTap = { skip(if (it.x < size.width / 2) -10 else 10) })
                },
            )
            skipped?.let { Text((if (it.first > 0) "+" else "\u2212") + "10 s", style = MaterialTheme.typography.headlineMedium) }
        }
        Transport(position, length, playing, { toggle() }) { seek(it) }
        Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.CenterVertically) {
            TextButton({
                speed = when (speed) { 1f -> 1.25f; 1.25f -> 1.5f; 1.5f -> 2f; 2f -> 0.75f; else -> 1f }
                pace()
            }) { Text("$speed\u00d7") }
            WordButton({ repeat = !repeat; runCatching { media?.isLooping = repeat } }, Glyphs.Repeat, stringResource(R.string.repeat), tint = if (repeat) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun Transport(position: Int, length: Int, playing: Boolean, toggle: () -> Unit, seek: (Int) -> Unit) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    fun clock(ms: Int) = "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        SeekBar(
            dragged ?: position.toFloat(), { dragged = it },
            onValueChangeFinished = { dragged?.let { seek(it.toInt()) }; dragged = null },
            valueRange = 0f..length.coerceAtLeast(1).toFloat(),
        )
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(clock(position), style = MaterialTheme.typography.bodySmall)
            FilledIconButton(toggle, Modifier.size(50.dp)) { Icon(if (playing) Glyphs.Pause else Glyphs.Play, if (playing) stringResource(R.string.s_96_pause) else stringResource(R.string.s_97_play)) }
            Text(clock(length), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Words(file: File) {
    val text by produceState<String?>(null, file) {
        value = withContext(Dispatchers.IO) {
            val buffer = CharArray(100_000)
            val read = file.reader().use { it.read(buffer) }
            String(buffer, 0, read.coerceAtLeast(0))
        }
    }
    Text(text.orEmpty(), Modifier.fillMaxSize().documentZoom(file).verticalScroll(rememberScrollState()).padding(20.dp))
}
