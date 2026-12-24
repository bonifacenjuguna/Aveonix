package com.aveonix.app.ui.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.BuildConfig
import com.aveonix.app.R
import com.aveonix.app.data.ThemeMode
import com.aveonix.app.ui.icons.Glyphs

@Composable
fun DrawerContent(
    model: AveonixViewModel,
    progress: () -> Float,
    onOpenVolume: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        var order = 0
        // Items follow one another, driven by the same progress as the drawer.
        fun follow(): Modifier {
            val index = order++
            return Modifier.graphicsLayer {
                val local = ((progress() - index * 0.035f) / 0.55f).coerceIn(0f, 1f)
                alpha = local
                translationX = -48.dp.toPx() * (1f - local)
            }
        }

        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            modifier = follow().padding(12.dp),
        )
        SectionLabel(R.string.drawer_storage, follow())
        model.volumes.forEach { volume ->
            val name = if (volume.removable) R.string.storage_removable else R.string.storage_internal
            DrawerRow(Glyphs.Drive, stringResource(name), follow()) { onOpenVolume(volume.path) }
        }
        Spacer(Modifier.height(8.dp))
        DrawerRow(Glyphs.Star, stringResource(R.string.drawer_favorites), follow(), onClick = { model.openFavorites() })
        DrawerRow(Glyphs.of(com.aveonix.core.FileKind.DOCUMENT), stringResource(R.string.recent), follow(), onClick = { model.openRecent() })
        DrawerRow(Glyphs.Trash, stringResource(R.string.drawer_trash), follow(), onClick = { model.openTrash() })

        SectionLabel(R.string.drawer_theme, follow())
        Row(follow(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                val label = when (mode) {
                    ThemeMode.SYSTEM -> R.string.theme_system
                    ThemeMode.LIGHT -> R.string.theme_light
                    ThemeMode.BLACK -> R.string.theme_black
                }
                FilterChip(
                    selected = model.themeMode == mode,
                    onClick = { model.chooseTheme(mode) },
                    label = { Text(stringResource(label), maxLines = 1, softWrap = false) },
                )
            }
        }
        Row(
            follow()
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .toggleable(model.reduceMotion, role = Role.Switch) { model.chooseReduceMotion(it) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.drawer_reduce_motion), Modifier.weight(1f))
            Switch(checked = model.reduceMotion, onCheckedChange = null)
        }
        Row(
            follow()
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .toggleable(model.showHidden, role = Role.Switch) { model.chooseShowHidden(it) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.show_hidden), Modifier.weight(1f))
            Switch(checked = model.showHidden, onCheckedChange = null)
        }
        Text(
            stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = follow().padding(12.dp),
        )
    }
}

@Composable
private fun SectionLabel(text: Int, modifier: Modifier) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
    )
}

/** A row with no [onClick] is a feature still on the roadmap and says so. */
@Composable
private fun DrawerRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier,
    note: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val color = if (onClick == null) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, color = color)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}
