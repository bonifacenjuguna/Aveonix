package com.aveonix.app.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.aveonix.app.ui.autoFocus
import java.util.UUID
import com.aveonix.app.VideoStore
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.FilterQuality
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.ui.SelectMark
import com.aveonix.app.ui.SelectionWash
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.*
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 6).toInt()) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

internal fun decode(path: String, kind: FileKind, max: Int): Bitmap? = runCatching {
    fun image(read: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        read(o)
        o.inSampleSize = 1
        // Keep the short side sharp after cropping; cap very long images.
        while (minOf(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= max ||
            maxOf(o.outWidth, o.outHeight) / o.inSampleSize > 4096) o.inSampleSize *= 2
        o.inJustDecodeBounds = false
        return read(o)
    }
    if (kind == FileKind.IMAGE) return@runCatching image { BitmapFactory.decodeFile(path, it) }?.let { com.aveonix.app.data.upright(path, it) }
    val media = MediaMetadataRetriever()
    try {
        media.setDataSource(path)
        if (kind == FileKind.VIDEO) {
            media.frameAtTime?.let {
                // Sized by the short side, so a cropped square stays sharp.
                val scale = minOf(1f, max.toFloat() / minOf(it.width, it.height))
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
fun Thumb(entry: FileEntry, modifier: Modifier, max: Int = 512, fit: ContentScale = ContentScale.Crop, badge: Boolean = true) {
    val tint = kindTint(entry.kind)
    val key = "${entry.path}|${entry.modified}|$max|hd"
    val media = entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO || entry.kind == FileKind.AUDIO
    val folder = File(LocalContext.current.cacheDir, "thumbs")
    val picture by produceState(cache.get(key), key) {
        value = cache.get(key) ?: if (!media) null else withContext(Dispatchers.IO) {
            // Saved on the phone, so the next launch shows pictures without decoding the originals.
            val saved = File(folder, UUID.nameUUIDFromBytes(key.toByteArray()).toString())
            (BitmapFactory.decodeFile(saved.path) ?: decode(entry.path, entry.kind, max)?.also { made ->
                runCatching {
                    folder.mkdirs()
                    saved.outputStream().use {
                        made.compress(if (made.hasAlpha()) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it)
                    }
                }
            })?.also { cache.put(key, it) }
        }
    }
    Box(modifier.background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        val shown = picture
        if (shown == null) {
            Icon(Glyphs.of(entry.kind), null, tint = tint)
        } else {
            Image(shown.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = fit, filterQuality = FilterQuality.High)
            if (badge && entry.kind == FileKind.VIDEO && fit == ContentScale.Crop) PlayBadge()
        }
        // How far this video has been watched.
        if (entry.kind == FileKind.VIDEO && fit == ContentScale.Crop) {
            val store = VideoStore.get(LocalContext.current)
            val done = remember(entry.path, store.version) { store.fraction(entry.path) }
            if (done > 0f) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(done).height(3.dp).background(MaterialTheme.colorScheme.primary))
        }
    }
}

/** A small round play mark that says "video" and scales with the thumbnail. */
@Composable
private fun PlayBadge() {
    Canvas(Modifier.fillMaxSize()) {
        val r = minOf(size.minDimension * 0.2f, 18.dp.toPx())
        drawCircle(Color.Black.copy(alpha = 0.55f), r)
        drawCircle(Color.White.copy(alpha = 0.9f), r, style = Stroke(1.dp.toPx()))
        // Nudged right, so the triangle looks centred.
        val play = Path().apply {
            moveTo(center.x - r * 0.28f, center.y - r * 0.45f)
            lineTo(center.x + r * 0.5f, center.y)
            lineTo(center.x - r * 0.28f, center.y + r * 0.45f)
            close()
        }
        drawPath(play, Color.White)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridCell(entry: FileEntry, selected: Boolean, modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit, note: String? = null) {
    Column(modifier.padding(3.dp).combinedClickable(onClick = onClick, onLongClick = onLongClick)) {
        Box(contentAlignment = Alignment.Center) {
            Thumb(entry, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(if (selected) 40.dp else 10.dp)))
            if (selected) Box(Modifier.matchParentSize().background(SelectionWash, RoundedCornerShape(40.dp))) {
                SelectMark(true, Modifier.align(Alignment.TopEnd))
            }
        }
        Text(entry.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
    }
}

@Composable
fun FindBar(model: AveonixViewModel) {
    Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
        OutlinedTextField(
            model.query, model::search, Modifier.fillMaxWidth().autoFocus(), singleLine = true,
            shape = androidx.compose.foundation.shape.CircleShape,
            placeholder = { Text(stringResource(R.string.search_hint)) },
        )
    }
}
