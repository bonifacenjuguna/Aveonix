package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FolderReaderTest {
    @get:Rule val temp = TemporaryFolder()

    private fun entries(result: FolderResult) = (result as FolderResult.Success).entries

    @Test fun foldersComeFirstThenFilesInNaturalOrder() {
        temp.newFile("b10.txt")
        temp.newFile("b2.txt")
        temp.newFolder("zeta")
        temp.newFolder("Alpha")
        val names = entries(FolderReader.read(temp.root)).map { it.name }
        assertEquals(listOf("Alpha", "zeta", "b2.txt", "b10.txt"), names)
    }

    @Test fun hiddenItemsAreLeftOutUnlessAsked() {
        temp.newFile(".secret")
        val folder = temp.newFolder("music")
        File(folder, ".nomedia").writeText("")
        File(folder, "a.mp3").writeText("abc")

        val visible = entries(FolderReader.read(temp.root))
        assertEquals(listOf("music"), visible.map { it.name })
        assertEquals(1, visible.single().childCount)
        assertEquals(2, entries(FolderReader.read(temp.root, showHidden = true)).size)
    }

    @Test fun fileSizeIsReported() {
        temp.newFile("a.bin").writeText("12345")
        assertEquals(5L, entries(FolderReader.read(temp.root)).single().size)
    }

    @Test fun missingAndWrongTypeAreExplained() {
        val file = temp.newFile("a.txt")
        assertEquals(FolderResult.Failure(ReadProblem.NOT_A_FOLDER), FolderReader.read(file))
        assertEquals(
            FolderResult.Failure(ReadProblem.MISSING),
            FolderReader.read(File(temp.root, "gone")),
        )
    }
}
