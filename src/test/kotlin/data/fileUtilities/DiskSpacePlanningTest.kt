package data.fileUtilities

import java.io.File
import java.nio.file.Files
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DiskSpacePlanningTest {
    @Test
    fun estimatorsUseExpectedMultipliers() {
        val file1 = Files.createTempFile("a", ".mp4").toFile().apply { writeBytes(ByteArray(10)) }
        val file2 = Files.createTempFile("b", ".mp4").toFile().apply { writeBytes(ByteArray(20)) }

        assertEquals(60L, RequiredSpaceEstimator.cut(listOf(file1, file2)))
        assertEquals(30L, RequiredSpaceEstimator.merge(listOf(file1), listOf(file2)))
        assertEquals(90L, RequiredSpaceEstimator.join(listOf(file1, file2)))
        assertEquals(60L, RequiredSpaceEstimator.audioAdjustment(listOf(file1, file2)))
        assertEquals(75L, RequiredSpaceEstimator.hdrConversion(listOf(file1, file2)))
    }

    @Test
    fun outputPathResolverReturnsPositiveUsableSpace() {
        val tempFile = Files.createTempFile("resolver", ".mp4").toFile()

        assertTrue(OutputPathResolver.usableSpaceFor(tempFile) > 0)
        assertTrue(OutputPathResolver.minimumUsableSpace(listOf(tempFile, File("another.mp4"))) > 0)
    }
}
