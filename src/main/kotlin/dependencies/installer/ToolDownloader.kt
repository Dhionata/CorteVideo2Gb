package dependencies.installer

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Paths
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import org.slf4j.LoggerFactory

class ToolDownloader {
    companion object {
        private val logger = LoggerFactory.getLogger(ToolDownloader::class.java)

        // Define the GitHub API URLs for the latest releases
        private const val DOVI_TOOL_API_URL =
                "https://api.github.com/repos/quietvoid/dovi_tool/releases/latest"
        private const val HDR10PLUS_TOOL_API_URL =
                "https://api.github.com/repos/quietvoid/hdr10plus_tool/releases/latest"
    }

    /**
     * Ensures that both dovi_tool.exe and hdr10plus_tool.exe are present in the project's
     * external_tools directory. If they are not found, it downloads and extracts the latest Windows
     * release from GitHub.
     */
    fun ensureToolsAreDownloaded(): Pair<File?, File?> {
        val externalToolsDir = getExternalToolsDir()
        if (!externalToolsDir.exists()) {
            externalToolsDir.mkdirs()
        }

        val doviToolExe = File(externalToolsDir, "dovi_tool.exe")
        val hdr10PlusToolExe = File(externalToolsDir, "hdr10plus_tool.exe")

        // 1. Download dovi_tool if missing
        if (!doviToolExe.exists()) {
            logger.info("dovi_tool.exe not found. Attempting to download latest release...")
            downloadAndExtractLatestWindowsRelease(DOVI_TOOL_API_URL, externalToolsDir, "dovi_tool")
        } else {
            logger.info("dovi_tool.exe already exists at ${doviToolExe.absolutePath}")
        }

        // 2. Download hdr10plus_tool if missing
        if (!hdr10PlusToolExe.exists()) {
            logger.info("hdr10plus_tool.exe not found. Attempting to download latest release...")
            downloadAndExtractLatestWindowsRelease(
                    HDR10PLUS_TOOL_API_URL,
                    externalToolsDir,
                    "hdr10plus_tool"
            )
        } else {
            logger.info("hdr10plus_tool.exe already exists at ${hdr10PlusToolExe.absolutePath}")
        }

        if (!doviToolExe.exists()) {
            throw RuntimeException(
                    "Could not find or download dovi_tool.exe from GitHub. Please check your internet connection or GitHub API limits."
            )
        }
        if (!hdr10PlusToolExe.exists()) {
            throw RuntimeException(
                    "Could not find or download hdr10plus_tool.exe from GitHub. Please check your internet connection or GitHub API limits."
            )
        }

        return Pair(doviToolExe, hdr10PlusToolExe)
    }

    private fun getExternalToolsDir(): File {
        // Creates a directory called 'external_tools' in the same location as the executing JAR /
        // project root
        val basePath =
                try {
                    val codeSource = this::class.java.protectionDomain.codeSource
                    val jarFile = File(codeSource.location.toURI())
                    if (jarFile.isFile) jarFile.parentFile.absolutePath
                    else System.getProperty("user.dir")
                } catch (e: Exception) {
                    System.getProperty("user.dir")
                }
        return File(basePath, "external_tools")
    }

    private fun downloadAndExtractLatestWindowsRelease(
            apiUrl: String,
            targetDir: File,
            expectedExecutableName: String
    ) {
        try {
            // Fetch release metadata to find the zip asset
            val jsonResponse = fetchHttpResponse(apiUrl)
            val zipUrl = extractWindowsZipUrl(jsonResponse)

            if (zipUrl.isNullOrEmpty()) {
                logger.error(
                        "Could not find a matching Windows zip file in the latest release details from $apiUrl"
                )
                return
            }

            logger.info("Found optimal zip asset URL: $zipUrl")
            val tempZipFile = File(targetDir, "temp_${expectedExecutableName}_download.zip")

            // Download the zip and extract
            downloadFile(zipUrl, tempZipFile)
            extractExeFromZip(tempZipFile, targetDir, expectedExecutableName)

            // Cleanup
            if (tempZipFile.exists()) {
                tempZipFile.delete()
            }
        } catch (e: Exception) {
            logger.error(
                    "Error downloading or extracting $expectedExecutableName from $apiUrl: ${e.message}",
                    e
            )
        }
    }

    private fun fetchHttpResponse(urlStr: String): String {
        val url = URI(urlStr).toURL()
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
        // Use a generic user agent as requested by GitHub API docs
        connection.setRequestProperty("User-Agent", "App-Auto-Downloader")

        if (connection.responseCode in 200..299) {
            return connection.inputStream.bufferedReader().use { it.readText() }
        } else {
            val error = connection.errorStream?.bufferedReader()?.use { it.readText() }
            throw RuntimeException("HTTP ${connection.responseCode}: $error")
        }
    }

    private fun extractWindowsZipUrl(json: String): String? {
        // A simple regex to find the browser download URL for the Windows x86_64 zip
        // Specifically matching: "browser_download_url": "https://...x86_64-pc-windows...zip"
        val pattern =
                "\"browser_download_url\":\\s*\"([^\"]+x86_64-pc-windows[^\"]*\\.zip)\"".toRegex()
        val match = pattern.find(json)
        return match?.groupValues?.get(1)
    }

    private fun downloadFile(fileUrl: String, destFile: File) {
        logger.info("Downloading file to ${destFile.absolutePath}...")
        val url = URI(fileUrl).toURL()
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        // GitHub releases uses redirect links, handle redirects if needed.
        if (connection.responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                        connection.responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                        connection.responseCode == HttpURLConnection.HTTP_SEE_OTHER
        ) {
            val redirectUrl = connection.getHeaderField("Location")
            downloadFile(redirectUrl, destFile)
            return
        }

        connection.inputStream.use { input: InputStream ->
            FileOutputStream(destFile).use { output -> input.copyTo(output) }
        }
        logger.info("Download completed.")
    }

    private fun extractExeFromZip(zipFile: File, extractDir: File, exeBaseName: String) {
        logger.info("Extracting $zipFile...")
        ZipInputStream(Files.newInputStream(Paths.get(zipFile.absolutePath))).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.endsWith(".exe")) {
                    // Normalize the executable name so we can find it reliably later (e.g. some zip
                    // files contain 'dovi_tool-2.1.2.exe')
                    val outFilePath = File(extractDir, "$exeBaseName.exe")
                    logger.info(
                            "Found executable ${entry.name}, extracting to ${outFilePath.absolutePath}..."
                    )

                    val outputStream = FileOutputStream(outFilePath)
                    zis.copyTo(outputStream)
                    outputStream.close()
                    break // Only need the primary executable
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }
}
