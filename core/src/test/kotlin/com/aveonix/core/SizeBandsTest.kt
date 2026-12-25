package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SizeBandsTest {
    private val mb = 1024L * 1024L

    @Test
    fun edgesStartTheNextGroup() {
        assertEquals("Under 1 MB", SizeBands.label(mb - 1))
        assertEquals("1 – 10 MB", SizeBands.label(mb))
        assertEquals("50 – 100 MB", SizeBands.label(100 * mb - 1))
        assertEquals("1 GB and over", SizeBands.label(1024 * mb))
    }
}
