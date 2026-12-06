package download.m3u8

import ApplicationDependencies
import data.Message
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.timeCalculator.DefaultTimeCalculator
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import support.RecordingCommandRunner
import ui.OperationCancelledException
import ui.fileSelector.VideoFileSelector
import java.io.File
import java.nio.file.Files

class DownloadM3u8CommandTest {
    private val messages = Message().messages

    private val unusedFileSelector = object : VideoFileSelector {
        override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> = throw AssertionError("File selector should not be called for M3U8 URL downloads")

        override fun selectSubtitleFile(): File = throw AssertionError("Subtitle selector should not be called for M3U8 URL downloads")
    }

    @Test
    fun executeDownloadsSingleUrlOpensFileOnExitAndShowsSuccessInfo() {
        val tempDir = Files.createTempDirectory("m3u8-cmd-single").toFile()
        val outputFile = File(tempDir, "clip.mp4").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val openedTargets = mutableListOf<File>()
        val fileUtilities = trackingFileUtilities(openedTargets)
        val userNotifier = FakeUserNotifier()
        val dependencies = ApplicationDependencies(
            userNotifier = userNotifier,
            commandRunner = RecordingCommandRunner(),
            fileUtilities = fileUtilities,
            timeCalculator = DefaultTimeCalculator(),
            messages = messages,
        )

        val command = DownloadM3u8Command(
            inputProviderOverride = {
                M3u8DownloadRequest(
                    urls = listOf("https://cdn.example.com/clip.m3u8"),
                    outputDirectory = tempDir,
                )
            },
            downloaderOverride = object : M3u8Downloader {
                override fun download(request: M3u8DownloadRequest): List<File> = listOf(outputFile)
            },
        )

        command.execute(dependencies, unusedFileSelector, fileUtilities, userNotifier, messages)

        assertEquals(listOf(outputFile), openedTargets)
        assertEquals(1, userNotifier.infoMessages.size)
        assertTrue(userNotifier.infoMessages.first().contains("1"))
        assertTrue(userNotifier.errorMessages.isEmpty())
    }

    @Test
    fun executeDownloadsMultipleUrlsOpensDirectoryOnExit() {
        val tempDir = Files.createTempDirectory("m3u8-cmd-multi").toFile()
        val file1 = File(tempDir, "ep1.mkv").apply { writeBytes(byteArrayOf(1)) }
        val file2 = File(tempDir, "ep2.mkv").apply { writeBytes(byteArrayOf(2)) }
        val openedTargets = mutableListOf<File>()
        val fileUtilities = trackingFileUtilities(openedTargets)
        val userNotifier = FakeUserNotifier()
        val dependencies = ApplicationDependencies(
            userNotifier = userNotifier,
            commandRunner = RecordingCommandRunner(),
            fileUtilities = fileUtilities,
            timeCalculator = DefaultTimeCalculator(),
            messages = messages,
        )

        val command = DownloadM3u8Command(
            inputProviderOverride = {
                M3u8DownloadRequest(
                    urls = listOf("https://cdn.example.com/1.m3u8", "https://cdn.example.com/2.m3u8"),
                    outputDirectory = tempDir,
                    outputFormat = M3u8OutputFormat.MKV,
                )
            },
            downloaderOverride = object : M3u8Downloader {
                override fun download(request: M3u8DownloadRequest): List<File> = listOf(file1, file2)
            },
        )

        command.execute(dependencies, unusedFileSelector, fileUtilities, userNotifier, messages)

        assertEquals(listOf(tempDir), openedTargets)
        assertEquals(1, userNotifier.infoMessages.size)
        assertTrue(userNotifier.infoMessages.first().contains("2"))
    }

    @Test
    fun executeReportsErrorsViaNotifierAndPropagatesCancellation() {
        val tempDir = Files.createTempDirectory("m3u8-cmd-err").toFile()
        val fileUtilities = FileUtilitiesDefault()
        val userNotifier = FakeUserNotifier()
        val dependencies = ApplicationDependencies(
            userNotifier = userNotifier,
            commandRunner = RecordingCommandRunner(),
            fileUtilities = fileUtilities,
            timeCalculator = DefaultTimeCalculator(),
            messages = messages,
        )

        val failingCommand = DownloadM3u8Command(
            inputProviderOverride = {
                M3u8DownloadRequest(listOf("https://cdn.example.com/fail.m3u8"), tempDir)
            },
            downloaderOverride = object : M3u8Downloader {
                override fun download(request: M3u8DownloadRequest): List<File> {
                    throw RuntimeException("HTTP 403 Forbidden")
                }
            },
        )

        failingCommand.execute(dependencies, unusedFileSelector, fileUtilities, userNotifier, messages)
        assertEquals(1, userNotifier.errorMessages.size)
        assertTrue(userNotifier.errorMessages.first().contains("HTTP 403 Forbidden"))

        val cancellingCommand = DownloadM3u8Command(
            inputProviderOverride = {
                throw OperationCancelledException("User closed dialog")
            },
        )

        assertThrows(OperationCancelledException::class.java) {
            cancellingCommand.execute(dependencies, unusedFileSelector, fileUtilities, userNotifier, messages)
        }
    }

    @Test
    fun executeFormatsM3u8DownloadExceptionWithLocalizedDiagnosticMessage() {
        val tempDir = Files.createTempDirectory("m3u8-cmd-diag").toFile()
        val fileUtilities = FileUtilitiesDefault()
        val userNotifier = FakeUserNotifier()
        val dependencies = ApplicationDependencies(
            userNotifier = userNotifier,
            commandRunner = RecordingCommandRunner(),
            fileUtilities = fileUtilities,
            timeCalculator = DefaultTimeCalculator(),
            messages = messages,
        )

        val segmentErrorCommand = DownloadM3u8Command(
            inputProviderOverride = {
                M3u8DownloadRequest(listOf("https://cdn.example.com/2160p.av1.mp4/seg-9-v1-a1.m4s"), tempDir)
            },
            downloaderOverride = object : M3u8Downloader {
                override fun download(request: M3u8DownloadRequest): List<File> {
                    throw M3u8DownloadException(
                        failure = M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
                        url = request.urls.first(),
                        message = "Segment URL not a playlist",
                    )
                }
            },
        )

        segmentErrorCommand.execute(dependencies, unusedFileSelector, fileUtilities, userNotifier, messages)

        assertEquals(1, userNotifier.errorMessages.size)
        assertTrue(userNotifier.errorMessages.first().contains(messages.getString("m3u8_erro_url_segmento")))
    }

    private fun trackingFileUtilities(openedTargets: MutableList<File>): FileUtilities {
        val delegate = FileUtilitiesDefault()
        return object : FileUtilities by delegate {
            override fun openOnExit(file: File) {
                openedTargets += file
            }
        }
    }
}
