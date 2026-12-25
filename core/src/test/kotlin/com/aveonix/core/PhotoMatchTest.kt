package com.aveonix.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoMatchTest {
    private fun picture(pixel: (Int, Int) -> Int) = IntArray(PhotoMatch.SIDE * PhotoMatch.SIDE) {
        val v = pixel(it % PhotoMatch.SIDE, it / PhotoMatch.SIDE).coerceIn(0, 255)
        (v shl 16) or (v shl 8) or v
    }

    @Test fun flatPicturesAreNotMatched() {
        assertNull(PhotoMatch.mark(picture { _, _ -> 250 }, 100, 100))
    }

    @Test fun aSlightlyBrighterCopyMatchesAndAnotherPictureDoesNot() {
        val a = PhotoMatch.mark(picture { x, y -> x + y / 2 }, 400, 300)!!
        val brighter = PhotoMatch.mark(picture { x, y -> x + y / 2 + 5 }, 400, 300)!!
        val other = PhotoMatch.mark(picture { x, y -> if ((x / 16 + y / 16) % 2 == 0) 30 else 220 }, 400, 300)!!
        assertTrue(PhotoMatch.alike(a, brighter))
        assertFalse(PhotoMatch.alike(a, other))
    }
}
