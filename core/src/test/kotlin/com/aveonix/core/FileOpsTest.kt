package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileOpsTest {
    @get:Rule val temp = TemporaryFolder()

    private fun file(path: String, text: String = "x") = File(temp.root, path).apply {
        parentFile?.mkdirs()
        writeText(text)
    }

    private fun dir(path: String) = File(temp.root, path).apply { mkdirs() }

    private fun names(folder: File) = folder.list().orEmpty().sorted()

    @Test fun namesAreValidated() {
        assertEquals(NameProblem.EMPTY, FileNames.problem("  "))
        assertEquals(NameProblem.RESERVED, FileNames.problem(".."))
        assertEquals(NameProblem.BAD_CHARACTER, FileNames.problem("a/b"))
        assertEquals(NameProblem.TOO_LONG, FileNames.problem("a".repeat(256)))
        assertNull(FileNames.problem("Holiday 2026.jpg"))
    }

    @Test fun createFolderRefusesATakenName() {
        assertEquals(1, FileOps.createFolder(temp.root, "new").done)
        assertEquals(OpProblem.NAME_TAKEN, FileOps.createFolder(temp.root, "new").problem)
    }

    @Test fun renameNeverOverwrites() {
        val a = file("a.txt", "first")
        val b = file("b.txt", "second")
        assertEquals(OpProblem.NAME_TAKEN, FileOps.rename(a, "b.txt").problem)
        assertEquals("first", a.readText())
        assertEquals("second", b.readText())
    }

    @Test fun renameCanChangeOnlyTheCase() {
        assertEquals(1, FileOps.rename(file("photo.jpg"), "Photo.jpg").done)
        assertEquals(listOf("Photo.jpg"), names(temp.root))
    }

    @Test fun copyKeepsBothWhenTheNameIsTaken() {
        val source = file("a.txt", "new")
        val into = dir("into")
        file("into/a.txt", "old")
        val report = FileOps.transfer(listOf(source), into, move = false)
        assertEquals(1, report.done)
        assertEquals(1, report.renamed)
        assertEquals(listOf("a (1).txt", "a.txt"), names(into))
        assertEquals("old", File(into, "a.txt").readText())
        assertTrue(source.exists())
    }

    @Test fun copyTakesAWholeFolderAndReportsProgress() {
        file("trip/day1/a.txt", "123")
        file("trip/b.txt", "45")
        val into = dir("into")
        var last = 0L to 0L
        FileOps.transfer(listOf(dir("trip")), into, move = false, onProgress = { c, t -> last = c to t })
        assertEquals("123", File(into, "trip/day1/a.txt").readText())
        assertEquals(5L to 5L, last)
        assertEquals(listOf("trip"), names(into))
    }

    @Test fun moveRemovesTheSource() {
        val source = file("a.txt")
        val into = dir("into")
        assertEquals(1, FileOps.transfer(listOf(source), into, move = true).done)
        assertFalse(source.exists())
        assertEquals(listOf("a.txt"), names(into))
    }

    @Test fun movingIntoTheSameFolderDoesNothing() {
        val report = FileOps.transfer(listOf(file("a.txt")), temp.root, move = true)
        assertEquals(1, report.skipped)
        assertEquals(listOf("a.txt"), names(temp.root))
    }

    @Test fun aFolderCannotGoInsideItself() {
        val outer = dir("outer")
        val inner = dir("outer/inner")
        val report = FileOps.transfer(listOf(outer), inner, move = true)
        assertEquals(OpProblem.INTO_ITSELF, report.problem)
        assertTrue(inner.isDirectory)
    }

    @Test fun cancellingLeavesNoHalfCopy() {
        val source = file("big.bin", "a".repeat(1_000_000))
        val into = dir("into")
        var checks = 0
        val report = FileOps.transfer(listOf(source), into, move = true, isCancelled = { ++checks > 3 })
        // A move inside one volume is a rename and finishes at once, so test the copy path.
        val copy = dir("copy")
        checks = 0
        val cancelled = FileOps.transfer(listOf(File(into, "big.bin")), copy, move = false, isCancelled = { ++checks > 3 })
        assertEquals(1, report.done)
        assertTrue(cancelled.cancelled)
        assertEquals(emptyList<String>(), names(copy))
    }

    @Test fun deleteRemovesTreesAndListsFiles() {
        file("gone/a.txt")
        file("gone/deep/b.txt")
        val report = FileOps.delete(listOf(dir("gone")))
        assertEquals(1, report.done)
        assertEquals(2, report.touched.size)
        assertEquals(emptyList<String>(), names(temp.root))
    }
}
