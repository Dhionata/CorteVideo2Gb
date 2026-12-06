package download.m3u8

import data.command.CommandRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import ui.OperationCancelledException
import java.io.File
import java.nio.file.Files

class YtDlpStreamDownloaderTest {
    @Test
    fun downloadParsesOutputFilePathFromYtDlpMarker() {
        val tempDir = Files.createTempDirectory("ytdlp-ok").toFile()
        val expectedFile = File(tempDir, "Best Video [abc].mp4").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }

        val runner = object : CommandRunner {
            override fun runCommand(
                command: Array<String>,
                workingDirectory: File?,
                totalDuration: Double?,
                totalFrames: Long?,
            ): Pair<Int, String> {
                val stdout = """
                    [download]  50.0% of 10.00MiB at 5.00MiB/s ETA 00:01
                    [download] 100% of 10.00MiB in 00:00:02
                    ${YtDlpCommandBuilder.OUTPUT_PATH_PREFIX}${expectedFile.absolutePath}
                """.trimIndent()
                return Pair(0, stdout)
            }
        }

        val downloader = YtDlpStreamDownloader(
            commandRunner = runner,
            executableProvider = { "yt-dlp" },
            commandBuilder = YtDlpCommandBuilder(ffmpegLocationProvider = { null }),
        )

        val result = downloader.download(
            url = "https://example.com/video",
            outputDirectory = tempDir,
            outputFormat = M3u8OutputFormat.MP4,
        )

        assertEquals(expectedFile.absoluteFile, result.absoluteFile)
    }

    @Test
    fun downloadPropagatesCancellationAndWrapsProcessFailure() {
        val tempDir = Files.createTempDirectory("ytdlp-err").toFile()

        val cancelling = YtDlpStreamDownloader(
            commandRunner = object : CommandRunner {
                override fun runCommand(
                    command: Array<String>,
                    workingDirectory: File?,
                    totalDuration: Double?,
                    totalFrames: Long?,
                ): Pair<Int, String> = throw OperationCancelledException("cancelled")
            },
            executableProvider = { "yt-dlp" },
        )

        assertThrows(OperationCancelledException::class.java) {
            cancelling.download("https://example.com/v", tempDir, M3u8OutputFormat.MP4)
        }

        val failing = YtDlpStreamDownloader(
            commandRunner = object : CommandRunner {
                override fun runCommand(
                    command: Array<String>,
                    workingDirectory: File?,
                    totalDuration: Double?,
                    totalFrames: Long?,
                ): Pair<Int, String> = throw RuntimeException("Unsupported URL")
            },
            executableProvider = { "yt-dlp" },
        )

        val ex = assertThrows(M3u8DownloadException::class.java) {
            failing.download("https://example.com/v", tempDir, M3u8OutputFormat.MP4)
        }
        assertEquals(M3u8InspectionFailure.YT_DLP_FAILED, ex.failure)
    }
}
