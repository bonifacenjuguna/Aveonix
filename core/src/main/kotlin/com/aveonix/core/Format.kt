package com.aveonix.core

import java.util.Locale

object Format {
    private val units = listOf("KB", "MB", "GB", "TB")

    /** Binary sizes with one decimal below 100: "512 B", "1.5 KB", "128 MB". */
    fun size(bytes: Long, locale: Locale = Locale.getDefault()): String {
        if (bytes < 1024) return "${bytes.coerceAtLeast(0)} B"
        var value = bytes / 1024.0
        var unit = 0
        // 1023.5 and above would print as "1024", so move up a unit instead.
        while (value >= 1023.5 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        // Decide on the rounded value, so 0.9999 MB prints as "1 MB" and not "1.0 MB".
        val tenths = Math.round(value * 10)
        val pattern = if (value >= 99.95 || tenths % 10 == 0L) "%.0f %s" else "%.1f %s"
        return String.format(locale, pattern, value, units[unit])
    }
}
