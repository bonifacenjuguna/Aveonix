package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Test

class HeadingsTest {
    @Test fun lettersDigitsAndSigns() {
        assertEquals(listOf("A", "0 – 9", "#"), listOf("apple", "7up", "_x").map(Headings::letter))
    }

    @Test fun typesAndFolders() {
        assertEquals("PDF", Headings.type("pdf"))
        assertEquals("No extension", Headings.type(""))
        assertEquals("Folders", Headings.type("", folder = true))
    }

    @Test fun runsKeepTheOrder() {
        val names = listOf("apple", "avocado", "banana", "ant")
        val runs = Headings.runs(names, Headings::letter)
        assertEquals(listOf("A", "B", "A"), runs.map { it.first })
        assertEquals(names, runs.flatMap { it.second })
    }
}
