package com.aveonix.core

import java.io.File
import java.util.zip.ZipFile

/** The words of an Office, OpenDocument or EPUB file, without its layout. */
object DocText {
    private const val MOST_BYTES = 4_000_000
    private const val MOST_LINES = 5_000
    private val word = setOf("docx", "docm", "dotx")
    private val sheet = setOf("xlsx", "xlsm")
    private val slides = setOf("pptx", "ppsx")
    private val open = setOf("odt", "ods", "odp")
    val extensions = word + sheet + slides + open + "epub"

    fun read(file: File): List<String> = ZipFile(file).use { zip ->
        fun text(name: String): String {
            val entry = zip.getEntry(name) ?: return ""
            return zip.getInputStream(entry).use { input ->
                val buffer = ByteArray(MOST_BYTES)
                var size = 0
                while (size < buffer.size) {
                    val n = input.read(buffer, size, buffer.size - size)
                    if (n < 0) break
                    size += n
                }
                String(buffer, 0, size, Charsets.UTF_8)
            }
        }
        fun numbered(prefix: String) = zip.entries().asSequence().map { it.name }
            .filter { it.startsWith(prefix) && it.endsWith(".xml") }
            .sortedBy { it.removePrefix(prefix).removeSuffix(".xml").toIntOrNull() ?: 0 }.toList()
        fun lines(xml: String, end: String) = xml.split(end).map { plain(it) }.filter { it.isNotBlank() }

        when (FileKinds.extensionOf(file.name)) {
            in word -> lines(text("word/document.xml"), "</w:p>")
            in slides -> numbered("ppt/slides/slide").flatMapIndexed { i, name ->
                listOf("Slide ${i + 1}") + lines(text(name), "</a:p>")
            }
            in open -> lines(text("content.xml").replace("</table:table-cell>", " | "), "</text:p>")
            in sheet -> {
                val shared = text("xl/sharedStrings.xml").split("</si>").map { plain(it) }
                numbered("xl/worksheets/sheet").flatMapIndexed { i, name ->
                    listOf("Sheet ${i + 1}") + text(name).split("</row>").map { row ->
                        Regex("<c\\b([^>]*?)(?:/>|>(.*?)</c>)", RegexOption.DOT_MATCHES_ALL).findAll(row).joinToString(" | ") { cell ->
                            val (attributes, inner) = cell.destructured
                            val value = plain(inner.replace(Regex("<f\\b[^>]*?(/>|>.*?</f>)"), ""))
                            if ("t=\"s\"" in attributes) shared.getOrNull(value.toIntOrNull() ?: -1).orEmpty() else value
                        }
                    }.filter { it.isNotBlank() }
                }
            }
            "epub" -> {
                val opfName = zip.entries().asSequence().map { it.name }.firstOrNull { it.endsWith(".opf") }.orEmpty()
                val opf = text(opfName)
                val folder = opfName.substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
                fun attribute(tag: String, key: String) = Regex("\\b$key=[\"']([^\"']*)").find(tag)?.groupValues?.get(1)
                val pages = Regex("<item\\b[^>]*>").findAll(opf).associate { attribute(it.value, "id") to attribute(it.value, "href") }
                Regex("<itemref\\b[^>]*>").findAll(opf).mapNotNull { pages[attribute(it.value, "idref")] }
                    .flatMap { lines(text(folder + it).substringAfter("<body").substringAfter('>'), "</p>") }.take(MOST_LINES).toList()
            }
            else -> emptyList()
        }.take(MOST_LINES)
    }

    private fun plain(xml: String): String = xml
        .replace(Regex("<[^>]*>"), "")
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
        .trim()
}
