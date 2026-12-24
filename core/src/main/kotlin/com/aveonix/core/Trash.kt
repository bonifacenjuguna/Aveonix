package com.aveonix.core

import java.io.File
import java.util.UUID

data class Trashed(val box: File, val item: File, val from: File)

/** A hidden folder on each volume. Moving in and out is a rename, so it needs no free space. */
object Trash {
    private const val DIR = ".aveonix-trash"

    fun put(source: File, volume: File): Trashed? {
        if (!source.exists()) return null
        val box = File(File(volume, DIR), UUID.randomUUID().toString())
        val item = File(File(box, "item"), source.name)
        val ready = runCatching {
            item.parentFile!!.mkdirs() && File(box, "from").apply { writeText(source.path) }.exists()
        }.getOrDefault(false)
        if (ready && source.renameTo(item)) return Trashed(box, item, source)
        box.deleteRecursively() // Only our own empty folders: the source never moved.
        return null
    }

    fun list(volume: File): List<Trashed> = File(volume, DIR).listFiles().orEmpty()
        .mapNotNull { box ->
            val item = File(box, "item").listFiles()?.firstOrNull() ?: return@mapNotNull null
            val from = runCatching { File(box, "from").readText() }.getOrNull() ?: return@mapNotNull null
            Trashed(box, item, File(from))
        }
        .sortedByDescending { it.box.lastModified() }

    /** Never overwrites. Returns where the item landed. */
    fun restore(entry: Trashed): File? {
        val parent = entry.from.parentFile ?: return null
        if (!parent.isDirectory && !parent.mkdirs()) return null
        val target = FileNames.free(parent, entry.from.name, entry.item.isDirectory)
        if (!entry.item.renameTo(target)) return null
        entry.box.deleteRecursively()
        return target
    }
}
