package com.aveonix.app.ui.shell

import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import com.aveonix.app.Tab
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.data.ThemeMode
import com.aveonix.app.data.VaultStore
import com.aveonix.app.VaultPage
import com.aveonix.app.ui.icons.Glyphs
import com.aveonix.app.ui.lock.AppLockScreen
import com.aveonix.core.Trash
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A plain list whose rows slide in as the drawer opens. */
@Composable
fun DrawerContent(model: AveonixViewModel, progress: () -> Float, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    var settings by rememberSaveable { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    var licences by rememberSaveable { mutableStateOf(false) }
    if (licences) com.aveonix.app.ui.screens.Licenses { licences = false }
    var appLock by rememberSaveable { mutableStateOf(false) }
    val trashBytes by produceState<Long?>(null, model.volumes, model.revision, model.trash) {
        value = withContext(Dispatchers.IO) {
            model.volumes.flatMap { Trash.list(File(it.path)) }
                .sumOf { item -> item.item.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp)) {
        // Scrolls on its own, so the themes stay pinned to the bottom.
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.app_name), Modifier.padding(8.dp), style = MaterialTheme.typography.titleLarge)
        model.volumes.firstOrNull()?.let { volume ->
            val total = remember(volume.path) { java.io.File(volume.path).totalSpace.coerceAtLeast(1L) }
            val used = (1f - volume.free.toFloat() / total).coerceIn(0f, 1f)
            fun size(bytes: Long) = Formatter.formatShortFileSize(context, bytes)
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).clickable { onClose(); model.select(Tab.STORAGE) }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(92.dp).border(2.dp, colors.primary.copy(alpha = 0.3f), CircleShape), Alignment.Center) {
                    com.aveonix.app.ui.actions.LiquidOrb(used, paused = false, size = 82.dp)
                    Text(
                        "${(used * 100).toInt()}%",
                        Modifier.background(colors.background.copy(alpha = 0.7f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Column(Modifier.padding(start = 16.dp)) {
                    Text(stringResource(if (volume.removable) R.string.storage_removable else R.string.storage_internal), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.free_only, size(volume.free)), style = MaterialTheme.typography.bodySmall)
                    Text(size(total), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Line(Glyphs.Trash, R.string.drawer_trash, trashBytes?.let { Formatter.formatShortFileSize(context, it) }) { onClose(); model.openTrash() }
        Line(Glyphs.Lock, R.string.lock_app, stringResource(if (model.lock.enabled) R.string.lock_state_on else R.string.lock_state_off)) { appLock = true }
        HorizontalDivider(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), color = colors.outlineVariant)
        Line(Glyphs.Gear, R.string.settings, null) { settings = !settings }
        AnimatedVisibility(settings) {
            Column(Modifier.padding(horizontal = 8.dp)) {
                Toggle(R.string.drawer_reduce_motion, model.reduceMotion) { model.chooseReduceMotion(it) }
                Toggle(R.string.show_hidden, model.showHidden) { model.chooseShowHidden(it) }
                // Deliberately found only here, and only once a vault exists.
                if (VaultStore(context).exists && model.vault.job == null) Text(
                    "Reset vault",
                    Modifier.fillMaxWidth().clickable { onClose(); model.vaultPage = VaultPage.RESET }.padding(vertical = 12.dp),
                )
            }
        }
        }
        Line(Glyphs.Info, R.string.about) { about = true }
        Line(Glyphs.Document, R.string.open_source, null) { licences = true }
        Dock(named = false, items = ThemeMode.entries.map { mode ->
            val (icon, label) = when (mode) {
                ThemeMode.LIGHT -> Glyphs.Sun to R.string.theme_light
                ThemeMode.DARK -> Glyphs.Moon to R.string.theme_dark
                ThemeMode.BLACK -> Glyphs.Amoled to R.string.theme_black
            }
            DockItem(icon, label, model.themeMode == mode) { model.chooseTheme(mode) }
        })
    }
    if (appLock) AppLockScreen(model) { appLock = false }
    if (about) com.aveonix.app.ui.screens.About { about = false }
}

@Composable
private fun Item(icon: ImageVector, label: Int, detail: String?, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.padding(start = 20.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.titleMedium)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Toggle(label: Int, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = change).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
private fun Line(icon: ImageVector, label: Int, trailing: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Text(stringResource(label), Modifier.weight(1f).padding(start = 16.dp), style = MaterialTheme.typography.titleSmall, maxLines = 1)
        trailing?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
