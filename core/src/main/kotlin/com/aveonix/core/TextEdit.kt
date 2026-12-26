package com.aveonix.core

import java.io.File
import java.io.FileOutputStream

object TextEdit {
    /** Writes beside the file, syncs, then renames over it, so a cut-off save leaves the original whole. */
    fun safeWrite(target: File, text: String) {
        val temp = File.createTempFile(".save", ".tmp", target.absoluteFile.parentFile)
        try {
            FileOutputStream(temp).use { it.write(text.toByteArray()); it.fd.sync() }
            check(temp.renameTo(target)) { "rename failed" }
        } finally {
            temp.delete()
        }
    }

    /** Strict UTF-8, or null: rewriting a file we misread would damage it. */
    fun decode(bytes: ByteArray): String? =
        runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes)).toString() }
            .getOrNull()?.takeUnless { '\u0000' in it }

    fun matches(text: String, query: String): List<Int> =
        if (query.isEmpty()) emptyList()
        else generateSequence(text.indexOf(query, 0, true).takeIf { it >= 0 }) { from ->
            text.indexOf(query, from + query.length, true).takeIf { it >= 0 }
        }.toList()

    fun lineStart(text: String, line: Int): Int {
        var at = 0
        repeat(line - 1) {
            val next = text.indexOf('\n', at)
            if (next < 0) return at
            at = next + 1
        }
        return at
    }

    /** Checks JSON and re-indents it, keeping key order and numbers exactly as written. */
    fun formatJson(text: String): Result<String> = runCatching { Json(text).run() }

    private class Json(val s: String) {
        var i = 0
        val out = StringBuilder()
        val token = Regex("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?|true|false|null")

        fun run(): String {
            value(0)
            space()
            if (i < s.length) fail("Extra text")
            return out.append('\n').toString()
        }

        fun fail(what: String): Nothing =
            throw IllegalArgumentException("$what on line ${s.take(i).count { it == '\n' } + 1}")

        fun space() { while (i < s.length && s[i] in " \t\r\n") i++ }

        fun eat(c: Char): Boolean {
            space()
            return (i < s.length && s[i] == c).also { if (it) i++ }
        }

        fun string() {
            if (!eat('"')) fail("Expected a quoted name")
            val from = i - 1
            while (i < s.length && s[i] != '"') {
                if (s[i] < ' ') fail("Unfinished string")
                if (s[i] == '\\') {
                    val next = s.getOrNull(++i) ?: fail("Unfinished string")
                    if (next == 'u') {
                        if (s.length < i + 5 || s.substring(i + 1, i + 5).toIntOrNull(16) == null) fail("Bad escape")
                        i += 4
                    } else if (next !in "\"\\/bfnrt") fail("Bad escape")
                }
                i++
            }
            if (i >= s.length) fail("Unfinished string")
            out.append(s, from, ++i)
        }

        fun value(depth: Int) {
            if (depth > 200) fail("Nested too deeply")
            space()
            val open = s.getOrNull(i) ?: fail("Missing value")
            if (open == '{' || open == '[') {
                val close = if (open == '{') '}' else ']'
                i++
                out.append(open)
                if (eat(close)) { out.append(close); return }
                do {
                    out.append('\n').append("  ".repeat(depth + 1))
                    if (open == '{') {
                        string()
                        if (!eat(':')) fail("Expected :")
                        out.append(": ")
                    }
                    value(depth + 1)
                    val more = eat(',')
                    if (more) out.append(',')
                } while (more)
                if (!eat(close)) fail("Expected , or $close")
                out.append('\n').append("  ".repeat(depth)).append(close)
            } else if (open == '"') string()
            else {
                val found = token.matchAt(s, i) ?: fail("Unexpected character")
                out.append(found.value)
                i += found.value.length
            }
        }
    }
}
