package com.aveonix.core

/**
 * Recognition by extension only. Recognising a name is separate from being able
 * to decode or render the file.
 */
object FileKinds {
    private val byExtension: Map<String, FileKind> = buildMap {
        fun put(kind: FileKind, list: String) = list.split(' ').forEach { put(it, kind) }
        put(FileKind.IMAGE, "jpg jpeg jpe jfif png apng webp gif bmp heic heif hif tif tiff svg avif ico jxl dng raw cr2 cr3 nef nrw arw orf rw2 raf pef srw psd xcf tga")
        put(FileKind.VIDEO, "mp4 mkv webm mov avi 3gp 3g2 flv f4v mpeg mpg mpe ts m2ts mts m4v wmv asf vob ogv rm rmvb divx mxf")
        put(FileKind.AUDIO, "mp3 wav flac aac m4a m4b ogg oga opus wma aiff aif aifc amr awb mid midi mka ape wv alac ac3 eac3 dts au caf dsf dff mpc spx weba")
        put(FileKind.DOCUMENT, "pdf txt rtf html htm xhtml xml json csv tsv md markdown log doc docx docm dot dotx xls xlsx xlsm ppt pptx pps ppsx odt ods odp pages numbers key epub mobi azw azw3 fb2 djvu tex srt vtt ass ssa lrc ini cfg conf yaml yml toml properties kt kts java py js css c h cpp hpp cs go rs rb php swift sh bat ps1 sql gradle vcf ics")
        put(FileKind.ARCHIVE, "zip rar 7z tar gz tgz bz2 tbz2 xz txz zst lz lz4 lzma z cab arj lzh iso img dmg jar war ear cbz cbr cb7 deb rpm")
        put(FileKind.APP, "apk apks xapk apkm aab")
    }

    private val text = ("txt md markdown json xml csv tsv log html htm srt vtt ass ssa lrc ini cfg conf yaml yml toml " +
        "properties kt kts java py js css c h cpp hpp cs go rs rb php swift sh bat ps1 sql gradle tex vcf ics").split(' ').toSet()

    /** Readable in the built-in text viewer. */
    fun isText(name: String): Boolean = extensionOf(name) in text

    /** Lower-case extension without the dot. Dot files such as ".nomedia" have none. */
    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot <= 0 || dot == name.lastIndex) "" else name.substring(dot + 1).lowercase()
    }

    fun of(name: String): FileKind = byExtension[extensionOf(name)] ?: FileKind.OTHER
}
