package com.aveonix.app.ui.screens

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
            items(available.chunked(2), key = { it.first().directory }) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { place ->
                        PlaceTile(place, counts.getValue(place.directory), Modifier.weight(1f)) {
                            internal?.let { model.browse(it.path, File(it.path, place.directory).absolutePath) }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PlaceTile(place: Place, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val tint = kindTint(place.kind)
    Column(
        modifier
            .heightIn(min = 136.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(tint.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(20.dp),
    ) {
        Icon(Glyphs.of(place.kind), contentDescription = null, tint = tint, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(20.dp))
        Text(stringResource(place.title), style = MaterialTheme.typography.titleMedium)
        Text(
            if (count == 0) {
                stringResource(R.string.item_count_zero)
            } else {
                pluralStringResource(R.plurals.item_count, count, count)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VolumeSheet(volume: Volume, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fill = remember(volume.path) { Animatable(0f) }
    LaunchedEffect(volume.usedFraction) { fill.animateTo(volume.usedFraction, Motion.smooth()) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(colors.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(24.dp),
    ) {
        Text(
            stringResource(if (volume.removable) R.string.storage_removable else R.string.storage_internal),
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSecondaryContainer,
        )
        Text(
            stringResource(R.string.storage_used, (volume.usedFraction * 100).roundToInt()),
            style = MaterialTheme.typography.displaySmall,
            color = colors.onSecondaryContainer,
        )
        Text(
            stringResource(R.string.storage_free, Format.size(volume.free), Format.size(volume.total)),
            color = colors.onSecondaryContainer,
        )
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(colors.surfaceContainer)) {
            Box(
                Modifier
                    .fillMaxWidth(fill.value.coerceIn(0f, 1f))
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            )
        }
    }
}
