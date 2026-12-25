package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TrashTest {
    private val day = 86_400_000L
    private val entry = Trashed(File("box"), File("item"), File("from"), at = 0)

    @Test fun countsWholeDaysUp() {
        assertEquals(30, Trash.daysLeft(entry, 30, 0))
        assertEquals(1, Trash.daysLeft(entry, 30, 30 * day - 1))
        assertEquals(0, Trash.daysLeft(entry, 30, 31 * day))
    }

    @Test fun expiresAtTheDeadline() {
        assertFalse(Trash.expired(entry, 1, day - 1))
        assertTrue(Trash.expired(entry, 1, day))
    }

    @Test fun daysStayWithinLimits() {
        assertEquals(1, Trash.daysLeft(entry, 0, 0))
        assertEquals(90, Trash.daysLeft(entry, 500, 0))
    }
}
