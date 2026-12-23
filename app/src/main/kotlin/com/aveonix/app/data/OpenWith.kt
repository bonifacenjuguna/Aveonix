package com.aveonix.app.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.aveonix.core.FileEntry
import java.io.File

/** Hands a file to another app until Aveonix has its own previews. */
fun openWithAnotherApp(context: Context, entry: FileEntry): Boolean = try {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(entry.path))
    val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(entry.extension) ?: "*/*"
    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, type)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )
    true
} catch (_: ActivityNotFoundException) {
    false
} catch (_: IllegalArgumentException) {
    false // Outside the folders the provider may share.
}
