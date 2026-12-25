package com.aveonix.core

/** The headings for a list sorted by size. */
object SizeBands {
    private const val MB = 1024L * 1024L
    private val limits = listOf(
        MB to "Under 1 MB",
        10 * MB to "1 – 10 MB",
        50 * MB to "10 – 50 MB",
        100 * MB to "50 – 100 MB",
        500 * MB to "100 – 500 MB",
        1024 * MB to "500 MB – 1 GB",
    )

    fun label(bytes: Long): String = limits.firstOrNull { bytes < it.first }?.second ?: "1 GB and over"
}
