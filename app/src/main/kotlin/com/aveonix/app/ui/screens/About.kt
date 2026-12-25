package com.aveonix.app.ui.screens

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
            Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())) {
                IconButton(close) { Icon(Glyphs.Back, "Back") }
                Column(Modifier.padding(horizontal = 20.dp), Arrangement.spacedBy(8.dp)) {
                    Text("About and privacy", style = MaterialTheme.typography.headlineSmall)
                    Text("Aveonix $version", color = MaterialTheme.colorScheme.primary)
                    listOf(
                        "Stays on your phone" to "Aveonix does its work on this device.",
                        "No internet" to "The app has no internet permission, so it does not send your files anywhere.",
                        "No tracking, no ads" to "There are no analytics and no advertising.",
                        "Permissions kept in check" to "The project build fails if a new permission is added without being approved.",
                    ).forEach { (heading, body) ->
                        Text(heading, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
                        Text(body, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
