package com.aveonix.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/** What a photo looks like, small enough to keep and compare thousands of. */
data class PhotoMark(
    val edges: Long, val shapes: Long, val red: Int, val green: Int, val blue: Int,
    val aspect: Float, val sharpness: Float, val pixels: Long,
)

object PhotoMatch {
    const val SIDE = 128

    private val waves = Array(8) { u -> DoubleArray(32) { x -> cos((2 * x + 1) * u * PI / 64) } }

    /**
     * [argb] is a SIDE by SIDE copy of the picture. Null for a nearly flat picture, such as a
     * blank page, because those all look alike and would be matched by mistake.
     */
    fun mark(argb: IntArray, width: Int, height: Int): PhotoMark? {
        require(argb.size == SIDE * SIDE)
        val grey = DoubleArray(argb.size) { i ->
            val c = argb[i]
            0.299 * (c shr 16 and 255) + 0.587 * (c shr 8 and 255) + 0.114 * (c and 255)
        }
        val mean = grey.average()
        if (grey.sumOf { (it - mean) * (it - mean) } / grey.size < 60) return null

        fun shrink(w: Int, h: Int) = DoubleArray(w * h) { i ->
            val x0 = i % w * SIDE / w
            val x1 = (i % w + 1) * SIDE / w
            val y0 = i / w * SIDE / h
            val y1 = (i / w + 1) * SIDE / h
            var sum = 0.0
            for (y in y0 until y1) for (x in x0 until x1) sum += grey[y * SIDE + x]
            sum / ((x1 - x0) * (y1 - y0))
        }

        // Fingerprint 1: is each spot darker than its neighbour?
        val line = shrink(9, 8)
        var edges = 0L
        for (y in 0 until 8) for (x in 0 until 8) edges = (edges shl 1) or (if (line[y * 9 + x] < line[y * 9 + x + 1]) 1L else 0L)

        // Fingerprint 2: the broad shapes, from a cosine transform. It survives resaving and resizing.
        val small = shrink(32, 32)
        val wave = DoubleArray(64) { k ->
            var sum = 0.0
            for (y in 0 until 32) for (x in 0 until 32) sum += small[y * 32 + x] * waves[k % 8][x] * waves[k / 8][y]
            // Rounding noise around zero must not decide a bit, or a brighter copy stops matching.
            if (abs(sum) < 1e-6) 0.0 else sum
        }
        val middle = wave.drop(1).sorted()[31]
        var shapes = 0L
        for (v in wave) shapes = (shapes shl 1) or (if (v > middle) 1L else 0L)

        // Sharpness: how strongly neighbouring pixels differ. Blur flattens it.
        var total = 0.0
        var squares = 0.0
        for (y in 1 until SIDE - 1) for (x in 1 until SIDE - 1) {
            val i = y * SIDE + x
            val v = 4 * grey[i] - grey[i - 1] - grey[i + 1] - grey[i - SIDE] - grey[i + SIDE]
            total += v
            squares += v * v
        }
        val n = (SIDE - 2.0) * (SIDE - 2.0)
        val sharpness = squares / n - (total / n) * (total / n)

        fun channel(shift: Int) = (argb.sumOf { (it shr shift and 255).toLong() } / argb.size).toInt()
        return PhotoMark(
            edges, shapes, channel(16), channel(8), channel(0),
            width.toFloat() / height.coerceAtLeast(1), sharpness.toFloat(), width.toLong() * height,
        )
    }

    /** Every test must agree, so one lucky fingerprint is not enough. */
    fun alike(a: PhotoMark, b: PhotoMark): Boolean =
        java.lang.Long.bitCount(a.edges xor b.edges) <= 8 &&
            java.lang.Long.bitCount(a.shapes xor b.shapes) <= 8 &&
            abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue) <= 36 &&
            abs(a.aspect - b.aspect) <= 0.04f * a.aspect

    /** Groups of look-alikes, the best first: most detail, then sharpest. */
    fun <T> groups(items: List<Pair<T, PhotoMark>>, cancelled: () -> Boolean = { false }): List<List<Pair<T, PhotoMark>>> {
        val left = items.sortedWith(
            compareByDescending<Pair<T, PhotoMark>> { it.second.pixels / 500_000 }.thenByDescending { it.second.sharpness },
        ).toMutableList()
        val groups = mutableListOf<List<Pair<T, PhotoMark>>>()
        while (left.isNotEmpty() && !cancelled()) {
            val best = left.removeAt(0)
            val near = left.filter { alike(best.second, it.second) }
            if (near.isNotEmpty()) {
                left.removeAll(near.toSet())
                groups += listOf(best) + near
            }
        }
        return groups
    }
}
