package com.aveonix.core

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class TextEditTest {
    @Test fun json() {
        assertEquals("{\n  \"b\": 1.50,\n  \"a\": []\n}\n", TextEdit.formatJson("{\"b\":1.50,\"a\":[ ]}").getOrThrow())
        assertTrue(TextEdit.formatJson("{\n\"a\":1,}").exceptionOrNull()!!.message!!.endsWith("line 2"))
    }

    @Test fun findLinesAndDecode() {
        assertEquals(listOf(0, 2), TextEdit.matches("aAaA", "aa"))
        assertEquals(4, TextEdit.lineStart("a\nb\nc", 9))
        assertNull(TextEdit.decode(byteArrayOf(-1, -2)))
    }

    @Test fun safeWriteReplaces() {
        val file = File.createTempFile("text", ".txt").apply { writeText("old") }
        TextEdit.safeWrite(file, "new")
        assertEquals("new", file.readText())
        file.delete()
    }
}
