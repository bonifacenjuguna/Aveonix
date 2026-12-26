package com.aveonix.app.ui.screens

import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.data.openWithAnotherApp
import com.aveonix.app.data.shareFiles
import com.aveonix.app.ui.Immersive
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.Motion
import com.aveonix.core.FileEntry
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val LONGEST = 4096
private const val SLIDE_MS = 3_000L

/** Turns the picture upright and keeps GIF and WebP moving (Android 9 and later). */
private fun load(path: String): Drawable? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(File(path))) { decoder, info, _ ->
            val long = maxOf(info.size.width, info.size.height)
            if (long > LONGEST) {
                decoder.setTargetSize(
                    (info.size.width * LONGEST / long).coerceAtLeast(1),
                    (info.size.height * LONGEST / long).coerceAtLeast(1),
                )
            }
        }
    } else {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > LONGEST) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        BitmapFactory.decodeFile(path, options)?.let { BitmapDrawable(null as android.content.res.Resources?, it) }
    }
}.getOrNull()

/** Full-screen image viewer. Videos and music have their own players. */
@Composable
fun Preview(model: AveonixViewModel, fromPage: Boolean = false) {
    // Only one of the two callers may show it.
    if (fromPage != (model.collection != null)) return
    val (items, start) = model.preview ?: return
    val context = LocalContext.current
    Dialog({ model.preview = null }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState(start.coerceIn(0, items.lastIndex)) { items.size }
        var bars by remember { mutableStateOf(true) }
        var playing by remember { mutableStateOf(false) }
        var editing by remember { mutableStateOf<FileEntry?>(null) }
        var menu by remember { mutableStateOf(false) }
        val turns = remember { mutableStateMapOf<String, Int>() }
        val entry = items[pager.currentPage]
        val liked = entry.path in model.favorites

        val view = LocalView.current
        DisposableEffect(playing) {
            view.keepScreenOn = playing
            onDispose { view.keepScreenOn = false }
        }
        LaunchedEffect(playing, pager.settledPage) {
            if (playing) {
                delay(SLIDE_MS)
                pager.animateScrollToPage((pager.settledPage + 1) % items.size)
            }
        }
        // Copy, move and delete use the folder's own flow, so the viewer closes first.
        fun leave(then: () -> Unit) {
            model.preview = null
            then()
        }
        fun carry(move: Boolean) = leave {
            val root = model.volumes.firstOrNull { entry.path.startsWith(it.path) } ?: return@leave
            model.collection = null
            model.browse(root.path, File(entry.path).parent ?: root.path)
            model.toggle(entry.path)
            model.startCarry(move)
        }

        Immersive(!bars)
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                Picture(items[page], page == pager.settledPage, turns[items[page].path] ?: 0) {
                    // A tap during a slideshow stops it and brings the controls back.
                    if (playing) { playing = false; bars = true } else bars = !bars
                }
            }
            AnimatedVisibility(bars, Modifier.align(Alignment.TopCenter), enter = fadeIn(Motion.quick()), exit = fadeOut(Motion.quick())) {
                Row(
                    Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).height(48.dp).padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Press(Glyphs.Back, R.string.back_label) { model.preview = null }
                    Column(Modifier.weight(1f)) {
                        Text(entry.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                        Text("${pager.currentPage + 1} / ${items.size}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                    }
                    Press(
                        if (liked) Glyphs.StarFilled else Glyphs.Star,
                        if (liked) R.string.starred else R.string.favorite,
                        if (liked) Color(0xFF3B82F6) else Color.White,
                    ) { model.toggleFavorite(entry.path) }
                    Box {
                        Press(Glyphs.More, R.string.info) { playing = false; menu = true }
                        DropdownMenu(menu, { menu = false }) {
                            @Composable
                            fun item(label: Int, icon: ImageVector, act: () -> Unit) =
                                DropdownMenuItem({ Text(stringResource(label)) }, { menu = false; act() }, leadingIcon = { Icon(icon, null) })
                            if (items.size > 1) item(R.string.viewer_slideshow, Glyphs.PlayLine) { playing = true; bars = false }
                            DropdownMenuItem({ Text("Open with") }, {
                                menu = false
                                playing = false
                                if (!openWithAnotherApp(context, entry)) model.show(R.string.no_app_for_file)
                            }, leadingIcon = { Icon(Glyphs.OpenOut, null) })
                            item(R.string.info, Glyphs.Info) { model.details = entry.path }
                            if (entry.kind == com.aveonix.core.FileKind.IMAGE) item(R.string.set_as, Glyphs.Image) { playing = false; model.setAs = entry.path }
                            if (entry.kind == com.aveonix.core.FileKind.VIDEO) item(R.string.open_in_editor, Glyphs.Edit) { val path = entry.path; model.preview = null; model.videoEdit = path }
                            item(R.string.copy_label, Glyphs.Copy) { carry(false) }
                            item(R.string.move_label, Glyphs.Move) { carry(true) }
                            item(R.string.move_to_vault, Glyphs.Lock) { model.moveToVault(listOf(entry.path)) }
                        }
                    }
                }
            }
            AnimatedVisibility(bars, Modifier.align(Alignment.BottomCenter), enter = fadeIn(Motion.quick()), exit = fadeOut(Motion.quick())) {
                Column(
                    Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                        Tool(Glyphs.Rotate, R.string.viewer_rotate) { turns[entry.path] = ((turns[entry.path] ?: 0) + 1) % 4 }
                        Tool(Glyphs.Edit, R.string.viewer_edit) { playing = false; editing = entry }
                        Tool(Glyphs.Share, R.string.share) { playing = false; shareFiles(context, listOf(entry.path)) }
                        Tool(Glyphs.Trash, R.string.delete_label) {
                            leave {
                                model.clearSelection()
                                model.toggle(entry.path)
                                model.askDelete()
                            }
                        }
                    }
                }
            }
            editing?.let { picture ->
                ImageEditor(picture, onClose = { editing = null }) {
                    // Saved as a new file, so the list is read again.
                    model.preview = null
                    model.refresh()
                    model.show(R.string.edit_saved)
                }
            }
        }
    }
}

