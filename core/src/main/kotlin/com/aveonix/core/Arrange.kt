package com.aveonix.core

/** Every way a list of files can be ordered, the same on all pages. */
enum class SortOrder { NAME_AZ, NAME_ZA, NEWEST, OLDEST, TYPE_AZ, TYPE_ZA, LARGEST, SMALLEST }

object Arrange {
    fun <T> comparator(
        order: SortOrder,
        name: (T) -> String,
        modified: (T) -> Long,
        type: (T) -> String,
        size: (T) -> Long,
    ): Comparator<T> {
        val byName = Comparator<T> { a, b -> name(a).compareTo(name(b), ignoreCase = true) }
        return when (order) {
            SortOrder.NAME_AZ -> byName
            SortOrder.NAME_ZA -> byName.reversed()
            SortOrder.NEWEST -> Comparator<T> { a, b -> modified(b).compareTo(modified(a)) }.then(byName)
            SortOrder.OLDEST -> Comparator<T> { a, b -> modified(a).compareTo(modified(b)) }.then(byName)
            SortOrder.TYPE_AZ -> Comparator<T> { a, b -> type(a).compareTo(type(b)) }.then(byName)
            SortOrder.TYPE_ZA -> Comparator<T> { a, b -> type(b).compareTo(type(a)) }.then(byName)
            SortOrder.LARGEST -> Comparator<T> { a, b -> size(b).compareTo(size(a)) }.then(byName)
            SortOrder.SMALLEST -> Comparator<T> { a, b -> size(a).compareTo(size(b)) }.then(byName)
        }
    }

    fun files(order: SortOrder): Comparator<FileEntry> =
        comparator(order, { it.name }, { it.modified }, { it.extension }, { it.size })

    /** Folders stay first. The input is already in natural name order, which A to Z keeps. */
    fun apply(entries: List<FileEntry>, sort: SortOrder, only: FileKind?): List<FileEntry> {
        val kept = if (only == null) entries else entries.filter { it.kind == only }
        val order: Comparator<FileEntry> = if (sort == SortOrder.NAME_AZ) Comparator { _, _ -> 0 } else files(sort)
        return kept.sortedWith(compareBy<FileEntry> { !it.isFolder }.then(order))
    }
}
