package com.aveonix.app.ui

import com.aveonix.app.AveonixViewModel
import com.aveonix.core.FileEntry
import com.aveonix.core.FileKind

/**
 * What a tap on a file does, the same on every page: it opens inside Aveonix. Another app is
 * only ever asked for through "Open with" or Share.
 */
fun AveonixViewModel.openFile(entry: FileEntry, around: List<FileEntry> = listOf(entry)) {
    fun same() = around.filter { it.kind == entry.kind }.ifEmpty { listOf(entry) }
    fun List<FileEntry>.place() = indexOfFirst { it.path == entry.path }.coerceAtLeast(0)
    when {
        canViewDocument(entry.name) -> document = entry.path
        entry.kind == FileKind.APP || entry.kind == FileKind.ARCHIVE -> quick = entry.path
        entry.kind == FileKind.AUDIO -> same().let { player.play(it, it.place()) }
        entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO -> same().let { preview = it to it.place() }
        // Text, and anything else: the file view shows what it can.
        else -> document = entry.path
    }
}
