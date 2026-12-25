package com.aveonix.core

import java.io.File
import java.util.UUID

/** [at] is when the countdown started; [size] is filled in by callers that show it. */
data class Trashed(val box: File, val item: File, val from: File, val at: Long = 0, val size: Long = 0)

/** Files the person hid. Same disguise as the bin, but nothing ever expires. */
object Hidden : Stash(".aveonix-hidden")

/** A hidden folder on each volume. Moving in and out is a rename, so it needs no free space. */
object Trash : Stash(".aveonix-trash") {
    private const val DAY = 86_400_000L

    const val MAX_DAYS = 90

    fun deadline(entry: Trashed, days: Int): Long = entry.at + days.coerceIn(1, MAX_DAYS) * DAY

    /** Whole days left, rounded up; zero once the time has passed. */
    fun daysLeft(entry: Trashed, days: Int, now: Long): Int =
        ((deadline(entry, days) - now + DAY - 1) / DAY).coerceAtLeast(0).toInt()

    fun expired(entry: Trashed, days: Int, now: Long): Boolean = now >= deadline(entry, days)

    /** Starts the countdown again. */
    fun stamp(box: File, now: Long = System.currentTimeMillis()): Boolean =
        runCatching { File(box, "at").writeText(now.toString()) }.isSuccess
}

/** Disguised storage on each volume. */
open class Stash(private val dir: String) {
    fun put(source: File, volume: File): Trashed? {
        if (!source.exists()) return null
        val box = File(File(volume, dir), UUID.randomUUID().toString())
        val item = File(File(box, "item"), source.name)
        val ready = runCatching {
            item.parentFile!!.mkdirs() && File(box, "from").apply { writeText(source.path) }.exists() && Trash.stamp(box)
        }.getOrDefault(false)
        if (ready && source.renameTo(item)) {
            runCatching { File(volume, "$dir/.nomedia").createNewFile() }
            Cloak.hide(box)
            val kept = File(box, "item").listFiles()?.firstOrNull() ?: item
            return Trashed(box, kept, source, System.currentTimeMillis())
        }
        box.deleteRecursively() // Only our own empty folders: the source never moved.
        return null
    }

    fun list(volume: File): List<Trashed> = File(volume, dir).listFiles().orEmpty()
        .mapNotNull { box ->
            val item = File(box, "item").listFiles()?.firstOrNull() ?: return@mapNotNull null
            val from = runCatching { File(box, "from").readText() }.getOrNull() ?: return@mapNotNull null
            // Older items have no time saved. Their countdown starts now, so none vanishes unannounced.
            val at = runCatching { File(box, "at").readText().toLong() }.getOrNull()
                ?: System.currentTimeMillis().also { Trash.stamp(box, it) }
            Trashed(box, item, File(from), at)
        }
        .sortedByDescending { it.at }

    /** Never overwrites. Returns where the item landed. */
    fun restore(entry: Trashed): File? {
        val parent = entry.from.parentFile ?: return null
        if (!parent.isDirectory && !parent.mkdirs()) return null
        if (!Cloak.reveal(entry.box)) return null
        val item = File(entry.box, "item").listFiles()?.firstOrNull() ?: return null
        val target = FileNames.free(parent, entry.from.name, item.isDirectory)
        if (!item.renameTo(target)) return null
        entry.box.deleteRecursively()
        return target
    }
}
