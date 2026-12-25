package com.aveonix.core

import java.io.File
import java.io.IOException
import java.nio.file.Files

enum class OpProblem { BAD_NAME, NAME_TAKEN, MISSING, INTO_ITSELF, NO_SPACE, FAILED }

/** Outcome of an operation on one or many items. */
data class OpReport(
    /** Top-level items that fully succeeded. */
    val done: Int = 0,
    val failed: Int = 0,
    /** Items left alone because there was nothing to do. */
    val skipped: Int = 0,
    /** Items that got a number added so nothing was overwritten. */
    val renamed: Int = 0,
    val cancelled: Boolean = false,
    /** The first problem met, to explain to the user. */
    val problem: OpProblem? = null,
    /** File paths created or removed, so other apps can be told. */
    val touched: List<String> = emptyList(),
    /** Old and new path of each moved item, for undo. */
    val moved: List<Pair<String, String>> = emptyList(),
)

/**
 * Changes to the file system. Rules: nothing is ever overwritten, and a move
 * removes the source only after the destination is complete. Blocking calls.
 */
object FileOps {
    private const val BUFFER = 256 * 1024
    private const val TRIES = 3
    const val PART = ".aveonix-part"
    const val RENAME = ".aveonix-rename"

    fun createFolder(parent: File, name: String): OpReport {
        if (FileNames.problem(name) != null) return failure(OpProblem.BAD_NAME)
        val folder = File(parent, name)
        if (folder.exists()) return failure(OpProblem.NAME_TAKEN)
        return if (folder.mkdir()) OpReport(done = 1, touched = listOf(folder.path)) else failure(OpProblem.FAILED)
    }

    fun rename(source: File, newName: String): OpReport {
        if (FileNames.problem(newName) != null) return failure(OpProblem.BAD_NAME)
        if (!source.exists()) return failure(OpProblem.MISSING)
        if (newName == source.name) return OpReport(skipped = 1)
        val parent = source.parentFile ?: return failure(OpProblem.FAILED)
        val target = File(parent, newName)
        val before = filesUnder(source)
        val caseOnly = newName.equals(source.name, ignoreCase = true)
        // On a case-sensitive card a second file may really be called that.
        if (caseOnly && parent.list()?.contains(newName) == true) return failure(OpProblem.NAME_TAKEN)
        val moved = if (caseOnly) {
            // On shared storage "a" and "A" are one file, so step through a spare name.
            val spare = FileNames.free(parent, RENAME, isFolder = true)
            source.renameTo(spare) && renameOrRestore(spare, target, source)
        } else {
            if (target.exists()) return failure(OpProblem.NAME_TAKEN)
            source.renameTo(target)
        }
        return if (moved) OpReport(done = 1, touched = before + filesUnder(target)) else failure(OpProblem.FAILED)
    }

    /** Permanent. Links are removed, never followed. */
    fun delete(
        sources: List<File>,
        isCancelled: () -> Boolean = { false },
        onItem: (finished: Int, total: Int) -> Unit = { _, _ -> },
    ): OpReport {
        var done = 0
        var failed = 0
        val touched = mutableListOf<String>()
        for ((index, source) in sources.withIndex()) {
            if (isCancelled()) return OpReport(done, failed, cancelled = true, touched = touched)
            if (deleteTree(source, isCancelled, touched)) done++ else failed++
            onItem(index + 1, sources.size)
        }
        return OpReport(
            done = done,
            failed = failed,
            cancelled = isCancelled(),
            problem = if (failed > 0) OpProblem.FAILED else null,
            touched = touched,
        )
    }

