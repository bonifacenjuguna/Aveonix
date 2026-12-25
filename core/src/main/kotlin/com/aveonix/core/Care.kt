package com.aveonix.core

import java.io.File
import java.security.MessageDigest

/** A file or empty folder that can be offered for removal. */
data class Candidate(val path: String, val size: Long, val modified: Long)

/** Identical files; [original] stays, [copies] may go. */
data class DuplicateGroup(val original: Candidate, val copies: List<Candidate>)

enum class Junk {
    TEMPORARY, EMPTY_FOLDERS, EMPTY_FILES, APK, ARCHIVES, SENT_MEDIA, VOICE_NOTES, RECORDINGS, OLD_SCREENSHOTS, OLD_DOWNLOADS, LARGE,
}

/** Finds duplicates and clutter. It only reads; removal goes through the normal delete. */
object Care {
    const val LARGE_BYTES = 100L * 1024 * 1024
    private const val DAY = 24L * 60 * 60 * 1000
    private val temporary = setOf("tmp", "temp", "log", "part", "crdownload", "partial", "download")
    private val project = listOf("build.gradle", "build.gradle.kts", "settings.gradle.kts", "package.json", "pubspec.yaml", "Cargo.toml", ".git")

    private fun walk(root: File, cancelled: () -> Boolean) = root.walkTopDown()
        .onEnter { !cancelled() && (it == root || (!it.name.startsWith('.') && !(it.name in setOf("data", "obb") && it.parentFile == File(root, "Android")))) }

    private fun candidate(file: File, size: Long = file.length()) = Candidate(file.path, size, file.lastModified())

    /** Same size, then same start, then same content. Largest waste first. */
    fun duplicates(roots: List<File>, cancelled: () -> Boolean = { false }): List<DuplicateGroup> =
        roots.asSequence()
            // Files that repeat inside a code project are meant to be there.
            .flatMap { root -> walk(root, cancelled).onEnter { dir -> !cancelled() && (dir == root || project.none { File(dir, it).exists() } && !dir.name.startsWith('.') && !(dir.name in setOf("data", "obb") && dir.parentFile == File(root, "Android"))) } }
            .filter { it.isFile && !it.name.startsWith('.') && it.length() > 0 }
            // One file reached by two routes must never count as its own copy.
            .distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.path) }
            .groupBy { it.length() }.values.filter { it.size > 1 }
            .flatMap { same(it, 64L * 1024, cancelled, sampled = true) }
            .flatMap { same(it, Long.MAX_VALUE, cancelled) }
            .map { files ->
                // Keep the best placed and named file, then the oldest.
                val sorted = files.map { candidate(it) }
                    .sortedWith(compareBy<Candidate>({ Smart.keepScore(it.path) }, { it.modified }, { File(it.path).name.length }, { it.path }))
                DuplicateGroup(sorted.first(), sorted.drop(1))
            }
            .sortedByDescending { it.original.size * it.copies.size }

    private fun same(files: List<File>, limit: Long, cancelled: () -> Boolean, sampled: Boolean = false) =
        files.mapNotNull { file -> (if (sampled) sample(file, limit.toInt()) else hash(file, limit, cancelled))?.let { it to file } }
            .groupBy({ it.first }, { it.second }).values.filter { it.size > 1 }

    /** Start, middle and end: videos often open identically, so the start alone says little. */
    private fun sample(file: File, size: Int): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        java.io.RandomAccessFile(file, "r").use { input ->
            val length = input.length()
            val buffer = ByteArray(size)
            for (from in listOf(0L, length / 2, length - size)) {
                input.seek(from.coerceAtLeast(0))
                val read = input.read(buffer)
                if (read > 0) digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    /** Null when unreadable or cancelled, so such a file is never called a duplicate. */
    private fun hash(file: File, limit: Long, cancelled: () -> Boolean): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var left = limit
        file.inputStream().use { input ->
            while (left > 0) {
                if (cancelled()) return null
                val read = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                if (read < 0) break
                digest.update(buffer, 0, read)
                left -= read
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    /** Each item appears under one heading only. */
    fun junk(roots: List<File>, now: Long, cancelled: () -> Boolean = { false }): Map<Junk, List<Candidate>> {
        val found = Junk.entries.associateWith { mutableListOf<Candidate>() }
        for (root in roots) for (file in walk(root, cancelled)) {
            if (file.isDirectory) {
                // Top-level folders such as Download or Music stay, even when empty.
                if (file != root && file.parentFile != root && file.list()?.isEmpty() == true) {
                    found.getValue(Junk.EMPTY_FOLDERS) += candidate(file, 0)
                }
                continue
            }
            if (file.name.startsWith('.')) continue
            val age = now - file.lastModified()
            val path = file.invariantSeparatorsPath
            val extension = FileKinds.extensionOf(file.name)
            val kind = when {
                // A recent partial file may still be downloading.
                extension in temporary && age > DAY -> Junk.TEMPORARY
                file.length() == 0L && age > DAY -> Junk.EMPTY_FILES
                FileKinds.of(file.name) == FileKind.APP -> Junk.APK
                extension == "zip" && Smart.extracted(file, File(file.parentFile, file.nameWithoutExtension)) -> Junk.ARCHIVES
                "/WhatsApp" in path && "/Sent/" in path -> Junk.SENT_MEDIA
                age > 90 * DAY && "/WhatsApp Voice Notes/" in path -> Junk.VOICE_NOTES
                age > 90 * DAY && ("/Screen recordings/" in path || "/ScreenRecorder/" in path) -> Junk.RECORDINGS
                age > 90 * DAY && "/Screenshots/" in path -> Junk.OLD_SCREENSHOTS
                age > 90 * DAY && "/Download/" in path -> Junk.OLD_DOWNLOADS
                file.length() >= LARGE_BYTES -> Junk.LARGE
                else -> continue
            }
            found.getValue(kind) += candidate(file)
        }
        return found.filterValues { it.isNotEmpty() }.mapValues { e -> e.value.sortedByDescending { it.size } }
    }
}
