package com.aveonix.core

import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

data class ZipItem(val name: String, val size: Long, val isFolder: Boolean)

object Zips {
    fun list(zip: File): List<ZipItem> = ZipFile(zip).use { file ->
        file.entries().asSequence().map { ZipItem(it.name, it.size.coerceAtLeast(0L), it.isDirectory) }.toList()
    }

    /**
     * Unpacks into a new folder beside the archive and never overwrites. A failed or
     * cancelled run removes that folder, so no half-written files remain.
     */
    fun extract(zip: File, cancelled: () -> Boolean, progress: (Float) -> Unit): List<File> {
        val parent = zip.absoluteFile.parentFile ?: throw IOException("No parent folder")
        ZipFile(zip).use { file ->
            val entries = file.entries().asSequence().toList()
            val total = entries.sumOf { it.size.coerceAtLeast(0L) }.coerceAtLeast(1L)
            if (total > parent.usableSpace) throw IOException("Not enough space")
            val target = FileNames.free(parent, zip.name.substringBeforeLast('.').ifEmpty { "Extracted" }, true)
            if (!target.mkdirs()) throw IOException("Cannot create folder")
            val root = target.canonicalPath + File.separator
            val made = mutableListOf<File>()
            var written = 0L
            var finished = false
            try {
                val buffer = ByteArray(64 * 1024)
                for (entry in entries) {
                    if (cancelled()) return emptyList()
                    val out = File(target, entry.name)
                    // A crafted name such as "../x" must not escape the new folder.
                    if (!(out.canonicalPath + File.separator).startsWith(root)) throw IOException("Unsafe entry")
                    if (entry.isDirectory) {
                        out.mkdirs()
                        continue
                    }
                    out.parentFile?.mkdirs()
                    file.getInputStream(entry).use { input ->
                        out.outputStream().use { output ->
                            while (true) {
                                if (cancelled()) return emptyList()
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                written += read
                                progress((written.toFloat() / total).coerceAtMost(1f))
                            }
                        }
                    }
                    made += out
                }
                finished = true
                return made
            } finally {
                if (!finished) target.deleteRecursively()
            }
        }
    }
}
