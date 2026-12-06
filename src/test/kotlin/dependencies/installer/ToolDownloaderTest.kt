package dependencies.installer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.io.File
import java.net.SocketTimeoutException
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ToolDownloaderTest {
    @Test
    fun validateChecksumFailsOnMismatch() {
        val tempFile = Files.createTempFile("tool", ".exe").toFile()
        tempFile.writeText("not-a-real-exe")

        val downloader = ToolDownloader { throw UnsupportedOperationException() }
        val manifest =
            ToolReleaseManifest(
                version = "1.0.0",
                downloadUrl = "https://github.com/example/tool.zip",
                sha256 = "ABCDEF",
                executableName = tempFile.name
            )

        val exception =
            assertThrows(ToolDownloadException::class.java) {
                downloader.validateChecksum(tempFile, manifest)
            }

        assertEquals(ToolDownloadFailureReason.INTEGRITY, exception.reason)
    }

    @Test
    fun downloadArchiveRejectsUnexpectedHost() {
        val tempFile = Files.createTempFile("tool", ".zip").toFile()
        val downloader = ToolDownloader { throw UnsupportedOperationException() }

        val exception =
            assertThrows(ToolDownloadException::class.java) {
                downloader.downloadArchive("https://evil.example/tool.zip", tempFile)
            }

        assertEquals(ToolDownloadFailureReason.INVALID_SOURCE, exception.reason)
    }

    @Test
    fun downloadArchiveWrapsTimeoutsAsNetworkFailures() {
        val tempFile = Files.createTempFile("tool", ".zip").toFile()
        val downloader =
            ToolDownloader {
                throw SocketTimeoutException("timed out")
            }

        val exception =
            assertThrows(ToolDownloadException::class.java) {
                downloader.downloadArchive("https://github.com/quietvoid/tool.zip", tempFile)
            }

        assertEquals(ToolDownloadFailureReason.NETWORK, exception.reason)
    }

    @Test
    fun extractExecutableFromZipFailsWhenExpectedBinaryIsMissing() {
        val zipFile = Files.createTempFile("tool", ".zip").toFile()
        ZipOutputStream(zipFile.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("other.exe"))
            zip.write("content".toByteArray())
            zip.closeEntry()
        }

        val destination = File(zipFile.parentFile, "expected.exe")
        val manifest =
            ToolReleaseManifest(
                version = "1.0.0",
                downloadUrl = "https://github.com/example/tool.zip",
                sha256 = "ABCDEF",
                executableName = "expected.exe"
            )

        val downloader = ToolDownloader { throw UnsupportedOperationException() }

        val exception =
            assertThrows(ToolDownloadException::class.java) {
                downloader.extractExecutableFromZip(zipFile, destination, manifest)
            }

        assertEquals(ToolDownloadFailureReason.MISSING_EXECUTABLE, exception.reason)
    }

    @Test
    fun validateChecksumSucceedsForStandaloneExecutableManifest() {
        val tempFile = Files.createTempFile("yt-dlp", ".exe").toFile()
        tempFile.writeText("standalone-binary-content")
        val expectedSha256 = java.security.MessageDigest.getInstance("SHA-256")
            .digest(tempFile.readBytes())
            .joinToString("") { "%02X".format(it) }

        val downloader = ToolDownloader { throw UnsupportedOperationException() }
        val manifest = ToolReleaseManifest(
            version = "2026.12.06",
            downloadUrl = "https://github.com/yt-dlp/yt-dlp/releases/download/2026.12.06/yt-dlp.exe",
            sha256 = expectedSha256,
            executableName = tempFile.name,
        )

        downloader.validateChecksum(tempFile, manifest)
    }
}
