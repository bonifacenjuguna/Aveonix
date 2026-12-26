package com.aveonix.core

import java.io.ByteArrayOutputStream

/** Removes hidden details from JPEG, PNG and WebP without re-encoding, so pixels stay exactly the same. */
object MetadataStrip {
    /** Null when the bytes are not a whole file of a supported kind. [turn] is the EXIF orientation to keep. */
    fun strip(data: ByteArray, turn: Int = 1): ByteArray? = runCatching {
        when {
            data.size > 4 && u(data, 0) == 0xFF && u(data, 1) == 0xD8 -> jpeg(data, turn)
            data.size > 8 && u(data, 0) == 0x89 && text(data, 1, 3) == "PNG" -> png(data)
            data.size > 12 && text(data, 0, 4) == "RIFF" && text(data, 8, 4) == "WEBP" -> webp(data)
            else -> null
        }
    }.getOrNull()

    private fun u(d: ByteArray, i: Int) = d[i].toInt() and 0xFF
    private fun text(d: ByteArray, at: Int, size: Int) = String(d, at, size, Charsets.ISO_8859_1)
    private fun big(d: ByteArray, i: Int) = (u(d, i) shl 24) or (u(d, i + 1) shl 16) or (u(d, i + 2) shl 8) or u(d, i + 3)

    private fun jpeg(d: ByteArray, turn: Int): ByteArray? {
        val out = ByteArrayOutputStream(d.size)
        out.write(d, 0, 2)
        if (turn in 2..8) {
            // The smallest possible EXIF block: only which way up the picture goes.
            val exif = intArrayOf(0xFF, 0xE1, 0, 34, 69, 120, 105, 102, 0, 0, 77, 77, 0, 42, 0, 0, 0, 8, 0, 1, 1, 18, 0, 3, 0, 0, 0, 1, 0, turn, 0, 0, 0, 0, 0, 0)
            exif.forEach(out::write)
        }
        var i = 2
        while (i + 1 < d.size) {
            if (u(d, i) != 0xFF) return null
            val marker = u(d, i + 1)
            if (marker == 0xFF) { i++; continue }
            // Stop at the end marker: motion-photo video and other extras after it are dropped.
            if (marker == 0xD9) { out.write(d, i, 2); return out.toByteArray() }
            val length = (u(d, i + 2) shl 8) or u(d, i + 3)
            var end = i + 2 + length
            val keep = when (marker) {
                0xE0, 0xEE -> true
                0xE2 -> length > 13 && text(d, i + 4, 11) == "ICC_PROFILE"
                in 0xE1..0xEF, 0xFE -> false
                else -> true
            }
            if (marker == 0xDA) {
                // Picture data runs until the next real marker.
                while (end + 1 < d.size && !(u(d, end) == 0xFF && u(d, end + 1) != 0 && u(d, end + 1) != 0xFF && u(d, end + 1) !in 0xD0..0xD7)) end++
            }
            if (keep) out.write(d, i, end - i)
            i = end
        }
        return null
    }

    private fun png(d: ByteArray): ByteArray? {
        val out = ByteArrayOutputStream(d.size)
        out.write(d, 0, 8)
        var i = 8
        while (i + 12 <= d.size) {
            val size = big(d, i) + 12
            val type = text(d, i + 4, 4)
            if (type !in setOf("eXIf", "tEXt", "zTXt", "iTXt", "tIME")) out.write(d, i, size)
            if (type == "IEND") return out.toByteArray()
            i += size
        }
        return null
    }

    private fun webp(d: ByteArray): ByteArray {
        val body = ByteArrayOutputStream(d.size)
        var i = 12
        while (i + 8 <= d.size) {
            val length = u(d, i + 4) or (u(d, i + 5) shl 8) or (u(d, i + 6) shl 16) or (u(d, i + 7) shl 24)
            val size = 8 + length + (length and 1)
            val type = text(d, i, 4)
            if (type != "EXIF" && type != "XMP ") {
                val chunk = d.copyOfRange(i, minOf(i + size, d.size))
                // Clear the "has EXIF" and "has XMP" flags.
                if (type == "VP8X") chunk[8] = (chunk[8].toInt() and 0x0C.inv()).toByte()
                body.write(chunk)
            }
            i += size
        }
        val total = body.size() + 4
        val head = "RIFF".toByteArray() + ByteArray(4) { (total shr (8 * it)).toByte() } + "WEBP".toByteArray()
        return head + body.toByteArray()
    }
}
