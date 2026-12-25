package com.aveonix.app.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.data.StorageVolumes
import com.aveonix.app.data.Volume
import com.aveonix.app.ui.icons.Glyphs
import kotlinx.coroutines.delay

private var notice by mutableStateOf<String?>(null)
private fun title(volume: Volume) = if (volume.usb) "OTG drive" else "Memory card"
private fun icon(volume: Volume) = if (volume.usb) Glyphs.Usb else Glyphs.SdCard

/** Reads storage again when a drive or card comes or goes. */
@Composable
fun WatchStorage(model: AveonixViewModel) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) = model.refresh()
        }
        val filter = IntentFilter().apply {
            listOf(Intent.ACTION_MEDIA_MOUNTED, Intent.ACTION_MEDIA_UNMOUNTED, Intent.ACTION_MEDIA_REMOVED, Intent.ACTION_MEDIA_BAD_REMOVAL, Intent.ACTION_MEDIA_EJECT).forEach(::addAction)
            addDataScheme("file")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    var before by remember { mutableStateOf(emptyList<Volume>()) }
    val now = model.volumes.filter { it.removable }
    LaunchedEffect(now.map { it.path }) {
        val added = now.filter { n -> before.none { it.path == n.path } }
        val gone = before.filter { b -> now.none { it.path == b.path } }
        before = now
        notice = gone.firstOrNull()?.let { "${title(it)} disconnected" } ?: added.firstOrNull()?.let { "Connected to ${title(it)}" }
    }
    LaunchedEffect(notice) { if (notice != null) { delay(6000); notice = null } }
}

/** One full-width row on Home for each drive or card that is connected. */
@Composable
internal fun DeviceCards(model: AveonixViewModel) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val devices = model.volumes.filter { it.removable }
    devices.forEach { volume ->
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(colors.surfaceContainerLow).clickable { model.browse(volume.path) }.padding(horizontal = 18.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                Icon(icon(volume), null, tint = colors.primary)
                Column(Modifier.weight(1f)) {
                    Text(title(volume), style = MaterialTheme.typography.titleSmall)
                    Text(
                        notice ?: "${Formatter.formatFileSize(context, volume.free)} free of ${Formatter.formatFileSize(context, volume.total)}",
                        style = MaterialTheme.typography.bodySmall, color = if (notice != null) colors.primary else colors.onSurfaceVariant,
                    )
                }
                Icon(Glyphs.Chevron, null)
            }
            LinearProgressIndicator({ volume.usedFraction }, Modifier.fillMaxWidth().padding(top = 6.dp).height(3.dp))
        }
    }
    if (devices.isEmpty()) notice?.let { Text(it, color = colors.primary, style = MaterialTheme.typography.labelMedium) }
}

/** Marks a file in a list that lives on a drive or card. */
@Composable
internal fun DeviceTag(path: String) {
    val volume = StorageVolumes.known.firstOrNull { it.removable && path.startsWith(it.path + "/") } ?: return
    Row(Modifier.padding(horizontal = 2.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        Icon(icon(volume), title(volume), Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
        Text(if (volume.usb) "OTG" else "Card", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}
