package com.aveonix.core

import org.w3c.dom.Element
import java.io.File
import java.util.Base64
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/** Documents as pages of HTML. Close to the original layout, not a copy of it. All file text is escaped. */
object DocHtml {
    private const val MOST = 8_000_000

    fun pages(file: File): List<String> = ZipFile(file).use { zip ->
        when (FileKinds.extensionOf(file.name)) {
            "docx", "docm", "dotx" -> Reader(zip).word()
            "pptx", "ppsx" -> Reader(zip).slides()
            "xlsx", "xlsm" -> Reader(zip).sheets()
            else -> DocText.read(file).chunked(30).map { page -> page.joinToString("") { "<p>${escape(it)}</p>" } }
        }
    }

    private fun escape(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun Element.all(tag: String): List<Element> = getElementsByTagName(tag).let { n -> (0 until n.length).map { n.item(it) as Element } }
    private fun Element.first(tag: String) = all(tag).firstOrNull()
    private fun Element.children() = (0 until childNodes.length).mapNotNull { childNodes.item(it) as? Element }

    private class Reader(val zip: ZipFile) {
        private var pictureBytes = 0L

        fun bytes(name: String): ByteArray? {
            val entry = zip.getEntry(name) ?: return null
            if (entry.size > MOST) return null
            return zip.getInputStream(entry).use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16_384)
                while (out.size() <= MOST) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                }
                out.toByteArray().takeIf { it.size <= MOST }
            }
        }

        fun xml(name: String): Element? {
            val data = bytes(name) ?: return null
            if ("<!DOCTYPE" in String(data, Charsets.UTF_8)) return null
            return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(data.inputStream()).documentElement
        }

        /** Relationship id to the path inside the archive. */
        fun links(part: String): Map<String, String> {
            val folder = part.substringBeforeLast('/')
            val rels = xml("$folder/_rels/${part.substringAfterLast('/')}.rels") ?: return emptyMap()
            return rels.all("Relationship").associate {
                val target = it.getAttribute("Target")
                val path = if (target.startsWith("/")) target.drop(1) else File("/$folder/$target").toPath().normalize().toString().drop(1)
                it.getAttribute("Id") to path
            }
        }

        fun picture(path: String?, style: String): String {
            val type = mapOf("png" to "png", "jpg" to "jpeg", "jpeg" to "jpeg", "gif" to "gif")[path?.substringAfterLast('.')?.lowercase()] ?: return ""
            val data = bytes(path!!) ?: return ""
            pictureBytes += data.size
            if (pictureBytes > 20_000_000) return ""
            return "<img style=\"$style\" src=\"data:image/$type;base64,${Base64.getEncoder().encodeToString(data)}\">"
        }

        fun word(): List<String> {
            val part = "word/document.xml"
            val body = xml(part)?.first("w:body") ?: return emptyList()
            val links = links(part)
            val pages = mutableListOf<String>()
            val page = StringBuilder()
            var blocks = 0
            fun turn() {
                if (page.isNotEmpty()) pages += page.toString()
                page.clear()
                blocks = 0
            }
            fun paragraph(p: Element): String {
                val name = p.first("w:pStyle")?.getAttribute("w:val").orEmpty()
                val tag = when {
                    name == "Title" || name == "Heading1" -> "h1"
                    name == "Heading2" -> "h2"
                    name.startsWith("Heading") -> "h3"
                    else -> "p"
                }
                val align = when (p.first("w:jc")?.getAttribute("w:val")) {
                    "center" -> "center"
                    "right", "end" -> "right"
                    "both" -> "justify"
                    else -> "start"
                }
                val runs = p.all("w:r").joinToString("") { run ->
                    val format = run.first("w:rPr")
                    fun on(t: String) = format?.first(t)?.let { it.getAttribute("w:val") !in setOf("0", "false", "none") } == true
                    var style = ""
                    if (on("w:b")) style += "font-weight:bold;"
                    if (on("w:i")) style += "font-style:italic;"
                    if (on("w:u")) style += "text-decoration:underline;"
                    format?.first("w:sz")?.getAttribute("w:val")?.toIntOrNull()?.let { style += "font-size:${it / 2}pt;" }
                    format?.first("w:color")?.getAttribute("w:val")?.takeIf { it.matches(Regex("[0-9A-Fa-f]{6}")) && it != "000000" }
                        ?.let { style += "color:#$it;" }
                    val inside = run.children().joinToString("") { c ->
                        when (c.tagName) {
                            "w:t" -> escape(c.textContent)
                            "w:tab" -> "&emsp;"
                            "w:br" -> "<br>"
                            "w:drawing" -> picture(links[c.first("a:blip")?.getAttribute("r:embed")], "max-width:100%")
                            else -> ""
                        }
                    }
                    "<span style=\"$style\">$inside</span>"
                }
                val bullet = if (p.first("w:numPr") != null) "• " else ""
                return "<$tag style=\"text-align:$align\">$bullet$runs</$tag>"
            }
            for (block in body.children()) {
                val breaks = block.all("w:br").any { it.getAttribute("w:type") == "page" } ||
                    block.all("w:lastRenderedPageBreak").isNotEmpty()
                if (breaks || blocks >= 40) turn()
                when (block.tagName) {
                    "w:p" -> page.append(paragraph(block))
                    "w:tbl" -> page.append("<table>").append(block.all("w:tr").joinToString("") { row ->
                        "<tr>" + row.all("w:tc").joinToString("") { cell -> "<td>" + cell.all("w:p").joinToString("") { paragraph(it) } + "</td>" } + "</tr>"
                    }).append("</table>")
                }
                blocks++
            }
            turn()
            return pages
        }

        fun slides(): List<String> {
            val size = xml("ppt/presentation.xml")?.first("p:sldSz")
            val width = size?.getAttribute("cx")?.toDoubleOrNull() ?: 12_192_000.0
            val height = size?.getAttribute("cy")?.toDoubleOrNull() ?: 6_858_000.0
            return generateSequence(1) { it + 1 }.map { "ppt/slides/slide$it.xml" }.takeWhile { zip.getEntry(it) != null }.take(300).map { part ->
                val links = links(part)
                var loose = 8.0
                val shapes = xml(part)?.let { it.all("p:sp") + it.all("p:pic") }.orEmpty().joinToString("") { shape ->
                    val at = shape.first("a:off")
                    val extent = shape.first("a:ext")?.takeIf { it.hasAttribute("cx") }
                    fun percent(e: Element?, key: String, of: Double) = e?.getAttribute(key)?.toDoubleOrNull()?.times(100 / of)
                    val text = shape.all("a:p").joinToString("") { p ->
                        "<div>" + p.all("a:r").joinToString("") { r ->
                            val format = r.first("a:rPr")
                            val points = format?.getAttribute("sz")?.toDoubleOrNull()?.div(100) ?: 18.0
                            val bold = if (format?.getAttribute("b") == "1") "font-weight:bold;" else ""
                            "<span style=\"font-size:${points * 12700 * 100 / width}vw;$bold\">${escape(r.first("a:t")?.textContent.orEmpty())}</span>"
                        } + "</div>"
                    }
                    // A placeholder takes its position from the layout; stack those down the slide.
                    val top = percent(at, "y", height) ?: loose.also { loose += 22 }
                    val box = "position:absolute;left:${percent(at, "x", width) ?: 6.0}%;top:$top%;width:${percent(extent, "cx", width) ?: 88.0}%;"
                    val image = shape.first("a:blip")?.getAttribute("r:embed")
                    if (image != null) picture(links[image], box + "height:${percent(extent, "cy", height) ?: 50.0}%")
                    else "<div style=\"$box\">$text</div>"
                }
                "<div class=\"slide\" style=\"aspect-ratio:${width / height}\">$shapes</div>"
            }.toList()
        }

        fun sheets(): List<String> {
            val shared = xml("xl/sharedStrings.xml")?.all("si")?.map { si -> si.all("t").joinToString("") { it.textContent } }.orEmpty()
            return generateSequence(1) { it + 1 }.map { "xl/worksheets/sheet$it.xml" }.takeWhile { zip.getEntry(it) != null }.map { part ->
                val rows = xml(part)?.all("row").orEmpty().take(1000).joinToString("") { row ->
                    var column = 0
                    val cells = StringBuilder()
                    for (cell in row.all("c")) {
                        val at = cell.getAttribute("r").takeWhile { it.isLetter() }.fold(0) { n, c -> n * 26 + (c - 'A' + 1) }
                        if (at > 100) break
                        while (column < at - 1) { cells.append("<td></td>"); column++ }
                        val raw = cell.first("v")?.textContent ?: cell.first("t")?.textContent.orEmpty()
                        val value = if (cell.getAttribute("t") == "s") shared.getOrNull(raw.toIntOrNull() ?: -1).orEmpty() else raw
                        cells.append("<td>").append(escape(value)).append("</td>")
                        column++
                    }
                    "<tr><th>${escape(row.getAttribute("r"))}</th>$cells</tr>"
                }
                "<table class=\"sheet\">$rows</table>"
            }.toList()
        }
    }
}
