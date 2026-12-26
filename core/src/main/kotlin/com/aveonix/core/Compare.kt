package com.aveonix.core

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class Comparison(val same: Boolean, val firstDifference: Long?, val differing: Long, val hashA: String, val hashB: String)

object Compare {
    /** Reads both files once, byte against byte, with a SHA-256 of each. Null if cancelled. */
    fun files(a: File, b: File, cancelled: () -> Boolean = { false }, progress: (Float) -> Unit = {}): Comparison? {
        val shaA = MessageDigest.getInstance("SHA-256")
        val shaB = MessageDigest.getInstance("SHA-256")
        val one = ByteArray(1 shl 16)
        val two = ByteArray(1 shl 16)
        val total = maxOf(a.length(), b.length()).coerceAtLeast(1)
        var at = 0L
        var first: Long? = null
        var differing = 0L
        a.inputStream().use { x ->
            b.inputStream().use { y ->
                while (true) {
                    if (cancelled()) return null
                    val n = fill(x, one)
                    val m = fill(y, two)
                    if (n == 0 && m == 0) break
                    shaA.update(one, 0, n)
                    shaB.update(two, 0, m)
                    for (i in 0 until maxOf(n, m)) {
                        if (i >= n || i >= m || one[i] != two[i]) {
                            if (first == null) first = at + i
                            differing++
                        }
                    }
                    at += maxOf(n, m)
                    progress((at.toFloat() / total).coerceAtMost(1f))
                }
            }
        }
        fun hex(d: MessageDigest) = d.digest().joinToString("") { "%02x".format(it) }
        return Comparison(first == null, first, differing, hex(shaA), hex(shaB))
    }

    private fun fill(stream: InputStream, buffer: ByteArray): Int {
        var size = 0
        while (size < buffer.size) {
            val read = stream.read(buffer, size, buffer.size - size)
            if (read < 0) break
            size += read
        }
        return size
    }
}
