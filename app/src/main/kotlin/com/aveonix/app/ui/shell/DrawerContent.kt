package com.aveonix.app.ui.shell

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.BuildConfig
import com.aveonix.app.R
import com.aveonix.app.data.ThemeMode
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.theme.Accents
import com.aveonix.app.ui.theme.LocalReducedMotion
import com.aveonix.app.ui.theme.kindTint
import com.aveonix.core.FileKind
import kotlin.math.*

/** A living network drifts behind glass tiles that swing in as the drawer opens. */
@Composable
fun DrawerContent(model: AveonixViewModel, progress: () -> Float, onOpenVolume: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val time = if (LocalReducedMotion.current) {
        remember { mutableFloatStateOf(0f) }
    } else {
        rememberInfiniteTransition(label = "net").animateFloat(
            0f, 6.2831855f, infiniteRepeatable(tween(30000, easing = LinearEasing)), label = "time",
        )
    }
    var order = 0
    fun swing(): Modifier {
        val index = order++
        return Modifier.graphicsLayer {
            val p = ((progress() - index * 0.05f) / 0.55f).coerceIn(0f, 1f)
            alpha = p
            rotationY = -75f * (1f - p)
            translationX = -40.dp.toPx() * (1f - p)
            cameraDistance = 12f * density
        }
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val t = time.value
            val nodes = List(34) { i ->
                Offset(
                    size.width * ((i * 0.618f) % 1f) + sin(t * (1 + i % 3) + i) * 22.dp.toPx(),
                    size.height * ((i * 0.381f) % 1f) + cos(t * (1 + i % 2) + i) * 22.dp.toPx(),
                )
            }
            nodes.forEachIndexed { i, a ->
                drawCircle(colors.primary.copy(alpha = 0.45f), 2.5.dp.toPx(), a)
                for (j in i + 1 until nodes.size) {
                    val near = 1f - (a - nodes[j]).getDistance() / 110.dp.toPx()
                    if (near > 0f) drawLine(colors.primary.copy(alpha = 0.3f * near), a, nodes[j], 1.dp.toPx())
                }
            }
        }
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.app_name), swing(), style = MaterialTheme.typography.displaySmall, color = colors.primary)
            model.volumes.forEach { volume ->
                val name = if (volume.removable) R.string.storage_removable else R.string.storage_internal
                Column(swing().glass().clickable { onOpenVolume(volume.path) }.padding(14.dp)) {
                    Text(stringResource(name))
                    LinearProgressIndicator(progress = { volume.usedFraction }, Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile(Glyphs.Star, R.string.drawer_favorites, kindTint(FileKind.FOLDER), swing().weight(1f)) { model.openFavorites() }
                Tile(Glyphs.of(FileKind.DOCUMENT), R.string.recent, kindTint(FileKind.DOCUMENT), swing().weight(1f)) { model.openRecent() }
                Tile(Glyphs.Trash, R.string.drawer_trash, kindTint(FileKind.VIDEO), swing().weight(1f)) { model.openTrash() }
            }
            Column(swing().glass().padding(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val label = when (mode) {
                            ThemeMode.SYSTEM -> R.string.theme_system
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.BLACK -> R.string.theme_black
                        }
                        FilterChip(model.themeMode == mode, { model.chooseTheme(mode) }, { Text(stringResource(label), maxLines = 1, softWrap = false) })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Accents.forEachIndexed { i, accent ->
                        val name = stringResource(R.string.accent_number, i + 1)
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).clickable { model.chooseAccent(i) }
                                .semantics { contentDescription = name }
                                .border(2.dp, if (model.accent == i) colors.onSurface else Color.Transparent, CircleShape)
                                .padding(7.dp).background(accent.first, CircleShape),
                        )
                    }
                }
                Toggle(R.string.drawer_reduce_motion, model.reduceMotion) { model.chooseReduceMotion(it) }
                Toggle(R.string.show_hidden, model.showHidden) { model.chooseShowHidden(it) }
            }
            Text(stringResource(R.string.version_label, BuildConfig.VERSION_NAME), swing(), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Modifier.glass(): Modifier {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    return fillMaxWidth().clip(shape).background(colors.surface.copy(alpha = 0.78f))
        .border(1.dp, Brush.linearGradient(listOf(colors.primary.copy(alpha = 0.8f), Color.Transparent, colors.tertiary.copy(alpha = 0.6f))), shape)
}

@Composable
private fun Tile(icon: ImageVector, label: Int, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(tint.copy(alpha = 0.2f)).clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = tint)
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun Toggle(label: Int, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = change).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = null)
    }
}
