package com.aveonix.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.Motion
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

private fun decode(path: String, kind: FileKind, max: Int): Bitmap? = runCatching {
    fun image(read: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        read(o)
        o.inSampleSize = 1
        while (maxOf(o.outWidth, o.outHeight) / o.inSampleSize > max) o.inSampleSize *= 2
        o.inJustDecodeBounds = false
        return read(o)
    }
    if (kind == FileKind.IMAGE) return@runCatching image { BitmapFactory.decodeFile(path, it) }
    val media = MediaMetadataRetriever()
    try {
        media.setDataSource(path)
        if (kind == FileKind.VIDEO) {
            media.frameAtTime?.let {
                val scale = minOf(1f, max.toFloat() / maxOf(it.width, it.height))
                Bitmap.createScaledBitmap(it, (it.width * scale).toInt(), (it.height * scale).toInt(), true)
            }
        } else {
            media.embeddedPicture?.let { art -> image { BitmapFactory.decodeByteArray(art, 0, art.size, it) } }
        }
    } finally {
        media.release()
    }
}.getOrNull()

/** A thumbnail where the file has one, otherwise its glyph. */
@Composable
fun Thumb(entry: FileEntry, modifier: Modifier, max: Int = 256, fit: ContentScale = ContentScale.Crop) {
    val tint = kindTint(entry.kind)
    val key = "${entry.path}|${entry.modified}|$max"
    val media = entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO || entry.kind == FileKind.AUDIO
    val picture by produceState(cache.get(key), key) {
        value = cache.get(key) ?: if (!media) null else withContext(Dispatchers.IO) {
            decode(entry.path, entry.kind, max)?.also { cache.put(key, it) }
        }
    }
    Box(modifier.background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        val shown = picture
        if (shown == null) {
            Icon(Glyphs.of(entry.kind), null, tint = tint)
        } else {
            Image(shown.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = fit)
            if (entry.kind == FileKind.VIDEO && fit == ContentScale.Crop) Icon(Glyphs.of(entry.kind), null)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridCell(entry: FileEntry, selected: Boolean, modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    Column(modifier.padding(3.dp).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(contentAlignment = Alignment.Center) {
            Thumb(entry, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(if (selected) 40.dp else 10.dp)))
            if (selected) Icon(Glyphs.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
        }
        Text(entry.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun FindBar(model: AveonixViewModel) {
    Column(Modifier.padding(horizontal = 12.dp)) {
        OutlinedTextField(
            model.query, model::search, Modifier.fillMaxWidth(), singleLine = true,
            shape = RoundedCornerShape(16.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip({ model.grid = !model.grid }, { Text(stringResource(if (model.grid) R.string.view_list else R.string.view_grid)) })
            val sorts = listOf(R.string.sort_name, R.string.sort_newest, R.string.sort_largest, R.string.sort_type)
            AssistChip(
                { model.sort = SortBy.entries[(model.sort.ordinal + 1) % 4] },
                { Text(stringResource(sorts[model.sort.ordinal])) },
            )
            listOf(
                FileKind.IMAGE to R.string.only_images, FileKind.VIDEO to R.string.only_videos,
                FileKind.AUDIO to R.string.only_audio, FileKind.DOCUMENT to R.string.only_docs,
            ).forEach { (kind, label) ->
                FilterChip(model.only == kind, { model.only = kind.takeIf { model.only != it } }, { Text(stringResource(label)) })
            }
        }
    }
}

/** Full-screen swipeable preview of images, video and audio. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Preview(model: AveonixViewModel, fromPage: Boolean = false) {
    // Only one of the two callers may show it, or a video would play twice.
    if (fromPage != (model.collection != null)) return
    val (items, start) = model.preview ?: return
    Dialog({ model.preview = null }, DialogProperties(usePlatformDefaultWidth = false)) {
        val reduced = LocalReducedMotion.current
        val open = remember { Animatable(if (reduced) 1f else 0f) }
        LaunchedEffect(Unit) { open.animateTo(1f, Motion.playful()) }
        val pager = rememberPagerState(start) { items.size }
        Surface(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = 0.7f + 0.3f * open.value
                scaleY = scaleX
                alpha = open.value.coerceIn(0f, 1f)
            },
            color = androidx.compose.ui.graphics.Color.Black,
            contentColor = androidx.compose.ui.graphics.Color.White,
        ) {
            Box(Modifier.safeDrawingPadding()) {
                HorizontalPager(pager) { page ->
                    val entry = items[page]
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        if (entry.kind == FileKind.IMAGE) {
                            var zoom by remember { mutableFloatStateOf(1f) }
                            Thumb(
                                entry,
                                Modifier.fillMaxSize()
                                    // Double tap zooms; swiping still changes page.
                                    .combinedClickable(onClick = {}, onDoubleClick = { zoom = if (zoom > 1f) 1f else 2.5f })
                                    .graphicsLayer { scaleX = zoom; scaleY = zoom },
                                2048, ContentScale.Fit,
                            )
                        } else if (page == pager.settledPage) {
                            if (entry.kind == FileKind.AUDIO) Thumb(entry, Modifier.size(240.dp), 512)
                            AndroidView(
                                { context ->
                                    VideoView(context).apply {
                                        setMediaController(MediaController(context).also { it.setAnchorView(this) })
                                        setVideoPath(File(entry.path).path)
                                        setOnPreparedListener { start() }
                                    }
                                },
                                Modifier.align(if (entry.kind == FileKind.AUDIO) Alignment.BottomCenter else Alignment.Center),
                                onRelease = { it.stopPlayback() },
                            )
                        } else {
                            Thumb(entry, Modifier.size(240.dp), 512)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ model.preview = null }) { Icon(Glyphs.Close, stringResource(R.string.close)) }
                    Text(items[pager.currentPage].name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
