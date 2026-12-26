package com.aveonix.app.ui.lock

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.os.Build
import android.os.ParcelFileDescriptor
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
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.core.FileKind
import com.aveonix.core.FileKinds
import com.aveonix.core.VaultItem
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val textTypes = setOf("txt", "md", "json", "xml", "csv", "log", "html", "srt")

/**
 * Opens a file inside the vault, so no other app, history or notification learns its name.
 * The readable copy lives in private cache and is erased on leaving.
 */
@Composable
internal fun VaultViewer(model: AveonixViewModel, item: VaultItem, back: () -> Unit, delete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(false) }
    var failed by remember(item.id) { mutableStateOf(false) }
    val extension = FileKinds.extensionOf(item.name)
    val previews = item.kind == FileKind.IMAGE || item.kind == FileKind.VIDEO || item.kind == FileKind.AUDIO ||
        extension == "pdf" || extension in textTypes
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
                com.aveonix.app.ui.WordButton({ menu = true }, Glyphs.More, "More")
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem({ Text("Move out") }, { menu = false; model.vault.moveOut(listOf(item)); back() })
                    DropdownMenuItem({ Text("Info") }, { menu = false; info = true })
                    DropdownMenuItem({ Text("Delete") }, { menu = false; delete() })
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds(), Alignment.Center) {
            val file = copy
            when {
                !previews -> Note("No preview for this kind of file. Move it out to open it.")
                failed -> Note("This file could not be opened.")
                file == null -> CircularProgressIndicator()
                item.kind == FileKind.IMAGE -> Picture(file)
                item.kind == FileKind.VIDEO -> Video(file) { failed = true }
                item.kind == FileKind.AUDIO -> Sound(file) { failed = true }
                extension == "pdf" -> Pages(file) { failed = true }
                else -> Words(file)
            }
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
    val gestures = rememberTransformableState { scale, pan, _ ->
        zoom = (zoom * scale).coerceIn(1f, 6f)
        shift = if (zoom == 1f) Offset.Zero else shift + pan
    }
    picture?.let {
        Image(
            it.asImageBitmap(), null,
            Modifier.fillMaxSize().transformable(gestures).graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = shift.x
                translationY = shift.y
            },
            contentScale = ContentScale.Fit,
        )
    } ?: CircularProgressIndicator()
}

@Composable
private fun Video(file: File, fail: () -> Unit) {
    var view by remember { mutableStateOf<VideoView?>(null) }
    var length by remember { mutableIntStateOf(0) }
    var position by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (isActive) {
            view?.let { position = it.currentPosition; playing = it.isPlaying }
            delay(300)
        }
    }
    DisposableEffect(Unit) { onDispose { view?.stopPlayback() } }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            AndroidView({ context ->
                VideoView(context).apply {
                    setOnPreparedListener { length = it.duration; start() }
                    setOnErrorListener { _, _, _ -> fail(); true }
                    setVideoPath(file.path)
                    view = this
                }
            })
        }
        Transport(position, length, playing, { view?.let { if (it.isPlaying) it.pause() else it.start() } }) { view?.seekTo(it) }
    }
}

@Composable
private fun Sound(file: File, fail: () -> Unit) {
    val player = remember(file) { MediaPlayer() }
    var length by remember { mutableIntStateOf(0) }
    var position by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    DisposableEffect(player) {
        runCatching {
            player.setDataSource(file.path)
            player.setOnPreparedListener { ready = true; length = it.duration; it.start() }
            player.setOnErrorListener { _, _, _ -> fail(); true }
            player.prepareAsync()
        }.onFailure { fail() }
        onDispose { player.release() }
    }
    LaunchedEffect(ready) {
        while (ready && isActive) {
            position = player.currentPosition
            playing = player.isPlaying
            delay(300)
        }
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            Icon(Glyphs.Audio, null, Modifier.size(120.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Transport(position, length, playing, { if (ready) { if (player.isPlaying) player.pause() else player.start() } }) {
            if (ready) player.seekTo(it)
        }
    }
}

@Composable
private fun Transport(position: Int, length: Int, playing: Boolean, toggle: () -> Unit, seek: (Int) -> Unit) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    fun clock(ms: Int) = "${ms / 60000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        com.aveonix.app.ui.SeekBar(
            dragged ?: position.toFloat(), { dragged = it },
            onValueChangeFinished = { dragged?.let { seek(it.toInt()) }; dragged = null },
            valueRange = 0f..length.coerceAtLeast(1).toFloat(),
        )
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(clock(position), style = MaterialTheme.typography.bodySmall)
            FilledIconButton(toggle, Modifier.size(50.dp)) { Icon(if (playing) Glyphs.Pause else Glyphs.Play, if (playing) "Pause" else "Play") }
            Text(clock(length), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private class Pdf(file: File) {
    private val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(descriptor)
    private val turn = Mutex()
    private var closed = false
    val count = renderer.pageCount

    suspend fun page(index: Int): Bitmap? = turn.withLock {
        if (closed) return null
        withContext(Dispatchers.IO) {
            renderer.openPage(index).use { page ->
                val width = 1080
                val height = (width.toLong() * page.height / page.width.coerceAtLeast(1)).toInt().coerceIn(1, 4096)
                Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                    it.eraseColor(android.graphics.Color.WHITE)
                    page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                }
            }
        }
    }

    fun close() {
        // A page still rendering keeps the renderer; the next collection closes the descriptor.
        if (turn.tryLock()) {
            closed = true
            renderer.close()
            descriptor.close()
            turn.unlock()
        } else closed = true
    }
}

@Composable
private fun Pages(file: File, fail: () -> Unit) {
    val pdf = remember(file) { runCatching { Pdf(file) }.getOrNull() }
    if (pdf == null) {
        LaunchedEffect(Unit) { fail() }
        return
    }
    DisposableEffect(pdf) { onDispose { pdf.close() } }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(pdf.count) { index ->
            val picture by produceState<Bitmap?>(null, index) { value = pdf.page(index) }
            picture?.let { Image(it.asImageBitmap(), "Page ${index + 1}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
                ?: Box(Modifier.fillMaxWidth().aspectRatio(0.7f))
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
    Text(text.orEmpty(), Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp))
}
