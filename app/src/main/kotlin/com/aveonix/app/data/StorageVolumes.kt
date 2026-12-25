package com.aveonix.app.data

import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import android.os.Environment
import android.os.StatFs
import java.io.File

data class Volume(val path: String, val removable: Boolean, val total: Long, val free: Long, val usb: Boolean = false) {
    val usedFraction: Float
        get() = if (total <= 0) 0f else ((total - free).toFloat() / total).coerceIn(0f, 1f)
}

/** Internal storage, memory cards and USB (OTG) drives. */
object StorageVolumes {
    /** The last list read, so that file rows can tell where a file lives. */
    var known: List<Volume> = emptyList()
        private set

    fun list(context: Context): List<Volume> {
        val internal = Environment.getExternalStorageDirectory()
        val manager = context.getSystemService(StorageManager::class.java)
        val removable = manager.storageVolumes
            .filter { it.isRemovable && it.state.startsWith(Environment.MEDIA_MOUNTED) }
            .mapNotNull { found ->
                val root = if (Build.VERSION.SDK_INT >= 30) found.directory
                else runCatching { File(found.javaClass.getMethod("getPath").invoke(found) as String) }.getOrNull()
                // Android has no public "is USB" flag, so the description is the clue.
                val name = found.getDescription(context).lowercase()
                root?.let { volume(it, true, "usb" in name || "otg" in name) }
            }
        return (listOfNotNull(volume(internal, false)) + removable).also { known = it }
    }

    private fun volume(root: File, removable: Boolean, usb: Boolean = false): Volume? = try {
        val stats = StatFs(root.absolutePath)
        Volume(root.absolutePath, removable, stats.totalBytes, stats.availableBytes, usb)
    } catch (_: IllegalArgumentException) {
        null // Ejected between listing and reading.
    }
}
