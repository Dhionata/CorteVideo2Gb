package download.m3u8

import data.command.CommandRunner
import data.fileUtilities.FileUtilitiesDefault
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import ui.OperationCancelledException
import java.io.File
import java.nio.file.Files

class FfmpegM3u8DownloaderTest {

    @Test
    fun downloadProcessesMultipleUrlsForwardsDurationAndAvoidsOverwrite() {
        val tempDir = Files.createTempDirectory("m3u8-dl").toFile()
        val recordedCommands = mutableListOf<List<String>>()
        val recordedDurations = mutableListOf<Double?>()

        val commandRunner = object : CommandRunner {
            override fun runCommand(
                command: Array<String>,
                workingDirectory: File?,
                totalDuration: Double?,
                totalFrames: Long?,
            ): Pair<Int, String> {
                recordedCommands += command.toList()
                recordedDurations += totalDuration
                File(command.last()).writeBytes(byteArrayOf(1, 2, 3, 4))
                return Pair(0, "")
            }
        }

        val inspector = M3u8PlaylistInspector { url, _, _ ->
            M3u8PlaylistMetadata(
                effectiveUrl = url,
                isDirectMediaPlaylist = true,
                totalDurationSeconds = 42.5,
            )
        }

        val downloader = FfmpegM3u8Downloader(
            commandRunner = commandRunner,
            fileUtilities = FileUtilitiesDefault(),
            playlistInspector = inspector,
        )

        val request = M3u8DownloadRequest(
            urls = listOf(
                "https://cdn.example.com/ep1/index.m3u8",
                "https://cdn.example.com/ep2/index.m3u8",
            ),
            outputDirectory = tempDir,
            outputFormat = M3u8OutputFormat.MKV,
            customFileName = "Serie",
        )

        val results = downloader.download(request)

        assertEquals(2, results.size)
        assertEquals("Serie_1.mkv", results[0].name)
        assertEquals("Serie_2.mkv", results[1].name)
        assertTrue(results.all { it.exists() && it.length() > 0L })
        assertEquals(listOf(42.5, 42.5), recordedDurations)
        assertTrue(recordedCommands.all { cmd ->
            val cIdx = cmd.indexOf("-c")
            cIdx >= 0 && cmd[cIdx + 1] == "copy"
        })
    }

    @Test
    fun downloadCleansUpPartialFileOnCancellation() {
        val tempDir = Files.createTempDirectory("m3u8-cancel").toFile()
        var partialFile: File? = null

        val commandRunner = object : CommandRunner {
            override fun runCommand(
                command: Array<String>,
                workingDirectory: File?,
                totalDuration: Double?,
                totalFrames: Long?,
            ): Pair<Int, String> {
                partialFile = File(command.last()).apply { writeBytes(byteArrayOf(9, 9, 9)) }
                throw OperationCancelledException("Cancelled")
            }
        }

        val downloader = FfmpegM3u8Downloader(
            commandRunner = commandRunner,
            fileUtilities = FileUtilitiesDefault(),
            playlistInspector = { url, _, _ -> M3u8PlaylistMetadata(url, isDirectMediaPlaylist = true) },
        )

        assertThrows(OperationCancelledException::class.java) {
            downloader.download(
                M3u8DownloadRequest(
                    urls = listOf("https://cdn.example.com/video/index.m3u8"),
                    outputDirectory = tempDir,
                )
            )
        }

        assertFalse(partialFile!!.exists())
    }

    @Test
    fun downloadDeletesEmptyFileAndThrowsWhenOutputIsZeroBytes() {
        val tempDir = Files.createTempDirectory("m3u8-empty").toFile()
        var createdFile: File? = null

        val commandRunner = object : CommandRunner {
            override fun runCommand(
                command: Array<String>,
                workingDirectory: File?,
                totalDuration: Double?,
                totalFrames: Long?,
            ): Pair<Int, String> {
                createdFile = File(command.last()).apply { writeBytes(ByteArray(0)) }
                return Pair(0, "")
            }
        }

        val downloader = FfmpegM3u8Downloader(
            commandRunner = commandRunner,
            fileUtilities = FileUtilitiesDefault(),
            playlistInspector = { url, _, _ -> M3u8PlaylistMetadata(url, isDirectMediaPlaylist = true) },
        )

        assertThrows(IllegalStateException::class.java) {
            downloader.download(
                M3u8DownloadRequest(
                    urls = listOf("https://cdn.example.com/empty/index.m3u8"),
                    outputDirectory = tempDir,
                )
            )
        }

        assertFalse(createdFile!!.exists())
    }

