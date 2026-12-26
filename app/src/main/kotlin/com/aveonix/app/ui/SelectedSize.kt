package com.aveonix.app.ui

import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** How much is ticked, folders measured off the main thread. */
@Composable
fun selectedSize(paths: Set<String>): String {
    val context = LocalContext.current
    val bytes by produceState<Long?>(null, paths) {
        value = null
        value = withContext(Dispatchers.IO) {
            paths.sumOf { path -> File(path).walkTopDown().onEach { ensureActive() }.filter { it.isFile }.sumOf { it.length() } }
        }
    }
    return bytes?.let { Formatter.formatFileSize(context, it) } ?: "…"
}
