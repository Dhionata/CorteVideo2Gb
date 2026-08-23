package data.fileUtilities

import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class SystemFileOpenerTest {

    @Test
    fun testOpenNonExistingFileDoesNotThrow() {
        val nonExisting = File("non_existing_file_987654321.tmp")
        assertDoesNotThrow {
            SystemFileOpener.open(nonExisting)
        }
    }

    @Test
    fun testOpenExistingFileDoesNotThrow() {
        val tempFile = Files.createTempFile("systemFileOpenerTest", ".txt").toFile()
        try {
            assertDoesNotThrow {
                SystemFileOpener.open(tempFile)
            }
        } finally {
            tempFile.delete()
        }
    }
}
