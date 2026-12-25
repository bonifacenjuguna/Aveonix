package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitlesTest {
    @Test fun readsSrtWithMarkup() {
        val cues = Subtitles.parse("1\r\n00:00:01,000 --> 00:00:02,500\r\n<i>Hello</i>\r\nthere\r\n\r\n")
        assertEquals(listOf(Cue(1000, 2500, "Hello\nthere")), cues)
    }

    @Test fun readsVttWithoutHours() {
        val cues = Subtitles.parse("WEBVTT\n\n01:02.500 --> 01:04.000 align:start\nHi")
        assertEquals(listOf(Cue(62500, 64000, "Hi")), cues)
    }

    @Test fun showsOnlyWhatIsCurrent() {
        val cues = listOf(Cue(0, 1000, "a"), Cue(500, 1500, "b"))
        assertEquals("a\nb", Subtitles.textAt(cues, 600))
        assertEquals("b", Subtitles.textAt(cues, 1000))
        assertEquals("", Subtitles.textAt(cues, 2000))
    }
}
