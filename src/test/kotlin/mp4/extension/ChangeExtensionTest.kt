package mp4.extension

import java.io.File
import java.nio.file.Files
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow

class ChangeExtensionTest {

    private val changeExtension: ChangeExtension = ChangeExtensionDefault()
    private val fileMKV: File = File("src/test/resources/test.mkv")

    @Test
    fun testChangeExtension() {
        assertDoesNotThrow {
            changeExtension.changeExtension(fileMKV)
        }
    }

    @Test
    fun testChangeExtension_successfulRename() {
        val tempDir = Files.createTempDirectory("changeExtTest").toFile()
        try {
            val sourceFile = File(tempDir, "video.mkv")
            sourceFile.writeText("sample video data")

            val result = changeExtension.changeExtension(sourceFile)
            assertTrue(result)

            val expectedFile = File(tempDir, "video.mp4")
            assertTrue(expectedFile.exists())
            assertEquals("sample video data", expectedFile.readText())
            assertFalse(sourceFile.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun testChangeExtension_whenTargetAlreadyExists_returnsFalseWithoutOverwriting() {
        val tempDir = Files.createTempDirectory("changeExtTestConflict").toFile()
        try {
            val sourceFile = File(tempDir, "video.mkv")
            sourceFile.writeText("new video data")

            val existingTarget = File(tempDir, "video.mp4")
            existingTarget.writeText("original critical data")

            val result = changeExtension.changeExtension(sourceFile)
            assertFalse(result)

            // Ensure destination was NOT overwritten
            assertTrue(existingTarget.exists())
            assertEquals("original critical data", existingTarget.readText())
            assertTrue(sourceFile.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun testChangeExtension_alreadyMp4_returnsTrue() {
        val tempDir = Files.createTempDirectory("changeExtTestSame").toFile()
        try {
            val sourceFile = File(tempDir, "video.mp4")
            sourceFile.writeText("video content")

            val result = changeExtension.changeExtension(sourceFile)
            assertTrue(result)
            assertTrue(sourceFile.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun testChangeExtension_nonExistingFile_returnsFalse() {
        val nonExisting = File("non_existing_path_12345.mkv")
        val result = changeExtension.changeExtension(nonExisting)
        assertFalse(result)
    }
}
