package com.aveonix.core

/**
 * Recognition by extension only. Recognising a name is separate from being able
 * to decode or render the file.
 */
object FileKinds {
    private val byExtension: Map<String, FileKind> = buildMap {
        fun put(kind: FileKind, list: String) = list.split(' ').forEach { put(it, kind) }
        put(FileKind.IMAGE, "jpg jpeg png webp gif bmp heic heif tif tiff svg avif ico")
        put(FileKind.VIDEO, "mp4 mkv webm mov avi 3gp flv mpeg mpg ts m4v")
        put(FileKind.AUDIO, "mp3 wav flac aac m4a ogg opus wma aiff aif amr mid midi")
        put(FileKind.DOCUMENT, "pdf txt rtf html htm xml json csv md markdown doc docx xls xlsx ppt pptx odt")
        put(FileKind.ARCHIVE, "zip rar 7z tar gz bz2 xz")
        put(FileKind.APP, "apk apks xapk")
    }

    /** Lower-case extension without the dot. Dot files such as ".nomedia" have none. */
    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0 || dot == name.lastIndex) "" else name.substring(dot + 1).lowercase()
    }

    fun of(name: String): FileKind = byExtension[extensionOf(name)] ?: FileKind.OTHER
}