@Composable
private fun Picture(entry: FileEntry, settled: Boolean, turns: Int, onTap: () -> Unit) {
    var loaded by remember(entry.path, entry.modified) { mutableStateOf(false) }
    val drawable by produceState<Drawable?>(null, entry.path, entry.modified) {
        value = withContext(Dispatchers.IO) { load(entry.path) }
        loaded = true
    }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var shift by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(settled, turns) {
        zoom = 1f
        shift = Offset.Zero
    }

    // Size of the picture once the view has fitted it, then turned.
    fun turned(): Pair<Float, Float> {
        val d = drawable ?: return 0f to 0f
        if (d.intrinsicWidth <= 0 || d.intrinsicHeight <= 0) return 0f to 0f
        val s = minOf(box.width.toFloat() / d.intrinsicWidth, box.height.toFloat() / d.intrinsicHeight)
        val w = d.intrinsicWidth * s
        val h = d.intrinsicHeight * s
        return if (turns % 2 == 0) w to h else h to w
    }
    fun base(): Float {
        val (w, h) = turned()
        if (w <= 0f || h <= 0f) return 1f
        val x = box.width / w
        val y = box.height / h
        return minOf(x, y)
    }
    fun held(to: Offset, at: Float): Offset {
        val (w, h) = turned()
        val x = ((w * base() * at - box.width) / 2).coerceAtLeast(0f)
        val y = ((h * base() * at - box.height) / 2).coerceAtLeast(0f)
        return Offset(to.x.coerceIn(-x, x), to.y.coerceIn(-y, y))
    }
    val tap by rememberUpdatedState(onTap)

    Box(
        Modifier.fillMaxSize().clipToBounds().onSizeChanged { box = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = {
                        zoom = if (zoom > 1f) 1f else 2.5f
                        shift = Offset.Zero
                    },
                )
            }
            .pointerInput(drawable, turns) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var travelled = Offset.Zero
                    do {
                        val event = awaitPointerEvent()
                        val pinch = event.changes.count { it.pressed } > 1
                        val pan = event.calculatePan()
                        travelled += pan
                        if (pinch || abs(travelled.x) + abs(travelled.y) > viewConfiguration.touchSlop) {
                            val next = (zoom * event.calculateZoom()).coerceIn(1f, 6f)
                            val from = if (pinch) event.calculateCentroid() - Offset(size.width / 2f, size.height / 2f) else Offset.Zero
                            val moved = held((shift - from) * (next / zoom) + from + pan, next)
                            // An unzoomed picture at its edge leaves the swipe to the pager.
                            if (pinch || zoom > 1f || moved.x != shift.x) {
                                zoom = next
                                shift = moved
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val shown = drawable
        if (shown != null) {
            AndroidView(
                { ImageView(it).apply { scaleType = ImageView.ScaleType.FIT_CENTER } },
                Modifier.fillMaxSize().graphicsLayer {
                    rotationZ = turns * 90f
                    scaleX = base() * zoom
                    scaleY = scaleX
                    translationX = shift.x
                    translationY = shift.y
                },
            ) { image ->
                image.contentDescription = entry.name
                if (image.drawable !== shown) image.setImageDrawable(shown)
                (shown as? Animatable)?.start()
            }
        } else if (loaded) {
            Icon(Glyphs.Image, entry.name, Modifier.size(64.dp), tint = Color.White)
        } else {
            CircularProgressIndicator(color = Color.White)
        }
    }
}

@Composable
private fun Press(icon: ImageVector, label: Int, tint: Color = Color.White, click: () -> Unit) {
    com.aveonix.app.ui.WordButton(click, icon, stringResource(label), tint = tint, words = false)
}

@Composable
private fun Tool(icon: ImageVector, label: Int, click: () -> Unit) {
    com.aveonix.app.ui.WordButton(click, icon, stringResource(label), tint = Color.White)
}
