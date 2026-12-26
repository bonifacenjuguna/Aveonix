package com.aveonix.app.ui.actions

import android.content.ClipData
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.aveonix.core.FileKind
import com.aveonix.core.FileKinds
import java.io.File
import android.media.MediaScannerConnection
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aveonix.app.AveonixViewModel
import com.aveonix.app.R

@Composable
fun SetAsDialog(model: AveonixViewModel) {
    val path = model.setAs ?: return
    val context = LocalContext.current
    val title = stringResource(R.string.set_as)
    // A picture goes to Android's own "Set as" list: contact photo, profile photo, wallpaper.
    if (FileKinds.of(File(path).name) == FileKind.IMAGE) {
        LaunchedEffect(path) {
            model.setAs = null
            val opened = runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))
                val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(FileKinds.extensionOf(File(path).name)) ?: "image/*"
                val attach = Intent(Intent.ACTION_ATTACH_DATA)
                    .addCategory(Intent.CATEGORY_DEFAULT)
                    .setDataAndType(uri, type)
                    .putExtra("mimeType", type)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                attach.clipData = ClipData.newRawUri(null, uri)
                context.startActivity(Intent.createChooser(attach, title))
            }.isSuccess
            if (!opened) model.show(R.string.problem_failed)
        }
        return
    }
    fun apply(type: Int) {
        model.setAs = null
        if (!Settings.System.canWrite(context)) {
            // Android asks for this once, on its own screen.
            model.show(R.string.set_as_allow)
            context.startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}")))
            return
        }
        val app = context.applicationContext
        MediaScannerConnection.scanFile(app, arrayOf(path), null) { _, uri ->
            val ok = uri != null && runCatching { RingtoneManager.setActualDefaultRingtoneUri(app, type, uri) }.isSuccess
            android.os.Handler(app.mainLooper).post { model.show(if (ok) R.string.set_as_done else R.string.problem_failed) }
        }
    }
    AlertDialog(
        onDismissRequest = { model.setAs = null },
        title = { Text(stringResource(R.string.set_as)) },
        text = {
            Column {
                listOf(R.string.ringtone to RingtoneManager.TYPE_RINGTONE, R.string.message_tone to RingtoneManager.TYPE_NOTIFICATION, R.string.alarm_tone to RingtoneManager.TYPE_ALARM)
                    .forEach { (label, type) -> TextButton({ apply(type) }) { Text(stringResource(label)) } }
            }
        },
        confirmButton = { TextButton({ model.setAs = null }) { Text(stringResource(R.string.close)) } },
    )
}
