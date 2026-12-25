package com.aveonix.core

import java.io.File

/**
 * Remembers which folders had a file operation running. If Android kills the app half way,
 * the next start knows where to look, without searching the whole phone.
 */
class OpJournal(private val file: File) {
    fun begin(folder: String) = synchronized(running) {
        running += folder
        write(read() + folder)
    }

    fun end(folder: String) = synchronized(running) {
        running -= folder // One entry only: another job may be using the same folder.
        if (folder !in running) write(read() - folder)
    }

    /** Folders left over from an earlier run; one still being worked on is not listed. */
    fun interrupted(): List<String> = synchronized(running) { (read() - running.toSet()).toList() }

    fun forget(folder: String) = synchronized(running) { write(read() - folder) }

    private fun read(): Set<String> =
        runCatching { file.readLines().filter { it.isNotBlank() }.toSet() }.getOrDefault(emptySet())

    private fun write(folders: Set<String>) {
        runCatching { file.writeText(folders.joinToString("\n")) }
    }

    private companion object {
        /** Shared, because a copy can outlive the screen that started it. */
        val running = mutableListOf<String>()
    }
}

/** A new file appears only once it is complete, so a crash never leaves a broken one. */
object SafeSave {
    fun publish(folder: File, name: String, journal: OpJournal, write: (File) -> Boolean): File? {
        journal.begin(folder.path)
        val part = FileNames.free(folder, FileOps.PART, isFolder = false)
        try {
            if (!write(part) || part.length() == 0L) return null
            java.io.RandomAccessFile(part, "rw").use { it.fd.sync() }
            val target = FileNames.free(folder, name, isFolder = false)
            return target.takeIf { part.renameTo(it) }
        } finally {
            part.delete()
            journal.end(folder.path)
        }
    }
}

object Recovery {
    fun leftovers(folder: File): List<File> = folder.listFiles()
        ?.filter { it.name.startsWith(FileOps.PART) || it.name.startsWith(FileOps.RENAME) }.orEmpty()

    /**
     * A half copy is removed, because its source was never touched. A half rename is the only
     * copy there is, so it is given a visible name and never deleted.
     */
    fun repair(leftover: File): Boolean {
        val parent = leftover.parentFile ?: return false
        return if (leftover.name.startsWith(FileOps.PART)) leftover.deleteRecursively()
        else leftover.renameTo(FileNames.free(parent, "Recovered item", leftover.isDirectory))
    }
}

/** Notices a player that says it is playing while the picture no longer moves. */
class StallWatch(private val limit: Long = 6_000) {
    private var at = -1
    private var since = 0L

    fun stalled(position: Int, playing: Boolean, now: Long): Boolean {
        if (!playing || position != at) {
            at = position
            since = now
            return false
        }
        if (now - since < limit) return false
        since = now
        return true
    }
}
