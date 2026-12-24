package com.aveonix.app.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.aveonix.app.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import android.os.Environment
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.data.Volume
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.Motion
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.FileKind
import com.aveonix.core.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private data class Place(val title: Int, val directory: String, val kind: FileKind)

private val places = listOf(
    Place(R.string.place_downloads, Environment.DIRECTORY_DOWNLOADS, FileKind.ARCHIVE),
    Place(R.string.place_camera, Environment.DIRECTORY_DCIM, FileKind.IMAGE),
    Place(R.string.place_pictures, Environment.DIRECTORY_PICTURES, FileKind.IMAGE),
    Place(R.string.place_documents, Environment.DIRECTORY_DOCUMENTS, FileKind.DOCUMENT),
    Place(R.string.place_music, Environment.DIRECTORY_MUSIC, FileKind.AUDIO),
    Place(R.string.place_movies, Environment.DIRECTORY_MOVIES, FileKind.VIDEO),
)

/** Recent media and favorites join Home in 0.5. */
@Composable
fun HomeScreen(model: AveonixViewModel, onMenu: () -> Unit) {
    val internal = model.volumes.firstOrNull { !it.removable }
    // Item counts are read off the main thread and again after every change.
    val counts by produceState(emptyMap<String, Int>(), internal?.path, model.revision) {
        val root = internal?.path ?: return@produceState
        value = withContext(Dispatchers.IO) {
            places.mapNotNull { place ->
                val folder = File(root, place.directory)
                folder.list()?.let { names -> place.directory to names.count { !it.startsWith('.') } }
            }.toMap()
        }
    }
    val available = places.filter { it.directory in counts }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader(stringResource(R.string.home_title), onMenu)
        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(model.volumes, key = { it.path }) { volume ->
                VolumeSheet(volume) { model.browse(volume.path) }
            }
            if (available.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.home_places),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp, top = 12.dp),
                    )
                }
            }
            items(available, key = { it.directory }) { place ->
                PlaceRow(place, counts.getValue(place.directory), available.indexOf(place)) {
                    internal?.let { model.browse(it.path, File(it.path, place.directory).absolutePath) }
                }
            }
        }
    }
}

@Composable
private fun PlaceRow(place: Place, count: Int, index: Int, onClick: () -> Unit) {
    val reduced = LocalReducedMotion.current
    val enter = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        delay(index * 60L)
        enter.animateTo(1f, Motion.playful())
    }
    Row(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationX = (1f - enter.value) * size.width * 0.4f
                alpha = enter.value.coerceIn(0f, 1f)
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyphs.of(place.kind), null, tint = kindTint(place.kind), modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Text(stringResource(place.title), Modifier.weight(1f))
        Text("$count", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun VolumeSheet(volume: Volume, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val reduced = LocalReducedMotion.current
    val fill = remember(volume.path) { Animatable(0f) }
    LaunchedEffect(volume.usedFraction) { fill.animateTo(volume.usedFraction, Motion.smooth()) }
    val spin = if (reduced) 0f else rememberInfiniteTransition(label = "orbit").animateFloat(
        0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "spin",
    ).value
    Box(Modifier.fillMaxWidth().height(264.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(240.dp)) {
            val line = 14.dp.toPx()
            drawCircle(colors.surfaceContainerHigh, style = Stroke(line))
            val sweep = 360f * fill.value
            drawArc(colors.primary.copy(alpha = 0.18f), -90f, sweep, false, style = Stroke(line * 2.4f, cap = StrokeCap.Round))
            drawArc(colors.primary, -90f, sweep, false, style = Stroke(line, cap = StrokeCap.Round))
            // Three comets circling outside the gauge.
            listOf(colors.primary, colors.tertiary, colors.onSurface).forEachIndexed { i, color ->
                for (t in 0..10) {
                    val angle = Math.toRadians((spin * (i + 1) + i * 120 - t * 4).toDouble())
                    val r = size.width / 2 + (10 + i * 5).dp.toPx()
                    drawCircle(
                        color, (3.5f - t * 0.3f).dp.toPx(),
                        center + Offset(cos(angle).toFloat() * r, sin(angle).toFloat() * r), 1f - t / 11f,
                    )
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.storage_used, (fill.value * 100).roundToInt()), style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(R.string.storage_free, Format.size(volume.free), Format.size(volume.total)), style = MaterialTheme.typography.bodySmall)
            Text(
                stringResource(if (volume.removable) R.string.storage_removable else R.string.storage_internal),
                color = colors.primary,
            )
        }
    }
}
