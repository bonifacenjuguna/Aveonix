package com.aveonix.core

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ZipsTest {
    private fun zip(folder: File, vararg names: String) = File(folder, "a.zip").also { file ->
        ZipOutputStream(file.outputStream()).use { out ->
            names.forEach { out.putNextEntry(ZipEntry(it)); out.write(1); out.closeEntry() }
        }
    }

    @Test fun extractsBesideTheArchive() {
        val folder = Files.createTempDirectory("zip").toFile()
        val made = Zips.extract(zip(folder, "in/one.txt"), { false }, {})
        assertEquals(File(folder, "a/in/one.txt").canonicalPath, made.single().canonicalPath)
    }

    @Test fun refusesEscapingNames() {
        val folder = Files.createTempDirectory("zip").toFile()
        val result = runCatching { Zips.extract(zip(folder, "../evil.txt"), { false }, {}) }
        assertEquals(true, result.isFailure)
        assertFalse(File(folder, "evil.txt").exists())
        assertFalse(File(folder, "a").exists())
    }
}
