package com.aveonix.core

import java.io.File
import java.io.RandomAccessFile
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.SecureRandom

/**
 * Disguises trashed files: random bytes over the start and end of each file, and numbers for names.
 * This stops other apps recognising them. It is NOT encryption: the middle is left as it was.
 * Every step is recorded before it is done, so an interrupted run can always be undone.
 */
internal object Cloak {
    private const val EDGE = 65_536
    private const val MASK = 0x5A

    fun hide(box: File) {
        val top = File(box, "item")
        val saved = File(box, "veil").apply { mkdirs() }
        val all = top.walkBottomUp().filter { it != top }.toList()
        val names = all.map { it.relativeTo(box).path }
        val written = runCatching {
            File(box, "map").writeText(names.indices.joinToString("\n") { i ->
                (if (all[i].isFile) "F" else "D") + "\t" + URLEncoder.encode(names[i], "UTF-8")
            })
        }.isSuccess
        if (!written) return
        all.forEachIndexed { i, file -> if (file.isFile) runCatching { veil(file, File(saved, "$i")) } }
        all.forEachIndexed { i, file -> file.renameTo(File(file.parentFile, "~av$i")) }
    }

    /** False when something could not be put back; the box must then be kept. */
    fun reveal(box: File): Boolean = runCatching {
        val map = File(box, "map")
        if (!map.exists()) return@runCatching true // Trashed by an older version.
        val lines = map.readLines()
        for (i in lines.indices.reversed()) {
            val (type, encoded) = lines[i].split('\t')
            val real = File(box, URLDecoder.decode(encoded, "UTF-8"))
            val hidden = File(real.parentFile, "~av$i")
            if (hidden.exists() && !hidden.renameTo(real)) return@runCatching false
            val backup = File(box, "veil/$i")
            if (type == "F" && backup.exists()) unveil(real, backup)
        }
        map.delete()
        true
    }.getOrDefault(false)

    private fun veil(file: File, backup: File) {
        val time = file.lastModified()
        RandomAccessFile(file, "rw").use { f ->
            val length = f.length()
            val head = ByteArray(minOf(length, EDGE.toLong()).toInt())
            val tail = ByteArray(minOf(length - head.size, EDGE.toLong()).toInt())
            f.readFully(head)
            f.seek(length - tail.size)
            f.readFully(tail)
            val part = File(backup.path + ".part")
            part.outputStream().use { out ->
                out.write(mask(head + tail))
                out.fd.sync()
            }
            check(part.renameTo(backup))
            val random = SecureRandom()
            f.seek(0)
            f.write(ByteArray(head.size).also(random::nextBytes))
            f.seek(length - tail.size)
            f.write(ByteArray(tail.size).also(random::nextBytes))
        }
        file.setLastModified(time)
    }

    private fun unveil(file: File, backup: File) {
        val time = file.lastModified()
        val bytes = mask(backup.readBytes())
        RandomAccessFile(file, "rw").use { f ->
            val head = minOf(bytes.size, EDGE)
            f.write(bytes, 0, head)
            f.seek(f.length() - (bytes.size - head))
            f.write(bytes, head, bytes.size - head)
            f.fd.sync()
        }
        file.setLastModified(time)
        backup.delete()
    }

    private fun mask(bytes: ByteArray) = ByteArray(bytes.size) { (bytes[it].toInt() xor MASK).toByte() }
}