    /** Copies or moves [sources] into [destination], keeping both when a name is taken. */
    fun transfer(
        sources: List<File>,
        destination: File,
        move: Boolean,
        isCancelled: () -> Boolean = { false },
        onProgress: (copied: Long, total: Long) -> Unit = { _, _ -> },
    ): OpReport {
        if (!destination.isDirectory) return failure(OpProblem.MISSING, sources.size)
        val total = sources.sumOf { sizeOf(it) }
        var copied = 0L
        var done = 0
        var failed = 0
        var skipped = 0
        var renamed = 0
        var problem: OpProblem? = null
        val touched = mutableListOf<String>()
        val moved = mutableListOf<Pair<String, String>>()

        fun report(cancelled: Boolean = false) =
            OpReport(done, failed, skipped, renamed, cancelled, problem, touched, moved)

        fun fail(reason: OpProblem) {
            failed++
            if (problem == null) problem = reason
        }

        for (source in sources) {
            if (isCancelled()) return report(cancelled = true)
            if (!source.exists()) {
                fail(OpProblem.MISSING)
                continue
            }
            if (isInside(destination, source)) {
                fail(OpProblem.INTO_ITSELF)
                continue
            }
            if (move && source.parentFile?.canonicalFile == destination.canonicalFile) {
                skipped++
                continue
            }
            val target = FileNames.free(destination, source.name, source.isDirectory)
            val newName = target.name != source.name
            val size = sizeOf(source)

            if (move) {
                val before = filesUnder(source)
                // Instant within one volume.
                if (source.renameTo(target)) {
                    touched += before
                    touched += filesUnder(target)
                    copied += size
                    done++
                    moved += source.path to target.path
                    if (newName) renamed++
                    onProgress(copied, total)
                    continue
                }
            }
            if (destination.usableSpace < size) {
                fail(OpProblem.NO_SPACE)
                continue
            }

            // Build under a hidden spare name, so a half copy is never mistaken for the file.
            val spare = FileNames.free(destination, PART, isFolder = true)
            var reason = OpProblem.FAILED
            val complete = try {
                copyTree(source, spare, isCancelled) { bytes ->
                    copied += bytes
                    onProgress(copied, total)
                }
                !target.exists() && spare.renameTo(target)
            } catch (_: CancelledCopy) {
                deleteTree(spare)
                return report(cancelled = true)
            } catch (_: IOException) {
                if (destination.usableSpace < BUFFER) reason = OpProblem.NO_SPACE
                false
            } catch (_: SecurityException) {
                false
            }
            if (!complete) {
                deleteTree(spare)
                fail(reason)
                continue
            }
            touched += filesUnder(target)
            if (newName) renamed++
            if (move && !deleteTree(source, removed = touched)) {
                fail(OpProblem.FAILED) // The copy is complete; part of the source remains.
            } else {
                done++
                if (move) moved += source.path to target.path
            }
        }
        return report()
    }

    private fun renameOrRestore(spare: File, target: File, original: File): Boolean {
        if (spare.renameTo(target)) return true
        spare.renameTo(original) // Put it back under its old name.
        return false
    }

    private class CancelledCopy : RuntimeException()

    private fun copyTree(source: File, target: File, isCancelled: () -> Boolean, onBytes: (Long) -> Unit) {
        if (isCancelled()) throw CancelledCopy()
        if (Files.isSymbolicLink(source.toPath())) throw IOException("Links are not copied")
        if (source.isDirectory) {
            if (!target.mkdir()) throw IOException("Cannot create ${target.name}")
            val children = source.listFiles() ?: throw IOException("Cannot read ${source.name}")
            children.forEach { copyTree(it, File(target, it.name), isCancelled, onBytes) }
        } else {
            copyFile(source, target, isCancelled, onBytes)
        }
        target.setLastModified(source.lastModified())
    }

    /**
     * Forces the bytes onto the storage and checks the size, because a move deletes the source
     * next. A passing fault, common on memory cards and USB drives, is tried again.
     */
    private fun copyFile(source: File, target: File, isCancelled: () -> Boolean, onBytes: (Long) -> Unit) {
        var attempt = 0
        while (true) {
            var written = 0L
            try {
                source.inputStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(BUFFER)
                        while (true) {
                            if (isCancelled()) throw CancelledCopy()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            written += read
                            onBytes(read.toLong())
                        }
                        output.fd.sync()
                    }
                }
                if (target.length() != written || source.length() != written) throw IOException("Incomplete copy")
                return
            } catch (error: IOException) {
                onBytes(-written) // Progress must not count the same bytes twice.
                target.delete()
                val room = target.parentFile?.usableSpace ?: 0L
                if (++attempt >= TRIES || !source.isFile || room < source.length()) throw error
                Thread.sleep(250L * attempt)
            }
        }
    }

    private fun deleteTree(
        file: File,
        isCancelled: () -> Boolean = { false },
        removed: MutableList<String>? = null,
    ): Boolean {
        if (isCancelled()) return false
        var clean = true
        if (file.isDirectory && !Files.isSymbolicLink(file.toPath())) {
            val children = file.listFiles() ?: return false
            children.forEach { if (!deleteTree(it, isCancelled, removed)) clean = false }
        }
        val wasFile = !file.isDirectory
        if (!clean || !file.delete()) return false
        if (wasFile) removed?.add(file.path)
        return true
    }

    private fun filesUnder(root: File): List<String> =
        root.walkTopDown()
            .onEnter { !Files.isSymbolicLink(it.toPath()) }
            .filter { it.isFile }
            .map { it.path }
            .toList()

    private fun sizeOf(root: File): Long =
        root.walkTopDown()
            .onEnter { !Files.isSymbolicLink(it.toPath()) }
            .filter { it.isFile }
            .sumOf { it.length() }

    private fun isInside(child: File, parent: File): Boolean {
        if (!parent.isDirectory) return false
        val childPath = child.canonicalPath
        val parentPath = parent.canonicalPath
        return childPath.equals(parentPath, ignoreCase = true) ||
            childPath.startsWith(parentPath + File.separator, ignoreCase = true)
    }

    private fun failure(problem: OpProblem, count: Int = 1) = OpReport(failed = count, problem = problem)
}
