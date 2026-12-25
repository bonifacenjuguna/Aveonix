package com.aveonix.core

data class Cue(val start: Long, val end: Long, val text: String)

/** Reads SRT and WebVTT, which differ only in details that do not matter here. */
object Subtitles {
    private val time = Regex("""(?:(\d+):)?(\d{1,2}):(\d{2})[,.](\d{1,3})""")
    private val markup = Regex("""<[^>]*>|\{\\[^}]*\}""")

    fun parse(source: String): List<Cue> {
        val lines = source.removePrefix("\uFEFF").lines()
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
        return cues.sortedBy { it.start }
    }

    /** Every line that should be on screen at [at]. */
    fun textAt(cues: List<Cue>, at: Long): String =
        cues.filter { at >= it.start && at < it.end }.joinToString("\n") { it.text }

    private fun millis(match: MatchResult): Long {
        val (h, m, s, f) = match.destructured
        return ((h.toLongOrNull() ?: 0) * 3600 + m.toLong() * 60 + s.toLong()) * 1000 + f.padEnd(3, '0').toLong()
    }
}
