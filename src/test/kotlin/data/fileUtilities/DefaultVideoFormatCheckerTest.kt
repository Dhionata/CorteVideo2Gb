package data.fileUtilities

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class DefaultVideoFormatCheckerTest {

    private val formatChecker = DefaultVideoFormatChecker()

    @Test
    fun `test recognizes all supported video extensions with content`() {
        val tempDir = Files.createTempDirectory("videoFormatTest").toFile()
        try {
            val supportedExtensions = formatChecker.getSupportedExtensions()
            for (ext in supportedExtensions) {
                val videoFile = File(tempDir, "sample.$ext").apply {
                    writeText("dummy video content")
                }
                assertTrue(formatChecker.isSupportedVideoFile(videoFile), "Expected .$ext to be recognized as supported")

                val upperFile = File(tempDir, "sample_upper.${ext.uppercase()}").apply {
                    writeText("dummy video content")
                }
                assertTrue(formatChecker.isSupportedVideoFile(upperFile), "Expected uppercase .${ext.uppercase()} to be recognized")
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test rejects non-video files and non-existing files`() {
        val tempDir = Files.createTempDirectory("videoFormatRejectTest").toFile()
        try {
            val txtFile = File(tempDir, "document.txt").apply { writeText("hello") }
            val srtFile = File(tempDir, "subtitles.srt").apply { writeText("1\n00:00 -> 00:01\nHi") }
            val jpgFile = File(tempDir, "image.jpg").apply { writeText("image data") }
            val emptyMp4 = File(tempDir, "empty.mp4").apply { createNewFile() }
            val nonExistent = File(tempDir, "does_not_exist.mp4")

            assertFalse(formatChecker.isSupportedVideoFile(txtFile))
            assertFalse(formatChecker.isSupportedVideoFile(srtFile))
            assertFalse(formatChecker.isSupportedVideoFile(jpgFile))
            assertFalse(formatChecker.isSupportedVideoFile(emptyMp4))
            assertFalse(formatChecker.isSupportedVideoFile(nonExistent))
            assertFalse(formatChecker.isSupportedVideoFile(tempDir))
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
