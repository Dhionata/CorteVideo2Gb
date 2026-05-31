package video.reencode.hdr.converter

import data.fileUtilities.FileUtilities
import java.io.File
import java.nio.file.Files
import java.util.*
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import video.reencode.hdr.HdrType
import video.reencode.hdr.detector.HdrDetector

class DolbyVisionConversionRunnerTest {

    private class FakeConverter(
        override val outputSpaceMultiplier: Double,
        override val tempSpaceMultiplier: Double,
    ) : DolbyVisionConverter {
        var verifyCalled = false
        var convertCalled = false

        override fun verifyDependencies(userNotifier: ui.userNotifier.UserNotifier) {
            verifyCalled = true
        }

        override fun convert(videoFile: File, userNotifier: ui.userNotifier.UserNotifier, messages: ResourceBundle) {
            convertCalled = true
        }
    }

    private class FakeHdrDetector(private val result: HdrType) : HdrDetector {
        override fun detectHdrType(file: File): HdrType = result
    }

    private class RecordingFileUtilities : FileUtilities {
        var checkedRequiredSpace: Long? = null
        var checkedRequiredTempSpace: Long? = null
        var enoughSpaceToReturn = true

        override fun generateUniqueFileName(file: File): File = file
        override fun clearDirectory(directory: File) {}
        override fun openOnExit(file: File) {}
        override fun areItEmpty(file: File): Boolean = false
        override fun prepareOutputDirectory(inputFile: File): File = inputFile

        override fun hasEnoughSpace(
            requiredSpaceBytes: Long,
            files: Collection<File>,
            requiredTempSpaceBytes: Long,
        ): Boolean {
            checkedRequiredSpace = requiredSpaceBytes
            checkedRequiredTempSpace = requiredTempSpaceBytes
            return enoughSpaceToReturn
        }
    }

    @Test
    fun testConversionRunnerAsksForCorrectSpace() {
        val tempFile = Files.createTempFile("runnertest", ".mp4").toFile().apply {
            writeBytes(ByteArray(100)) // 100 bytes size
        }

        try {
            val fileUtilities = RecordingFileUtilities()
            val runner = DolbyVisionConversionRunner(
                hdrDetector = FakeHdrDetector(HdrType.DOLBY_VISION),
                fileUtilities = fileUtilities
            )

            val converter = FakeConverter(outputSpaceMultiplier = 1.2, tempSpaceMultiplier = 0.5)
            val notifier = FakeUserNotifier()
            val bundle = ResourceBundle.getBundle("messages", Locale.US)

            runner.runConversion(
                videoFiles = listOf(tempFile),
                converter = converter,
                displayName = "Test Converter",
                userNotifier = notifier,
                messages = bundle
            )

            // Multipliers: output = 1.2 * 100 = 120, temp = 0.5 * 100 = 50
            assertEquals(120L, fileUtilities.checkedRequiredSpace)
            assertEquals(50L, fileUtilities.checkedRequiredTempSpace)
            assertTrue(converter.convertCalled)
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun testConversionRunnerFailsWhenSpaceInsufficient() {
        val tempFile = Files.createTempFile("runnertest", ".mp4").toFile().apply {
            writeBytes(ByteArray(100))
        }

        try {
            val fileUtilities = RecordingFileUtilities().apply {
                enoughSpaceToReturn = false
            }
            val runner = DolbyVisionConversionRunner(
                hdrDetector = FakeHdrDetector(HdrType.DOLBY_VISION),
                fileUtilities = fileUtilities
            )

            val converter = FakeConverter(outputSpaceMultiplier = 1.2, tempSpaceMultiplier = 0.5)
            val notifier = FakeUserNotifier()
            val bundle = ResourceBundle.getBundle("messages", Locale.US)

            runner.runConversion(
                videoFiles = listOf(tempFile),
                converter = converter,
                displayName = "Test Converter",
                userNotifier = notifier,
                messages = bundle
            )

            assertFalse(converter.convertCalled)
        } finally {
            tempFile.delete()
        }
    }
}
