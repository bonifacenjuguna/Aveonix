package com.aveonix.core

data class Cue(val start: Long, val end: Long, val text: String)

/** Reads SRT and WebVTT, which differ only in details that do not matter here. */
object Subtitles {
    private val time = Regex("""(?:(\d+):)?(\d{1,2}):(\d{2})[,.](\d{1,3})""")
    private val markup = Regex("""<[^>]*>|\{\\[^}]*\}""")

    fun parse(source: String): List<Cue> {
        val text = source.removePrefix("\uFEFF")
        val cues = when {
            "Dialogue:" in text -> ass(text)
            text.contains("<SYNC", true) -> open(text.split(Regex("(?i)(?=<SYNC)")).mapNotNull { part ->
                Regex("(?i)<SYNC\\s+Start\\s*=\\s*\"?(\\d+)[^>]*>").find(part)?.let { it.groupValues[1].toLong() to clean(part.substring(it.range.last + 1)) }
            })
            Regex("<(\\w+:)?tt[\\s>]").containsMatchIn(text) -> Regex("(?s)<(?:\\w+:)?p\\s([^>]*)>(.*?)</(?:\\w+:)?p>").findAll(text).mapNotNull { p ->
                fun at(n: String) = Regex("\\b$n=\"([^\"]+)\"").find(p.groupValues[1])?.let { clock(it.groupValues[1]) }
                val from = at("begin") ?: return@mapNotNull null
                val to = at("end") ?: at("dur")?.plus(from) ?: return@mapNotNull null
                Cue(from, to, clean(p.groupValues[2]))
            }.toList()
            Regex("(?m)^\\{\\d+\\}\\{\\d+\\}").containsMatchIn(text) -> Regex("(?m)^\\{(\\d+)\\}\\{(\\d+)\\}(.*)$").findAll(text).map {
                val (a, b, words) = it.destructured
                // MicroDVD counts frames; film rate is the usual one.
                Cue(a.toLong() * 1001 / 24, b.toLong() * 1001 / 24, clean(words.replace('|', '\n')))
            }.toList()
            "-->" in text -> timed(text)
            Regex("(?m)^\\d+:\\d\\d:\\d\\d\\.\\d+,\\d").containsMatchIn(text) ->
                timed(text.replace(Regex("(?m)^([\\d:.]+),([\\d:.]+)\\s*$"), "$1 --> $2"))
            else -> open(text.lines().flatMap { line ->
                val words = clean(line.replace(Regex("\\[[^\\]]*\\]"), ""))
                Regex("\\[(\\d+):(\\d\\d(?:\\.\\d+)?)\\]").findAll(line).map {
                    (it.groupValues[1].toLong() * 60_000 + (it.groupValues[2].toDouble() * 1000).toLong()) to words
                }.toList()
            })
        }
        return cues.filter { it.text.isNotBlank() }.sortedBy { it.start }
    }

    private fun clean(s: String) = s.replace(Regex("(?i)<br\\s*/?>|\\\\n"), "\n").replace(markup, "")
        .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&apos;", "'").replace("&quot;", "\"").replace("&amp;", "&").trim()

    private fun clock(s: String): Long? = if (s.endsWith("s") && !s.endsWith("ms")) s.dropLast(1).toDoubleOrNull()?.times(1000)?.toLong()
        else time.find(if ('.' in s) s else "$s.0")?.let(::millis)

    /** Formats that give only start times: each line lasts until the next. */
    private fun open(marks: List<Pair<Long, String>>): List<Cue> = marks.sortedBy { it.first }.let { m ->
        m.mapIndexed { i, (at, words) -> Cue(at, m.getOrNull(i + 1)?.first ?: (at + 5000), words) }
    }

    private fun ass(text: String) = text.lines().filter { it.startsWith("Dialogue:") }.mapNotNull {
        val f = it.split(",", limit = 10)
        if (f.size < 10) null else {
            val from = clock(f[1].trim()); val to = clock(f[2].trim())
            if (from == null || to == null) null else Cue(from, to, clean(f[9].replace("\\N", "\n")))
        }
    }

    private fun timed(source: String): List<Cue> {
        val lines = source.lines()
        val cues = mutableListOf<Cue>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i++]
            if ("-->" !in line) continue
            val stamps = time.findAll(line).map { millis(it) }.toList()
            if (stamps.size < 2) continue
            val text = StringBuilder()
            while (i < lines.size && lines[i].isNotBlank() && "-->" !in lines[i]) {
                if (text.isNotEmpty()) text.append('\n')
                text.append(lines[i++].replace(markup, "").trim())
            }
            if (text.isNotEmpty()) cues += Cue(stamps[0], stamps[1], text.toString())
        }
        return cues
    }

    /** Every line that should be on screen at [at]. */
    fun textAt(cues: List<Cue>, at: Long): String =
        cues.filter { at >= it.start && at < it.end }.joinToString("\n") { it.text }

    private fun millis(match: MatchResult): Long {
        val (h, m, s, f) = match.destructured
        return ((h.toLongOrNull() ?: 0) * 3600 + m.toLong() * 60 + s.toLong()) * 1000 + f.padEnd(3, '0').toLong()
    }
}
