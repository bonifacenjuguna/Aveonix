package com.aveonix.core

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class CareTest {
    private val root: File = Files.createTempDirectory("care").toFile()
    private fun file(path: String, text: String, age: Long = 0) = File(root, path).apply {
        parentFile.mkdirs()
        writeText(text)
        setLastModified(System.currentTimeMillis() - age)
    }

    @Test fun keepsTheOldestAndIgnoresSameSizeDifferentContent() {
        val old = file("a/one.txt", "hello", 100_000)
        val copy = file("b/one copy.txt", "hello")
        file("b/other.txt", "world")
        val group = Care.duplicates(listOf(root)).single()
        assertEquals(old.path, group.original.path)
        assertEquals(listOf(copy.path), group.copies.map { it.path })
    }

    @Test fun findsClutterButSparesRecentAndTopLevel() {
        file("a/old.tmp", "x", 3L * 24 * 60 * 60 * 1000)
        file("a/new.tmp", "x")
        File(root, "Music").mkdirs()
        File(root, "a/empty").mkdirs()
        val junk = Care.junk(listOf(root), System.currentTimeMillis())
        assertEquals(listOf("old.tmp"), junk.getValue(Junk.TEMPORARY).map { File(it.path).name })
        assertEquals(listOf("empty"), junk.getValue(Junk.EMPTY_FOLDERS).map { File(it.path).name })
    }
}
