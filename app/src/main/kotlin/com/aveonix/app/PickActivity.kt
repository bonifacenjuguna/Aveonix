package com.aveonix.app

import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.FileProvider
import com.aveonix.app.ui.screens.FilePicker
import com.aveonix.app.ui.theme.AveonixTheme
import java.io.File

class PickActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Never a way around the app lock.
        if (!Environment.isExternalStorageManager() || AppLock(this).enabled) {
            Toast.makeText(this, R.string.pick_blocked, Toast.LENGTH_LONG).show()
            return finish()
        }
        val wanted = intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)?.toList() ?: listOf(intent.type ?: "*/*")
        fun fits(f: File): Boolean {
            val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "application/octet-stream"
            return wanted.any { it == "*/*" || it == type || (it.endsWith("/*") && type.startsWith(it.dropLast(1))) }
        }
        val many = intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false)
        setContent {
            AveonixTheme(true, true) {
                FilePicker(getString(R.string.pick_title), many, ::fits, ::finish) { files ->
                    val uris = files.map { FileProvider.getUriForFile(this, "$packageName.files", it) }
                    val result = Intent().addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    result.clipData = ClipData.newRawUri("", uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
                    if (!many) result.data = uris.first()
                    setResult(RESULT_OK, result)
                    finish()
                }
            }
        }
    }
}
