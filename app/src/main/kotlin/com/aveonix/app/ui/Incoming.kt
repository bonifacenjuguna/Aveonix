package com.aveonix.app.ui

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.system.Os
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R
import com.aveonix.app.Tab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Opens a file another app sent to us. */
@Composable
fun Incoming(model: AveonixViewModel) {
    val context = LocalContext.current
    val uri = model.incoming
    LaunchedEffect(uri) {
        if (uri == null) return@LaunchedEffect
        val file = withContext(Dispatchers.IO) { runCatching { resolve(context, uri) }.getOrNull() }
        if (file == null) {
            model.show(R.string.no_app_for_file)
        } else {
            val entry = model.entry(file)
            model.select(Tab.HOME)
            model.collection = null
            model.openFile(entry)
        }
        model.incoming = null
    }
}

/** The real file on shared storage when there is one, otherwise a copy in our cache. */
private fun resolve(context: Context, uri: Uri): File? {
    fun shared(path: String?) = path?.let { File(it).canonicalFile }
        ?.takeIf { it.path.startsWith("/storage/") && it.isFile && it.canRead() }
    if (uri.scheme == "file") return shared(uri.path)
    if (uri.scheme != "content") return null
    context.contentResolver.openFileDescriptor(uri, "r")?.use { fd: ParcelFileDescriptor ->
        shared(runCatching { Os.readlink("/proc/self/fd/${fd.fd}") }.getOrNull())?.let { return it }
    }
    val given = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
    val name = File(given ?: uri.lastPathSegment ?: return null).name
    if (name.isBlank() || name == "." || name == "..") return null
    val folder = File(context.cacheDir, "incoming").apply {
        deleteRecursively()
        mkdirs()
    }
    val copy = File(folder, name)
    context.contentResolver.openInputStream(uri)?.use { input -> copy.outputStream().use { input.copyTo(it) } } ?: return null
    return copy
}
