package com.aveonix.app.data

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.aveonix.core.FileKinds
import java.io.File

/** Android passes the list between apps in one small parcel, so very long lists are refused. */
private const val MOST_AT_ONCE = 200

fun shareFiles(context: Context, paths: List<String>): Boolean {
    if (paths.isEmpty() || paths.size > MOST_AT_ONCE || paths.any { !File(it).isFile }) return false
    return try {
        val uris = ArrayList(
            paths.map { FileProvider.getUriForFile(context, "${context.packageName}.files", File(it)) },
        )
        val send = if (uris.size == 1) {
            val extension = FileKinds.extensionOf(File(paths.single()).name)
            Intent(Intent.ACTION_SEND)
                .setType(MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "*/*")
                .putExtra(Intent.EXTRA_STREAM, uris.first() as Uri)
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE)
                .setType("*/*")
                .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        // The read grant follows the clip data, so every file must be listed in it.
        send.clipData = ClipData.newRawUri(null, uris.first()).apply {
            uris.drop(1).forEach { addItem(ClipData.Item(it)) }
        }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(
            Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}
