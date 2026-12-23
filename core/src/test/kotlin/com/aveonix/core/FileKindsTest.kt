package com.aveonix.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindsTest {
    @Test fun recognisesFamiliesIgnoringCase() {
        assertEquals(FileKind.IMAGE, FileKinds.of("Photo.JPG"))
        assertEquals(FileKind.VIDEO, FileKinds.of("clip.mkv"))
        assertEquals(FileKind.AUDIO, FileKinds.of("song.opus"))
        assertEquals(FileKind.ARCHIVE, FileKinds.of("backup.tar.gz"))
        assertEquals(FileKind.APP, FileKinds.of("app.apk"))
    }

    @Test fun dotFilesAndBareNamesHaveNoExtension() {
        assertEquals("", FileKinds.extensionOf(".nomedia"))
        assertEquals("", FileKinds.extensionOf("README"))
        assertEquals("", FileKinds.extensionOf("trailing."))
        assertEquals(FileKind.OTHER, FileKinds.of("README"))
    }
}
