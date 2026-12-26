package com.aveonix.core

import java.io.File

object Organise {
    private val unfinished = setOf("crdownload", "part", "partial", "tmp", "download", "opdownload")

    /** The folder each loose file would go to. Folders, hidden files and unfinished downloads stay put. */
    fun plan(folder: File): Map<String, List<File>> = folder.listFiles().orEmpty()
        .filter { it.isFile && !it.name.startsWith(".") && FileKinds.extensionOf(it.name) !in unfinished }
        .sortedBy { it.name.lowercase() }
        .groupBy {
            when (FileKinds.of(it.name)) {
                FileKind.IMAGE -> "Images"
                FileKind.VIDEO -> "Videos"
                FileKind.AUDIO -> "Audio"
                FileKind.DOCUMENT -> "Documents"
                FileKind.ARCHIVE -> "Archives"
                FileKind.APP -> "Apps"
                else -> "Other"
            }
        }

    /** Moves into sub-folders, never over an existing file. Returns what really moved. */
    fun move(folder: File, groups: Map<String, List<File>>): List<Pair<File, File>> = groups.flatMap { (name, files) ->
        val target = File(folder, name)
        if (!target.isDirectory && !target.mkdir()) emptyList() else files.mapNotNull { file ->
            val to = FileNames.free(target, file.name, isFolder = false)
            if (file.renameTo(to)) file to to else null
        }
    }

    /** Puts files back and removes sorting folders that end up empty. */
    fun undo(moves: List<Pair<File, File>>): Int {
        val back = moves.count { (from, to) -> to.isFile && to.renameTo(FileNames.free(from.parentFile!!, from.name, isFolder = false)) }
        // delete() refuses a folder that still has anything in it.
        moves.mapNotNull { it.second.parentFile }.distinct().forEach { it.delete() }
        return back
    }
}

class SizeNode(val file: File, val size: Long, val files: Int, val children: List<SizeNode>)

object FolderSizes {
    /** Bytes under [folder], or null if it can't be opened. Unreadable subfolders add nothing; links are skipped. */
    fun total(folder: File, cancelled: () -> Boolean = { false }): Long? {
        val pending = ArrayDeque((folder.listFiles() ?: return null).asList())
        var bytes = 0L
        while (pending.isNotEmpty()) {
            if (cancelled()) return null
            val file = pending.removeLast()
            if (java.nio.file.Files.isSymbolicLink(file.toPath())) continue
            if (file.isDirectory) file.listFiles()?.let { pending.addAll(it) } else bytes += file.length()
        }
        return bytes
    }

    /** One walk builds the whole tree, so opening a folder afterwards is instant. Links are not followed. */
    fun scan(root: File, cancelled: () -> Boolean = { false }, seen: (Int) -> Unit = {}): SizeNode? {
        var count = 0
        fun visit(file: File): SizeNode? {
            if (cancelled()) return null
            if (!file.isDirectory) {
                if (++count % 200 == 0) seen(count)
                return SizeNode(file, file.length(), 1, emptyList())
            }
            val children = file.listFiles().orEmpty()
                .filter { !java.nio.file.Files.isSymbolicLink(it.toPath()) }
                .map { visit(it) ?: return null }
                .sortedByDescending { it.size }
            return SizeNode(file, children.sumOf { it.size }, children.sumOf { it.files }, children)
        }
        return visit(root)
    }
}
