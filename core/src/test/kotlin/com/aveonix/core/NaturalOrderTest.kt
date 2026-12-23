package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NaturalOrderTest {
    @Test fun numbersSortByValue() {
        val sorted = listOf("track 10", "track 2", "track 1").sortedWith(NaturalOrder)
        assertEquals(listOf("track 1", "track 2", "track 10"), sorted)
    }

    @Test fun caseIsIgnored() {
        assertEquals(listOf("apple", "Banana", "cherry"), listOf("cherry", "Banana", "apple").sortedWith(NaturalOrder))
    }

    @Test fun veryLongNumbersDoNotOverflow() {
        assertTrue(NaturalOrder.compare("IMG_99999999999999999999", "IMG_100000000000000000000") < 0)
    }

    @Test fun differentTextIsNeverEqual() {
        assertTrue(NaturalOrder.compare("a01", "a1") != 0)
        assertEquals(0, NaturalOrder.compare("a1", "a1"))
    }
}
