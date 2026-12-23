package com.aveonix.app.data

import android.content.Context
import android.os.Environment
import android.os.StatFs
import java.io.File

data class Volume(val path: String, val removable: Boolean, val total: Long, val free: Long) {
    val usedFraction: Float
        get() = if (total <= 0) 0f else ((total - free).toFloat() / total).coerceIn(0f, 1f)
}

/** Internal storage and memory cards. USB drives are roadmap 0.6. */
object StorageVolumes {
    fun list(context: Context): List<Volume> {
        val internal = Environment.getExternalStorageDirectory()
        val cards = context.getExternalFilesDirs(null)
            .filterNotNull()
            .filter { Environment.isExternalStorageRemovable(it) }
            // ".../<card>/Android/data/<package>/files" back to "<card>".
            .map { File(it.absolutePath.substringBefore("/Android/data/")) }
        return listOfNotNull(volume(internal, false)) + cards.mapNotNull { volume(it, true) }
    }

    private fun volume(root: File, removable: Boolean): Volume? = try {
        val stats = StatFs(root.absolutePath)
        Volume(root.absolutePath, removable, stats.totalBytes, stats.availableBytes)
    } catch (_: IllegalArgumentException) {
        null // Ejected between listing and reading.
    }
}
