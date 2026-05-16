package dependencies.installer

import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Paths
import java.security.MessageDigest
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import org.slf4j.LoggerFactory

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
                        )
            )
    }

    /**
     * Ensures that the required external tools are downloaded, extracted, and verified.
     *
     * @return A pair of files containing the paths to the `dovi_tool` and `hdr10plus_tool` executables.
     * @throws ToolDownloadException If any of the tools fail to download or verify.
     */
    fun ensureToolsAreDownloaded(): Pair<File, File> {
        val externalToolsDir = getExternalToolsDir()
        if (!externalToolsDir.exists() && !externalToolsDir.mkdirs()) {
            throw ToolDownloadException(
                ToolDownloadFailureReason.PERMISSION,
                "Could not create external tools directory: ${externalToolsDir.absolutePath}"
            )
        }

        val doviToolExe = ensureToolAvailable(manifests.getValue("dovi_tool.exe"), externalToolsDir)
        val hdr10PlusToolExe =
            ensureToolAvailable(manifests.getValue("hdr10plus_tool.exe"), externalToolsDir)

        return Pair(doviToolExe, hdr10PlusToolExe)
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

        val tempArchive = File(targetDir, "${manifest.executableName}.${manifest.version}.zip")
        try {
            downloadArchive(manifest.downloadUrl, tempArchive)
            extractExecutableFromZip(tempArchive, executable, manifest)
            validateChecksum(executable, manifest)
            return executable
        } finally {
            if (tempArchive.exists() && !tempArchive.delete()) {
                logger.warn("Failed to delete temporary archive {}", tempArchive.absolutePath)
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

        try {
            if (connection.responseCode !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
                throw ToolDownloadException(
                    ToolDownloadFailureReason.NETWORK,
                    "HTTP ${connection.responseCode} while downloading ${destination.name}: $error"
                )
            }

            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output -> input.copyTo(output) }
            }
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
                        FileOutputStream(destinationExecutable).use { output ->
                            zipInputStream.copyTo(output)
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
}
