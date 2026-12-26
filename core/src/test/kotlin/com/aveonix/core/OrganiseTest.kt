package com.aveonix.core

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class OrganiseTest {
    @Test fun movesAndUndoes() {
        val dir = Files.createTempDirectory("o").toFile()
        File(dir, "a.jpg").writeText("123")
        File(dir, "b.crdownload").writeText("1")
        val moves = Organise.move(dir, Organise.plan(dir))
        assertEquals(1, moves.size)
        assertEquals(true, File(dir, "Images/a.jpg").isFile)
        assertEquals(4L, FolderSizes.scan(dir)!!.size)
        assertEquals(1, Organise.undo(moves))
        assertEquals(false, File(dir, "Images").exists())
    }
}
