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
    fun `test selection mode FILES delegates to internal file selector`() {
        val tempDir = Files.createTempDirectory("fileSelectorTest").toFile()
        try {
            val file1 = File(tempDir, "video1.mp4").apply { writeText("data") }
            val fakeFileSelector = object : VideoFileSelector {
                override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> {
                    return listOf(file1)
                }
            }

            val fakePrompt = object : SelectionSourcePrompt {
                override fun promptSelectionSource(): SelectionSourceType = SelectionSourceType.FILES
            }

            val selector = DefaultVideoFileSelector(
                userNotifier = fakeUserNotifier,
                fileUtilities = fileUtilities,
                messages = messages,
                fileSelector = fakeFileSelector,
                selectionSourcePrompt = fakePrompt
            )

            val result = selector.selectVideoFiles()
            assertEquals(1, result.size)
            assertEquals(file1.absolutePath, result.first().absolutePath)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test selection mode DIRECTORIES scans directories and returns discovered videos`() {
        val tempDir = Files.createTempDirectory("dirSelectorTest").toFile()
        try {
            val dirA = File(tempDir, "a").apply { mkdirs() }
            val videoA = File(dirA, "videoA.mkv").apply { writeText("mkv content") }

            val fakeDirectorySelector = object : DirectorySelector {
                override fun selectDirectories(many: Boolean): List<File> = listOf(dirA)
            }

            val fakeScanner = object : DirectoryVideoScanner {
                override fun scanForVideoFiles(sources: Collection<File>): List<File> = listOf(videoA)
            }

            val fakePrompt = object : SelectionSourcePrompt {
                override fun promptSelectionSource(): SelectionSourceType = SelectionSourceType.DIRECTORIES
            }

            val selector = DefaultVideoFileSelector(
                userNotifier = fakeUserNotifier,
                fileUtilities = fileUtilities,
                messages = messages,
                directorySelector = fakeDirectorySelector,
                directoryVideoScanner = fakeScanner,
                selectionSourcePrompt = fakePrompt
            )

            val result = selector.selectVideoFiles(many = true, ignoreSize = true)
            assertEquals(1, result.size)
            assertEquals(videoA.absolutePath, result.first().absolutePath)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test prompt cancellation throws OperationCancelledException`() {
        val cancellingPrompt = object : SelectionSourcePrompt {
            override fun promptSelectionSource(): SelectionSourceType {
                throw OperationCancelledException("Cancelled")
            }
        }

        val selector = DefaultVideoFileSelector(
            userNotifier = fakeUserNotifier,
            fileUtilities = fileUtilities,
            messages = messages,
            selectionSourcePrompt = cancellingPrompt
        )

        assertThrows(OperationCancelledException::class.java) {
            selector.selectVideoFiles()
        }
    }
}
