package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FormatTest {
    private fun size(bytes: Long) = Format.size(bytes, Locale.US)

    @Test fun sizesReadNaturally() {
        assertEquals("0 B", size(0))
        assertEquals("1023 B", size(1023))
        assertEquals("1 KB", size(1024))
        assertEquals("1.5 KB", size(1536))
        assertEquals("128 MB", size(128L * 1024 * 1024))
    }

    @Test fun neverPrints1024OfASmallerUnit() {
        assertEquals("1 MB", size(1024L * 1024 - 1))
    }
}
