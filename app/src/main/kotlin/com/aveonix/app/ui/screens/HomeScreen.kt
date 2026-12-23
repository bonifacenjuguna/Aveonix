package com.aveonix.app.ui.screens

import android.os.Environment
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.data.Volume
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.FileKind
import com.aveonix.core.Format
import java.io.File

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
    val available = remember(internal?.path) {
        internal?.let { root -> places.filter { File(root.path, it.directory).isDirectory } }.orEmpty()
    }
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
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable {
                            internal?.let { model.browse(it.path, File(it.path, place.directory).absolutePath) }
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Glyphs.of(place.kind), contentDescription = null, tint = kindTint(place.kind))
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(place.title), Modifier.weight(1f))
                    Icon(Glyphs.Chevron, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun VolumeSheet(volume: Volume, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(colors.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(24.dp),
    ) {
        Text(
            stringResource(if (volume.removable) R.string.storage_removable else R.string.storage_internal),
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSecondaryContainer,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.storage_free, Format.size(volume.free), Format.size(volume.total)),
            color = colors.onSecondaryContainer,
        )
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(colors.surfaceContainer)) {
            Box(
                Modifier
                    .fillMaxWidth(volume.usedFraction)
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
            )
        }
    }
}
