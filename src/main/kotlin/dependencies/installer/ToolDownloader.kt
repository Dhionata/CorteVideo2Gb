package dependencies.installer

import org.slf4j.LoggerFactory
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

/**
 * Utility class for downloading external tools such as `dovi_tool` and `hdr10plus_tool`.
 *
 * It manages downloading binaries securely from allowed hosts, handling HTTP redirects,
 * verifying file checksums (SHA-256), and extracting the executable from the downloaded archives.
 *
 * @property connectionFactory Factory function for creating [HttpURLConnection] instances.
 */
class ToolDownloader(
    private val connectionFactory: (URI) -> HttpURLConnection = { uri ->
        uri.toURL().openConnection() as HttpURLConnection
    },
) {
    companion object {
        private val logger = LoggerFactory.getLogger(ToolDownloader::class.java)

        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 30_000
        private const val MAX_REDIRECTS = 5
        private const val MAX_ARCHIVE_BYTES = 256L * 1024L * 1024L
        private const val MAX_EXECUTABLE_BYTES = 128L * 1024L * 1024L

        private val allowedHosts =
            setOf(
                "github.com",
                "objects.githubusercontent.com",
                "release-assets.githubusercontent.com",
                "github-releases.githubusercontent.com"
            )

        private val manifests =
            mapOf(
                "dovi_tool.exe" to
                        ToolReleaseManifest(
                            version = "2.3.1",
                            downloadUrl =
                                "https://github.com/quietvoid/dovi_tool/releases/download/2.3.1/dovi_tool-2.3.1-x86_64-pc-windows-msvc.zip",
                            sha256 =
                                "B8F4C53F92C97952F5F51CF59E9E609DE2642AE8266C9EF8F7B4FB1B404570D9",
                            executableName = "dovi_tool.exe"
                        ),
                "hdr10plus_tool.exe" to
                        ToolReleaseManifest(
                            version = "1.7.2",
                            downloadUrl =
                                "https://github.com/quietvoid/hdr10plus_tool/releases/download/1.7.2/hdr10plus_tool-1.7.2-x86_64-pc-windows-msvc.zip",
                            sha256 =
                                "04E4478208949EF89DDD90B4E6A8B2616ADD79E2EBD0379448329613970FCA1A",
                            executableName = "hdr10plus_tool.exe"
                        ),
                "yt-dlp.exe" to
                        ToolReleaseManifest(
                            version = "2026.12.06",
                            downloadUrl =
                                "https://github.com/yt-dlp/yt-dlp/releases/download/2026.12.06/yt-dlp.exe",
                            sha256 =
                                "AC8ABEF21E2C2A6A341CFF7969B05497AAD40390B22BEB5AB1BD1CDCF8792DF5",
                            executableName = "yt-dlp.exe"
                        )
            )
    }

    /** Ensures only dovi_tool is present. */
    fun ensureDoviToolIsDownloaded(): File = ensureTool("dovi_tool.exe")

    /** Ensures only hdr10plus_tool is present. */
    fun ensureHdr10PlusToolIsDownloaded(): File = ensureTool("hdr10plus_tool.exe")

    /** Ensures yt-dlp is downloaded and verified. */
    fun ensureYtDlpIsDownloaded(): File = ensureTool("yt-dlp.exe")

    private fun ensureTool(name: String): File {
        val externalToolsDir = getExternalToolsDir()
        if (!externalToolsDir.exists() && !externalToolsDir.mkdirs()) {
            throw ToolDownloadException(
                ToolDownloadFailureReason.PERMISSION,
                "Could not create external tools directory: ${externalToolsDir.absolutePath}"
            )
        }
        return ensureToolAvailable(manifests.getValue(name), externalToolsDir)
    }

    private fun ensureToolAvailable(manifest: ToolReleaseManifest, targetDir: File): File {
        val executable = File(targetDir, manifest.executableName)
        if (executable.exists()) {
            try {
                validateChecksum(executable, manifest)
                logger.info(
                    "{} already exists and matches checksum for version {}",
                    manifest.executableName,
                    manifest.version
                )
                return executable
            } catch (exception: ToolDownloadException) {
                logger.warn(
                    "Existing {} failed validation and will be redownloaded: {}",
                    manifest.executableName,
                    exception.message
                )
            }
        }

        val isZipArchive = manifest.downloadUrl.endsWith(".zip", ignoreCase = true)
        val tempArchive = if (isZipArchive) {
            Files.createTempFile(
                targetDir.toPath(),
                "${manifest.executableName}.${manifest.version}.",
                ".zip"
            ).toFile()
        } else {
            null
        }
        val tempExecutable = Files.createTempFile(
            targetDir.toPath(),
            "${manifest.executableName}.${manifest.version}.",
            ".part"
        ).toFile()
        try {
            if (isZipArchive && tempArchive != null) {
                downloadArchive(manifest.downloadUrl, tempArchive)
                extractExecutableFromZip(tempArchive, tempExecutable, manifest)
            } else {
                downloadArchive(manifest.downloadUrl, tempExecutable)
            }
            validateChecksum(tempExecutable, manifest)
            moveWithoutPartialFile(tempExecutable, executable)
            return executable
        } finally {
            if (tempArchive != null && tempArchive.exists() && !tempArchive.delete()) {
                logger.warn("Failed to delete temporary archive {}", tempArchive.absolutePath)
            }
            if (tempExecutable.exists() && !tempExecutable.delete()) {
                logger.warn("Failed to delete temporary executable {}", tempExecutable.absolutePath)
            }
        }
    }

    internal fun validateChecksum(file: File, manifest: ToolReleaseManifest) {
        val digest = file.inputStream().use { input ->
            val messageDigest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) {
                    break
                }
                messageDigest.update(buffer, 0, read)
            }
            messageDigest.digest().joinToString("") { "%02X".format(it) }
        }

        if (!digest.equals(manifest.sha256, ignoreCase = true)) {
            if (file.exists()) {
                file.delete()
            }
            throw ToolDownloadException(
                ToolDownloadFailureReason.INTEGRITY,
                "Checksum mismatch for ${manifest.executableName}. Expected ${manifest.sha256}, got $digest."
            )
        }
    }

    private fun getExternalToolsDir(): File {
        val basePath =
            try {
                val codeSource = this::class.java.protectionDomain.codeSource
                val location = File(codeSource.location.toURI())
                if (location.isFile) {
                    location.parentFile.absolutePath
                } else {
                    System.getProperty("user.dir")
                }
            } catch (_: Exception) {
                System.getProperty("user.dir")
            }

        return File(basePath, "external_tools")
    }

    internal fun downloadArchive(url: String, destination: File) {
        val finalUri = followRedirects(URI(url), 0)
        val connection = openConnection(finalUri)
        val destinationParent = destination.absoluteFile.parentFile
            ?: throw ToolDownloadException(
                ToolDownloadFailureReason.PERMISSION,
                "Could not determine a parent directory for ${destination.absolutePath}."
            )
        if (!destinationParent.exists() && !destinationParent.mkdirs()) {
            throw ToolDownloadException(
                ToolDownloadFailureReason.PERMISSION,
                "Could not create download directory ${destinationParent.absolutePath}."
            )
        }
        val temporaryDestination = Files.createTempFile(
            destinationParent.toPath(),
            "${destination.name}.",
            ".part"
        ).toFile()

        try {
            if (connection.responseCode !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw ToolDownloadException(
                    ToolDownloadFailureReason.NETWORK,
                    "HTTP ${connection.responseCode} while downloading ${destination.name}: $error"
                )
            }

            val contentLength = connection.contentLengthLong
            if (contentLength > MAX_ARCHIVE_BYTES) {
                throw ToolDownloadException(
                    ToolDownloadFailureReason.INTEGRITY,
                    "Download for ${destination.name} exceeds the maximum allowed size."
                )
            }

            connection.inputStream.use { input ->
                temporaryDestination.outputStream().use { output ->
                    copyWithLimit(input, output, MAX_ARCHIVE_BYTES, destination.name)
                }
            }
            moveWithoutPartialFile(temporaryDestination, destination)
        } catch (exception: ToolDownloadException) {
            throw exception
        } catch (exception: Exception) {
            throw ToolDownloadException(
                ToolDownloadFailureReason.NETWORK,
                "Failed to download ${destination.name}: ${exception.message}",
                exception
            )
        } finally {
            connection.disconnect()
            if (temporaryDestination.exists() && !temporaryDestination.delete()) {
                logger.warn("Failed to delete temporary archive part {}", temporaryDestination.absolutePath)
            }
        }
    }

    private fun followRedirects(uri: URI, redirectCount: Int): URI {
        validateDownloadSource(uri)
        if (redirectCount > MAX_REDIRECTS) {
            throw ToolDownloadException(
                ToolDownloadFailureReason.INVALID_SOURCE,
                "Too many redirects while downloading ${uri}."
            )
        }

        val connection = openConnection(uri)
        return try {
            when (connection.responseCode) {
                HttpURLConnection.HTTP_MOVED_TEMP,
                HttpURLConnection.HTTP_MOVED_PERM,
                HttpURLConnection.HTTP_SEE_OTHER,
                307,
                308,
                    -> {
                    val redirectUrl = connection.getHeaderField("Location")
                    if (redirectUrl.isNullOrBlank()) {
                        throw ToolDownloadException(
                            ToolDownloadFailureReason.INVALID_SOURCE,
                            "Redirect without Location header for ${uri}."
                        )
                    }
                    followRedirects(URI(redirectUrl), redirectCount + 1)
                }

                else -> uri
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(uri: URI): HttpURLConnection {
        validateDownloadSource(uri)
        return try {
            connectionFactory(uri).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "CorteVideo2Gb Tool Downloader")
            }
        } catch (exception: ToolDownloadException) {
            throw exception
        } catch (exception: Exception) {
            throw ToolDownloadException(
                ToolDownloadFailureReason.NETWORK,
                "Failed to open connection to $uri: ${exception.message}",
                exception
            )
        }
    }

    private fun validateDownloadSource(uri: URI) {
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val host = uri.host?.lowercase(Locale.ROOT)
        if (scheme != "https" || host !in allowedHosts) {
            throw ToolDownloadException(
                ToolDownloadFailureReason.INVALID_SOURCE,
                "Blocked download source: ${uri}"
            )
        }
    }

    internal fun extractExecutableFromZip(
        zipFile: File,
        destinationExecutable: File,
        manifest: ToolReleaseManifest,
    ) {
        try {
            var extracted = false
            ZipInputStream(Files.newInputStream(Paths.get(zipFile.absolutePath))).use { zipInputStream ->
                var entry: ZipEntry? = zipInputStream.nextEntry
                while (entry != null) {
                    val entryName = entry.name.substringAfterLast("/")
                    if (!entry.isDirectory && entryName.equals(manifest.executableName, ignoreCase = true)) {
                        destinationExecutable.parentFile?.let { parent ->
                            if (!parent.exists() && !parent.mkdirs()) {
                                throw ToolDownloadException(
                                    ToolDownloadFailureReason.PERMISSION,
                                    "Could not create extraction directory ${parent.absolutePath}."
                                )
                            }
                        }
                        destinationExecutable.outputStream().use { output ->
                            copyWithLimit(
                                zipInputStream,
                                output,
                                MAX_EXECUTABLE_BYTES,
                                manifest.executableName
                            )
                        }
                        extracted = true
                        break
                    }
                    zipInputStream.closeEntry()
                    entry = zipInputStream.nextEntry
                }
            }

            if (!extracted) {
                throw ToolDownloadException(
                    ToolDownloadFailureReason.MISSING_EXECUTABLE,
                    "Executable ${manifest.executableName} was not found in ${zipFile.name}."
                )
            }
        } catch (exception: ToolDownloadException) {
            throw exception
        } catch (exception: Exception) {
            throw ToolDownloadException(
                ToolDownloadFailureReason.PERMISSION,
                "Failed to extract ${manifest.executableName}: ${exception.message}",
                exception
            )
        }
    }

    private fun copyWithLimit(
        input: InputStream,
        output: OutputStream,
        maximumBytes: Long,
        description: String,
    ) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var copiedBytes = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            copiedBytes += read
            if (copiedBytes > maximumBytes) {
                throw ToolDownloadException(
                    ToolDownloadFailureReason.INTEGRITY,
                    "$description exceeds the maximum allowed size of $maximumBytes bytes."
                )
            }
            output.write(buffer, 0, read)
        }
    }

    private fun moveWithoutPartialFile(source: File, destination: File) {
        try {
            Files.move(
                source.toPath(),
                destination.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
