package com.aveonix.core

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultBoxTest {
    private val root = Files.createTempDirectory("vault").toFile()
    private val inside = File(root, "vault")
    private val key = VaultCrypto.newKey()

    private fun file(name: String, size: Int) = File(root, name).apply { writeBytes(ByteArray(size) { (it % 251).toByte() }) }

    @Test fun inAndOutKeepsEveryByte() {
        for (size in listOf(0, 1, 65536, 65537, 300_000)) {
            val source = file("f$size.bin", size)
            val bytes = source.readBytes()
            val box = VaultBox(inside, key)
            assertTrue(box.add(source, byteArrayOf(1, 2)))
            assertFalse(source.exists())
            val item = box.items().single()
            assertArrayEquals(byteArrayOf(1, 2), box.thumbnail(item))
            val out = box.moveOut(item, root)
            assertArrayEquals(bytes, out.readBytes())
            assertTrue(box.items().isEmpty())
        }
    }

    @Test fun nothingIsOverwritten() {
        val box = VaultBox(inside, key)
        box.add(file("a.txt", 10), null)
        val other = file("a.txt", 20)
        val out = box.moveOut(box.items().single(), root)
        assertFalse(out == other)
        assertEquals(20L, other.length())
    }

    @Test fun cancelLeavesTheOriginal() {
        val source = file("big.bin", 500_000)
        val box = VaultBox(inside, key)
        assertThrows(VaultCancelled::class.java) { box.add(source, null, { true }) }
        assertEquals(500_000L, source.length())
        assertTrue(inside.listFiles()!!.isEmpty())
    }

    @Test fun changedOrCutFilesAreRefused() {
        val sealed = VaultCrypto.seal(ByteArray(200_000), key)
        val changed = sealed.copyOf().also { it[100] = (it[100] + 1).toByte() }
        assertThrows(IOException::class.java) { VaultCrypto.open(changed, key) }
        assertThrows(IOException::class.java) { VaultCrypto.open(sealed.copyOf(70_000), key) }
    }

    @Test fun aWrongKeyNeverWipesTheList() {
        VaultBox(inside, key).add(file("a.txt", 10), null)
        val other = VaultBox(inside, VaultCrypto.newKey())
        assertThrows(IOException::class.java) { other.delete(setOf("x")) }
        assertEquals(1, VaultBox(inside, key).items().size)
    }

    @Test fun passwordUnlocksTheKey() {
        val salt = VaultSecret.salt()
        val wrapped = VaultCrypto.wrap(key, "1234", salt)
        assertArrayEquals(key, VaultCrypto.unwrap(wrapped, "1234", salt))
        assertNull(VaultCrypto.unwrap(wrapped, "1235", salt))
    }
}
