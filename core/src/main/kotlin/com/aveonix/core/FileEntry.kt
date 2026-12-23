package com.aveonix.core

/** Broad file family, used to choose a glyph. Full type recognition is roadmap 0.4. */
enum class FileKind { FOLDER, IMAGE, VIDEO, AUDIO, DOCUMENT, ARCHIVE, APP, OTHER }

/** One row of a folder listing. */
data class FileEntry(
    val name: String,
    val path: String,
    val isFolder: Boolean,
    /** Size in bytes. Zero for folders. */
    val size: Long,
    /** Last modified, epoch milliseconds. Zero when unknown. */
    val modified: Long,
    /** Visible items inside a folder, or null when it cannot be read. */
    val childCount: Int? = null,
) {
    val kind: FileKind get() = if (isFolder) FileKind.FOLDER else FileKinds.of(name)
    val extension: String get() = if (isFolder) "" else FileKinds.extensionOf(name)
}
