package com.aveonix.app.ui.screens

import java.io.File

/** The LAME encoder. [ready] is false in a build made without its source. */
internal object Mp3 {
    val ready = runCatching { System.loadLibrary("aveonix_mp3") }.isSuccess
    external fun open(rate: Int, channels: Int, kbps: Int): Long
    external fun encode(handle: Long, samples: ShortArray): ByteArray
    external fun close(handle: Long): ByteArray
}

/** Puts an ID3v2.3 tag, with the cover, in front of the sound. */
internal fun tagMp3(file: File, tags: Tags) {
    fun frame(id: String, body: ByteArray) =
        id.toByteArray() + java.nio.ByteBuffer.allocate(4).putInt(body.size).array() + ByteArray(2) + body
    var frames = ByteArray(0)
    for ((id, text) in listOf("TIT2" to tags.title, "TPE1" to tags.artist, "TALB" to tags.album)) {
        if (text.isNotBlank()) frames += frame(id, byteArrayOf(1) + text.toByteArray(Charsets.UTF_16))
    }
    tags.cover?.let {
        val mime = if (it[0] == 0x89.toByte()) "image/png" else "image/jpeg"
        frames += frame("APIC", byteArrayOf(0) + mime.toByteArray() + byteArrayOf(0, 3, 0) + it)
    }
    if (frames.isEmpty()) return
    val n = frames.size
    val header = "ID3".toByteArray() + byteArrayOf(3, 0, 0) + ByteArray(4) { (n shr (21 - it * 7) and 127).toByte() }
    val temp = File(file.path + ".tmp")
    temp.outputStream().use { out -> out.write(header); out.write(frames); file.inputStream().use { it.copyTo(out) } }
    if (!temp.renameTo(file)) temp.delete()
}
