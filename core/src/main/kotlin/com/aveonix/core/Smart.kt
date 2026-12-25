package com.aveonix.core

import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipFile

/** Judgement calls used by the clean-up tools. */
object Smart {
    private val copyMark = Regex("(\\(\\d+\\)|[ _-]copy( ?\\d+)?)$", RegexOption.IGNORE_CASE)

    /** Lower is a better file to keep: a camera or library folder, and a name without copy marks. */
    fun keepScore(path: String): Int {
        val file = File(path)
        var score = 0
        if (copyMark.containsMatchIn(file.nameWithoutExtension)) score += 4
        if ("/Download/" in path) score += 2
        if ("/WhatsApp" in path || "/Telegram/" in path) score += 2
        if ("/DCIM/" in path || "/Pictures/" in path || "/Music/" in path) score -= 1
        return score
    }

    /**
     * True only when every file inside the zip already sits, with the same size and content,
     * in [folder] or beside it. A file changed after unpacking keeps the zip.
     */
    fun extracted(zip: File, folder: File): Boolean = runCatching {
        ZipFile(zip).use { archive ->
            val files = archive.entries().asSequence().filter { !it.isDirectory }.toList()
            files.isNotEmpty() && files.all { entry ->
                listOf(folder, folder.parentFile!!).any {
                    val out = File(it, entry.name)
                    out.isFile && out.length() == entry.size && entry.crc >= 0 && crc(out) == entry.crc
                }
            }
        }
    }.getOrDefault(false)

    private fun crc(file: File): Long {
        val sum = CRC32()
        val buffer = ByteArray(64 * 1024)
        file.inputStream().use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                sum.update(buffer, 0, read)
            }
        }
        return sum.value
    }
}
