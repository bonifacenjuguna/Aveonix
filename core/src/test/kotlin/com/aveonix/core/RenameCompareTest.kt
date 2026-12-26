package com.aveonix.core

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class RenameCompareTest {
    private fun folder() = Files.createTempDirectory("t").toFile()
    private fun file(dir: File, name: String, text: String = name) = File(dir, name).apply { writeText(text) }

    @Test fun rulesKeepTheExtension() {
        val rule = RenameRule(find = "img", replace = "Trip", number = Place.AFTER, digits = 3)
        assertEquals("Trip_a 002.jpg", BatchRename.name("IMG_a.jpg", false, 0, 1, rule))
    }

    @Test fun takenNamesAreNotOverwritten() {
        val dir = folder()
        file(dir, "b.txt")
        val plan = BatchRename.plan(listOf(file(dir, "a.txt")), RenameRule(base = "b"))
        assertEquals(RenameState.TAKEN, plan.single().state)
    }

    @Test fun namesCanSwap() {
        val dir = folder()
        val a = file(dir, "a")
        val b = file(dir, "b")
        assertEquals(2, BatchRename.apply(listOf(a to b, b to a)).size)
        assertEquals("b", a.readText())
        assertEquals("a", b.readText())
    }

    @Test fun findsTheFirstDifference() {
        val dir = folder()
        val result = Compare.files(file(dir, "a", "hello"), file(dir, "b", "help!!"))!!
        assertEquals(3L, result.firstDifference)
        assertEquals(3L, result.differing)
    }
}
