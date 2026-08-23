package ui.fileSelector

import data.Message
import data.fileUtilities.DirectoryVideoScanner
import data.fileUtilities.FileUtilitiesDefault
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import ui.OperationCancelledException
import java.io.File
import java.nio.file.Files

class DefaultVideoFileSelectorTest {

    private val messages = Message().messages
    private val fakeUserNotifier = FakeUserNotifier()
    private val fileUtilities = FileUtilitiesDefault()

    @Test
    fun `test selecting individual files processes them directly`() {
        val tempDir = Files.createTempDirectory("fileSelectorTest").toFile()
        try {
            val file1 = File(tempDir, "video1.mp4").apply { writeText("data") }
            val fakeProvider = RawSelectionProvider { _, _ -> listOf(file1) }

            val selector = DefaultVideoFileSelector(
                userNotifier = fakeUserNotifier,
                fileUtilities = fileUtilities,
                messages = messages,
                rawSelectionProvider = fakeProvider
            )

            val result = selector.selectVideoFiles(ignoreSize = true)
            assertEquals(1, result.size)
            assertEquals(file1.absolutePath, result.first().absolutePath)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test selecting directories automatically triggers recursive scan`() {
        val tempDir = Files.createTempDirectory("dirSelectorTest").toFile()
        try {
            val dirA = File(tempDir, "a").apply { mkdirs() }
            val videoA = File(dirA, "videoA.mkv").apply { writeText("mkv content") }

            val fakeProvider = RawSelectionProvider { _, _ -> listOf(dirA) }
            val fakeScanner = object : DirectoryVideoScanner {
                override fun scanForVideoFiles(sources: Collection<File>): List<File> = listOf(videoA)
            }

            val selector = DefaultVideoFileSelector(
                userNotifier = fakeUserNotifier,
                fileUtilities = fileUtilities,
                messages = messages,
                directoryVideoScanner = fakeScanner,
                rawSelectionProvider = fakeProvider
            )

            val result = selector.selectVideoFiles(many = true, ignoreSize = true)
            assertEquals(1, result.size)
            assertEquals(videoA.absolutePath, result.first().absolutePath)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test selecting both files and directories combines results automatically`() {
        val tempDir = Files.createTempDirectory("mixedSelectorTest").toFile()
        try {
            val file1 = File(tempDir, "direct.mp4").apply { writeText("direct content") }
            val dirA = File(tempDir, "folder").apply { mkdirs() }
            val scannedVideo = File(dirA, "scanned.mkv").apply { writeText("scanned content") }

            val fakeProvider = RawSelectionProvider { _, _ -> listOf(file1, dirA) }
            val fakeScanner = object : DirectoryVideoScanner {
                override fun scanForVideoFiles(sources: Collection<File>): List<File> = listOf(scannedVideo)
            }

            val selector = DefaultVideoFileSelector(
                userNotifier = fakeUserNotifier,
                fileUtilities = fileUtilities,
                messages = messages,
                directoryVideoScanner = fakeScanner,
                rawSelectionProvider = fakeProvider
            )

            val result = selector.selectVideoFiles(many = true, ignoreSize = true)
            assertEquals(2, result.size)
            assertEquals(file1.absolutePath, result[0].absolutePath)
            assertEquals(scannedVideo.absolutePath, result[1].absolutePath)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test cancelling selection dialog throws OperationCancelledException`() {
        val cancellingProvider = RawSelectionProvider { _, _ ->
            throw OperationCancelledException("Cancelled")
        }

        val selector = DefaultVideoFileSelector(
            userNotifier = fakeUserNotifier,
            fileUtilities = fileUtilities,
            messages = messages,
            rawSelectionProvider = cancellingProvider
        )

        assertThrows(OperationCancelledException::class.java) {
            selector.selectVideoFiles()
        }
    }
}
