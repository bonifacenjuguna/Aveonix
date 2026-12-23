package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FolderStackTest {
    private val root = FolderStack.at("/s")

    @Test fun openAndUpReturnToTheSamePlace() {
        val deep = root.open("/s/a").open("/s/a/b")
        assertEquals(3, deep.depth)
        assertEquals("/s/a", deep.up().current.path)
    }

    @Test fun rootCannotBeLeft() {
        assertFalse(root.canGoUp)
        assertEquals(root, root.up())
    }

    @Test fun openingTheCurrentFolderTwiceDoesNothing() {
        val once = root.open("/s/a")
        assertEquals(once, once.open("/s/a"))
    }

    @Test fun breadcrumbJumpTrimsTheStack() {
        val deep = root.open("/s/a").open("/s/a/b")
        assertEquals(root, deep.jumpTo(0))
        assertEquals(deep, deep.jumpTo(9))
    }

    @Test fun originStaysOnScreen() {
        val level = root.open("/s/a", originX = -1f, originY = 4f).current
        assertEquals(0f, level.originX, 0f)
        assertEquals(1f, level.originY, 0f)
    }
}
