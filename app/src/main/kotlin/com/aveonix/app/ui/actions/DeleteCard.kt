package com.aveonix.app.ui.actions

import androidx.compose.ui.text.style.TextAlign
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aveonix.app.R
import com.aveonix.app.ui.icons.Glyphs
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** The body of every "are you sure": what goes, how big it is, and what happens to it. */
@Composable
fun DeleteSummary(title: String, paths: List<String>, note: String, warning: Boolean) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    // Folders are measured off the main thread.
    val bytes by produceState<Long?>(null, paths) {
        value = withContext(Dispatchers.IO) {
            paths.sumOf { path -> File(path).walkTopDown().onEach { ensureActive() }.filter { it.isFile }.sumOf { it.length() } }
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(52.dp).background(colors.error.copy(alpha = 0.18f), CircleShape), Alignment.Center) {
            Box(Modifier.size(38.dp).background(colors.errorContainer, CircleShape), Alignment.Center) {
                Icon(Glyphs.Trash, null, Modifier.size(20.dp), tint = colors.onErrorContainer)
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        // One line says what goes; the size sits with it.
        val first = File(paths.firstOrNull().orEmpty()).name
        val rest = if (paths.size > 1) " " + stringResource(R.string.and_more, paths.size - 1) else ""
        Row(
            Modifier.background(colors.onSurface.copy(alpha = 0.07f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(first, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.labelMedium)
            Text(
                rest + "  " + (bytes?.let { Formatter.formatFileSize(context, it) } ?: "…"),
                maxLines = 1, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
            )
        }
        Text(note, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = if (warning) colors.onSurface else colors.onSurfaceVariant)
    }
}
