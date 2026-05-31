package data.fileUtilities

import java.nio.file.Files
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class FileUtilitiesTempSpaceTest {

    private val fileUtilities: FileUtilities = FileUtilitiesDefault()

    @Test
    fun testHasEnoughSpaceOnlyOutputSpace() {
        val tempFile = Files.createTempFile("resolver", ".mp4").toFile()
        try {
            // Checking with extremely small size should pass
            assertTrue(fileUtilities.hasEnoughSpace(10L, listOf(tempFile)))
            // Checking with huge size should fail
            assertFalse(fileUtilities.hasEnoughSpace(Long.MAX_VALUE, listOf(tempFile)))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun testHasEnoughSpaceWithTempSpace() {
        val tempFile = Files.createTempFile("resolver", ".mp4").toFile()
        try {
            // Extremely small temp space check should pass
            assertTrue(fileUtilities.hasEnoughSpace(10L, listOf(tempFile), requiredTempSpaceBytes = 10L))
            // Huge temp space check should fail even if output space is small
            assertFalse(fileUtilities.hasEnoughSpace(10L, listOf(tempFile), requiredTempSpaceBytes = Long.MAX_VALUE))
        } finally {
            tempFile.delete()
        }
    }
}
