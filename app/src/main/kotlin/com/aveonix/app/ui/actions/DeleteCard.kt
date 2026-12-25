package com.aveonix.app.ui.actions

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.aveonix.core.FileKind
import com.aveonix.core.FileKinds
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(48.dp).background(colors.errorContainer, CircleShape), Alignment.Center) {
            Icon(Glyphs.Trash, null, Modifier.size(22.dp), tint = colors.onErrorContainer)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                bytes?.let { Formatter.formatFileSize(context, it) } ?: "…",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            )
        }
    }
    Column(
        Modifier.fillMaxWidth().background(colors.surfaceContainerLow, RoundedCornerShape(18.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        paths.take(3).forEach { path ->
            val file = File(path)
            Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Glyphs.of(if (file.isDirectory) FileKind.FOLDER else FileKinds.of(file.name)), null, Modifier.size(20.dp))
                Text(file.name, Modifier.padding(start = 12.dp), maxLines = 1, overflow = TextOverflow.MiddleEllipsis, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (paths.size > 3) Text(
            stringResource(R.string.and_more, paths.size - 3),
            Modifier.padding(start = 32.dp, bottom = 6.dp), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
        )
    }
    Text(note, style = MaterialTheme.typography.bodySmall, color = if (warning) colors.onSurface else colors.onSurfaceVariant)
}
