package com.aveonix.core

/** The break points in a sorted list. */
object Headings {
    fun letter(name: String): String {
        val first = name.firstOrNull() ?: return "#"
        return when {
            first.isDigit() -> "0 – 9"
            first.isLetter() -> first.uppercaseChar().toString()
            else -> "#"
        }
    }

    fun type(extension: String, folder: Boolean = false): String = when {
        folder -> "Folders"
        extension.isEmpty() -> "No extension"
        else -> extension.uppercase()
    }

    /** Splits where the heading changes and never reorders, so the same heading may return. */
    fun <T> runs(items: List<T>, heading: (T) -> String): List<Pair<String, List<T>>> {
        val out = mutableListOf<Pair<String, MutableList<T>>>()
        for (item in items) {
            val label = heading(item)
            if (out.lastOrNull()?.first == label) out.last().second += item else out += label to mutableListOf(item)
        }
        return out
    }
}