    @Test
    fun downloadFailsFastWithoutInvokingFfmpegForNonPlaylistOrSegmentFailure() {
        val tempDir = Files.createTempDirectory("m3u8-invalid").toFile()
        var ffmpegCalled = false

        val commandRunner = object : CommandRunner {
            override fun runCommand(
                command: Array<String>,
                workingDirectory: File?,
                totalDuration: Double?,
                totalFrames: Long?,
            ): Pair<Int, String> {
                ffmpegCalled = true
                return Pair(0, "")
            }
        }

        val downloader = FfmpegM3u8Downloader(
            commandRunner = commandRunner,
            fileUtilities = FileUtilitiesDefault(),
            playlistInspector = { url, _, _ ->
                M3u8PlaylistMetadata(
                    effectiveUrl = url,
                    failureReason = M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
                )
            },
        )

        val ex = assertThrows(M3u8DownloadException::class.java) {
            downloader.download(
                M3u8DownloadRequest(
                    urls = listOf("https://cdn.example.com/2160p.av1.mp4/seg-9-v1-a1.m4s"),
                    outputDirectory = tempDir,
                )
            )
        }

        assertEquals(M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST, ex.failure)
        assertFalse(ffmpegCalled)
    }

    @Test
    fun downloadWrapsFfmpegFailureWithHttpStatusWhenInspectorSawHttpError() {
        val tempDir = Files.createTempDirectory("m3u8-http-err").toFile()

        val commandRunner = object : CommandRunner {
            override fun runCommand(
                command: Array<String>,
                workingDirectory: File?,
                totalDuration: Double?,
                totalFrames: Long?,
            ): Pair<Int, String> {
                throw RuntimeException("Process failed with exit code: -1094995529.")
            }
        }

        val downloader = FfmpegM3u8Downloader(
            commandRunner = commandRunner,
            fileUtilities = FileUtilitiesDefault(),
            playlistInspector = { url, _, _ ->
                M3u8PlaylistMetadata(
                    effectiveUrl = url,
                    failureReason = M3u8InspectionFailure.HTTP_ERROR,
                    httpStatusCode = 403,
                )
            },
        )

        val ex = assertThrows(M3u8DownloadException::class.java) {
            downloader.download(
                M3u8DownloadRequest(
                    urls = listOf("https://cdn.example.com/protected/master.m3u8"),
                    outputDirectory = tempDir,
                )
            )
        }

        assertEquals(M3u8InspectionFailure.HTTP_ERROR, ex.failure)
        assertEquals(403, ex.httpStatusCode)
    }

    @Test
    fun downloadRoutesWebpageToExternalDownloaderAndSegmentSequenceToSequenceDownloader() {
        val tempDir = Files.createTempDirectory("m3u8-routing").toFile()
        val webpageOut = File(tempDir, "page_video.mp4").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val seqOut = File(tempDir, "2160p.av1.mp4").apply { writeBytes(byteArrayOf(4, 5, 6)) }
        val externalUrls = mutableListOf<String>()
        val sequenceTemplates = mutableListOf<SegmentSequenceTemplate>()

        val downloader = FfmpegM3u8Downloader(
            commandRunner = object : CommandRunner {
                override fun runCommand(
                    command: Array<String>,
                    workingDirectory: File?,
                    totalDuration: Double?,
                    totalFrames: Long?,
                ): Pair<Int, String> = throw AssertionError("FFmpeg should not be called directly for routed strategies")
            },
            fileUtilities = FileUtilitiesDefault(),
            playlistInspector = { url, _, _ ->
                if (url.endsWith(".m4s")) {
                    M3u8PlaylistMetadata(effectiveUrl = url, sourceType = StreamSourceType.SEGMENT_SEQUENCE)
                } else {
                    M3u8PlaylistMetadata(
                        effectiveUrl = url,
                        sourceType = StreamSourceType.WEBPAGE_OR_GENERIC,
                        failureReason = M3u8InspectionFailure.HTML_PAGE_INSTEAD_OF_PLAYLIST,
                    )
                }
            },
            segmentSequenceDownloader = object : SegmentSequenceDownloader {
                override fun downloadSequence(
                    template: SegmentSequenceTemplate,
                    outputFile: File,
                    outputFormat: M3u8OutputFormat,
                    referer: String?,
                    userAgent: String?,
                ): File {
                    sequenceTemplates += template
                    return seqOut
                }
            },
            externalStreamDownloader = object : ExternalStreamDownloader {
                override fun download(
                    url: String,
                    outputDirectory: File,
                    outputFormat: M3u8OutputFormat,
                    customBaseName: String?,
                    referer: String?,
                    userAgent: String?,
                ): File {
                    externalUrls += url
                    return webpageOut
                }
            },
        )

        val results = downloader.download(
            M3u8DownloadRequest(
                urls = listOf(
                    "https://example.com/videos/sample-video",
                    "https://cdn.example.com/2160p.av1.mp4/seg-9-v1-a1.m4s",
                ),
                outputDirectory = tempDir,
            )
        )

        assertEquals(listOf(webpageOut, seqOut), results)
        assertEquals(listOf("https://example.com/videos/sample-video"), externalUrls)
        assertEquals(1, sequenceTemplates.size)
        assertEquals(9, sequenceTemplates.first().segmentNumber)
    }
}
