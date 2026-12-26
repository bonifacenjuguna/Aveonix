package com.aveonix.app.ui.screens

import androidx.compose.runtime.mutableStateOf
import com.aveonix.app.data.AppStats
import com.aveonix.app.data.StorageAccess
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import android.provider.Settings
import android.net.Uri
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import com.aveonix.app.R
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aveonix.app.ui.icons.Glyphs

@Composable
internal fun About(close: () -> Unit) {
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
    Dialog(close, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            val colors = MaterialTheme.colorScheme
            Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())) {
                com.aveonix.app.ui.WordButton(close, Glyphs.Back, "Back")
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painterResource(R.drawable.ic_launcher_foreground), null,
                        Modifier.size(96.dp).clip(RoundedCornerShape(26.dp)).background(Color.White).graphicsLayer { scaleX = 1.3f; scaleY = 1.3f },
                    )
                    Text("Aveonix", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.headlineMedium)
                    Text("Version $version", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    Text("Your files stay yours.", Modifier.padding(top = 4.dp, bottom = 28.dp), style = MaterialTheme.typography.bodyLarge)
                }
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Text("Privacy", style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
                    listOf(
                        Triple(Glyphs.Smartphone, "Stays on your phone", "Aveonix does its work on this device."),
                        Triple(Glyphs.WifiOff, "No internet", "The app has no internet permission, so it does not send your files anywhere."),
                        Triple(Glyphs.Ban, "No tracking, no ads", "There are no analytics and no advertising."),
                        Triple(Glyphs.ShieldCheck, "Permissions kept in check", "The project build fails if a new permission is added without being approved."),
                    ).forEachIndexed { i, (icon, heading, body) ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 56.dp), color = colors.outlineVariant)
                        Row(Modifier.padding(vertical = 14.dp)) {
                            Box(Modifier.size(40.dp).background(colors.onSurface.copy(alpha = 0.08f), CircleShape), Alignment.Center) {
                                Icon(icon, null, Modifier.size(20.dp))
                            }
                            Column(Modifier.padding(start = 16.dp)) {
                                Text(heading, style = MaterialTheme.typography.titleSmall)
                                Text(body, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
                PolicyLink()
                // After Privacy, so it is read before anything is allowed or revoked.
                AccessSwitches()
            }
        }
    }
}

/**
 * What Aveonix has been allowed, each a tap from the system switch that takes it back.
 * Android does not let an app flip these itself.
 */
@Composable
private fun AccessSwitches() {
    val context = LocalContext.current
    var seen by remember { mutableIntStateOf(0) }
    // Read again on return from Settings.
    LifecycleResumeEffect(Unit) {
        seen++
        onPauseOrDispose { }
    }
    val files = remember(seen) { StorageAccess.isGranted(context) }
    val usage = remember(seen) { AppStats.allowed(context) }
    val installs = remember(seen) { context.packageManager.canRequestPackageInstalls() }
    fun open(action: String) {
        runCatching { context.startActivity(Intent(action, Uri.fromParts("package", context.packageName, null))) }
    }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp)) {
        Text("Your access", style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
        listOf(
            Triple("Files", files) {
                if (StorageAccess.usesSettingsScreen) StorageAccess.openAllFilesSettings(context)
                else StorageAccess.openAppDetails(context)
            },
            Triple("App sizes", usage) { AppStats.openSettings(context) },
            Triple("Installing apps", installs) { open(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES) },
        ).forEach { (name, on, change) ->
            Row(Modifier.fillMaxWidth().clickable(onClick = change).padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                // A lit dot for allowed, a hollow one for not.
                Box(
                    Modifier.size(12.dp).then(
                        if (on) Modifier.background(Color(0xFF22C55E), CircleShape)
                        else Modifier.border(1.5.dp, colors.outline, CircleShape),
                    ),
                )
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(name, style = MaterialTheme.typography.titleSmall)
                    Text(if (on) "Allowed" else "Not allowed", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Text(if (on) "Revoke" else "Allow", color = colors.primary, fontWeight = FontWeight.Bold)
            }
        }
        Text("These open Android’s settings. Android may restart Aveonix after a change.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

/** Opens the full policy, kept inside the app because Aveonix has no internet. */
@Composable
private fun PolicyLink() {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val ink = MaterialTheme.colorScheme.onBackground
    Text(
        "Read the privacy policy",
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).clip(CircleShape)
            .background(ink).clickable { open = true }.padding(vertical = 14.dp),
        color = MaterialTheme.colorScheme.background, style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
    if (open) Dialog({ open = false }, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            val lines = remember { context.assets.open("privacy.txt").bufferedReader().use { it.readLines() } }
            Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())) {
                com.aveonix.app.ui.WordButton({ open = false }, Glyphs.Back, "Back")
                Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
                    Text("Privacy policy", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.headlineSmall)
                    lines.forEach {
                        if (it.startsWith("## ")) Text(it.drop(3), Modifier.padding(top = 14.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
                        else if (it.isNotEmpty()) Text(it, Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
