package com.aveonix.core

enum class SortBy { NAME, NEWEST, LARGEST, TYPE }

object Arrange {
    /** Folders stay first. The input is already in natural name order. */
    fun apply(entries: List<FileEntry>, sort: SortBy, only: FileKind?): List<FileEntry> {
        val kept = if (only == null) entries else entries.filter { it.kind == only }
        val order: Comparator<FileEntry> = when (sort) {
            SortBy.NAME -> Comparator { _, _ -> 0 }
            SortBy.NEWEST -> compareByDescending { it.modified }
            SortBy.LARGEST -> compareByDescending { it.size }
            SortBy.TYPE -> compareBy { it.extension }
        }
        return kept.sortedWith(compareBy<FileEntry> { !it.isFolder }.then(order))
    }
}
