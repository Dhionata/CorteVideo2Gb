package download.m3u8

import com.sun.net.httpserver.HttpServer
import data.command.CommandRunner
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Files

class Fmp4SegmentSequenceDownloaderTest {
    private lateinit var server: HttpServer
    private var baseUrl: String = ""

    private val initBytes = byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 1, 2, 3, 4)
    private val seg1Bytes = byteArrayOf(10, 11, 12)
    private val seg2Bytes = byteArrayOf(20, 21, 22)
    private val seg3Bytes = byteArrayOf(30, 31, 32)

    @BeforeEach
    fun setUp() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
        baseUrl = "http://127.0.0.1:${server.address.port}"

        server.createContext("/hls4/2160p.av1.mp4/") { exchange ->
            val path = exchange.requestURI.path
            val payload = when {
                path.endsWith("/init-v1-a1.mp4") -> initBytes
                path.endsWith("/seg-1-v1-a1.m4s") -> seg1Bytes
                path.endsWith("/seg-2-v1-a1.m4s") -> seg2Bytes
                path.endsWith("/seg-3-v1-a1.m4s") -> seg3Bytes
                else -> null
            }

            if (payload != null) {
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            } else {
                exchange.sendResponseHeaders(404, -1)
                exchange.close()
            }
        }

        server.createContext("/no-init/") { exchange ->
            exchange.sendResponseHeaders(404, -1)
            exchange.close()
        }

        server.start()
    }

    @AfterEach
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun downloadsInitAndSegmentsInStrictOrderRemuxesWithCopyAndCleansTempFile() {
        val tempDir = Files.createTempDirectory("fmp4-seq").toFile()
        val outputFile = File(tempDir, "2160p.av1.mp4")
        var capturedTempFile: File? = null
        var capturedConcatBytes: ByteArray? = null
        var capturedCommand: List<String> = emptyList()

        val runner = object : CommandRunner {
            override fun runCommand(
                command: Array<String>,
                workingDirectory: File?,
                totalDuration: Double?,
                totalFrames: Long?,
            ): Pair<Int, String> {
                capturedCommand = command.toList()
                val inputIdx = capturedCommand.indexOf("-i")
                capturedTempFile = File(capturedCommand[inputIdx + 1])
                capturedConcatBytes = capturedTempFile.readBytes()
                File(capturedCommand.last()).writeBytes(capturedConcatBytes)
                return Pair(0, "")
            }
        }

        val resolver = M3u8SegmentUrlResolver()
        val template = resolver.parseSequenceTemplate("$baseUrl/hls4/2160p.av1.mp4/seg-9-v1-a1.m4s")!!
        val downloader = Fmp4SegmentSequenceDownloader(commandRunner = runner)

        val result = downloader.downloadSequence(template, outputFile, M3u8OutputFormat.MP4)

        assertEquals(outputFile, result)
        assertTrue(result.exists())
        assertArrayEquals(initBytes + seg1Bytes + seg2Bytes + seg3Bytes, capturedConcatBytes)
        assertTrue(capturedCommand.containsAll(listOf("-c", "copy", "-movflags", "+faststart")))
        assertFalse(capturedTempFile!!.exists(), "Temporary concatenated file should be cleaned up")
    }

    @Test
    fun throwsSegmentUrlNotPlaylistWhenInitSegmentCannotBeFound() {
        val tempDir = Files.createTempDirectory("fmp4-no-init").toFile()
        val outputFile = File(tempDir, "out.mp4")
        val resolver = M3u8SegmentUrlResolver()
        val template = resolver.parseSequenceTemplate("$baseUrl/no-init/seg-1-v1-a1.m4s")!!

        val downloader = Fmp4SegmentSequenceDownloader(
            commandRunner = object : CommandRunner {
                override fun runCommand(
                    command: Array<String>,
                    workingDirectory: File?,
                    totalDuration: Double?,
                    totalFrames: Long?,
                ): Pair<Int, String> = throw AssertionError("FFmpeg should not run when init is missing")
            }
        )

        val ex = assertThrows(M3u8DownloadException::class.java) {
            downloader.downloadSequence(template, outputFile, M3u8OutputFormat.MP4)
        }
        assertEquals(M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST, ex.failure)
    }
}
