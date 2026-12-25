package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HealingTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun halfCopyGoesAndHalfRenameComesBack() {
        File(temp.root, FileOps.PART).writeText("half")
        File(temp.root, FileOps.RENAME).writeText("only copy")
        Recovery.leftovers(temp.root).forEach { assertTrue(Recovery.repair(it)) }
        assertEquals(listOf("Recovered item"), temp.root.list().orEmpty().toList())
    }

    @Test fun journalSkipsRunningWork() {
        val journal = OpJournal(File(temp.root, "journal"))
        journal.begin("a")
        assertTrue(journal.interrupted().isEmpty())
        journal.end("a")
        assertTrue(journal.interrupted().isEmpty())
    }

    @Test fun failedSaveLeavesNothing() {
        val journal = OpJournal(File(temp.newFolder("state"), "journal"))
        val out = temp.newFolder("out")
        SafeSave.publish(out, "a.txt", journal) { it.writeText("half"); false }
        assertTrue(out.list().orEmpty().isEmpty())
        SafeSave.publish(out, "a.txt", journal) { it.writeText("done"); true }
        assertEquals(listOf("a.txt"), out.list().orEmpty().toList())
    }

    @Test fun stallNeedsTimeWithoutMovement() {
        val watch = StallWatch(1_000)
        assertFalse(watch.stalled(5, true, 0))
        assertFalse(watch.stalled(5, true, 500))
        assertTrue(watch.stalled(5, true, 1_500))
        assertFalse(watch.stalled(5, false, 9_000))
    }
}
