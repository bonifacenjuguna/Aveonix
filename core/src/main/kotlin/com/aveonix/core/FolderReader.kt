package com.aveonix.core

import java.io.File

/** Why a folder could not be shown. The file system is never changed by reading. */
enum class ReadProblem { MISSING, NOT_A_FOLDER, NO_ACCESS }

sealed interface FolderResult {
    data class Success(val entries: List<FileEntry>) : FolderResult
    data class Failure(val problem: ReadProblem) : FolderResult
}

object FolderReader {
    /** Folders first, then files, each in natural name order. Blocking: call off the main thread. */
    fun read(folder: File, showHidden: Boolean = false): FolderResult {
        if (!folder.exists()) return FolderResult.Failure(ReadProblem.MISSING)
        if (!folder.isDirectory) return FolderResult.Failure(ReadProblem.NOT_A_FOLDER)
        val children = folder.listFiles() ?: return FolderResult.Failure(ReadProblem.NO_ACCESS)
        val entries = children
            .filter { showHidden || !it.name.startsWith('.') }
            .map { toEntry(it, showHidden) }
        return FolderResult.Success(entries.sortedWith(order))
    }

    private val order: Comparator<FileEntry> =
        compareByDescending<FileEntry> { it.isFolder }.thenBy(NaturalOrder) { it.name }

    private fun toEntry(file: File, showHidden: Boolean): FileEntry {
        val isFolder = file.isDirectory
        return FileEntry(
            name = file.name,
            path = file.absolutePath,
            isFolder = isFolder,
            size = if (isFolder) 0L else file.length(),
            modified = file.lastModified(),
            childCount = if (isFolder) {
                file.list()?.count { showHidden || !it.startsWith('.') }
            } else {
                null
            },
        )
    }
}
