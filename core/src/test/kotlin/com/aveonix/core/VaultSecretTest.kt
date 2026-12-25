package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultSecretTest {
    @Test fun lengthIsTheOnlyRule() {
        assertTrue(VaultSecret.fits("1234"))
        assertTrue(VaultSecret.fits("a".repeat(32)))
        assertFalse(VaultSecret.fits("123"))
        assertFalse(VaultSecret.fits("a".repeat(33)))
    }

    @Test fun onlyTheSamePasswordMatches() {
        val salt = VaultSecret.salt()
        val kept = VaultSecret.hash("Secret#12", salt)
        assertTrue(VaultSecret.matches("Secret#12", salt, kept))
        assertFalse(VaultSecret.matches("secret#12", salt, kept))
    }

    @Test fun wrongTriesSlowDown() {
        assertEquals(0, VaultSecret.waitSeconds(4))
        assertEquals(30, VaultSecret.waitSeconds(5))
        assertEquals(60, VaultSecret.waitSeconds(6))
        assertEquals(900, VaultSecret.waitSeconds(50))
    }
}
