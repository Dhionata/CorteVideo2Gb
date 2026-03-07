package video.reencode.hdr

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import java.io.File
import java.util.ResourceBundle
import java.util.UUID
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier

interface DoviToHdr10Plus {
    fun verifyDependencies(userNotifier: UserNotifier)
    fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle)
}

class FfmpegDoviToHdr10Plus(
        private val commandRunner: CommandRunner,
        private val fileUtilities: FileUtilities,
        private val toolDownloader: dependencies.installer.ToolDownloader,
) : DoviToHdr10Plus {

    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegDoviToHdr10Plus::class.java)
    }

    private var doviToolExe: File? = null
    private var hdr10PlusToolExe: File? = null

    override fun verifyDependencies(userNotifier: UserNotifier) {
        val tools = toolDownloader.ensureToolsAreDownloaded()
        doviToolExe = tools.first
        hdr10PlusToolExe = tools.second
    }

    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle) {
        val uniqueProcessId = UUID.randomUUID().toString()
        val tempDir = File(videoFile.parentFile, "temp_dovi_$uniqueProcessId")

        if (!tempDir.exists() && !tempDir.mkdirs()) {
            throw IllegalStateException("Failed to create temporary directory for processing.")
        }

        try {
            val baseName = videoFile.nameWithoutExtension
            val extractedHevcFile = File(tempDir, "$baseName.hevc")
            val extractedRpuFile = File(tempDir, "RPU.bin")
            val hdr10PlusJsonFile = File(tempDir, "hdr10plus.json")
            val injectedHevcFile = File(tempDir, "${baseName}_hdr10plus.hevc")
            val finalOutputFile =
                    File(videoFile.parentFile, "${baseName}_HDR10Plus.${videoFile.extension}")

            // Tools should already be verified via verifyDependencies
            if (doviToolExe == null || hdr10PlusToolExe == null) {
                logger.warn("External tools not available. Aborting conversion.")
                userNotifier.showError(
                        "As ferramentas necessárias não foram encontradas. Conversão cancelada."
                )
                return
            }

            val doviToolPath = doviToolExe?.absolutePath ?: "dovi_tool"
            val hdr10PlusToolPath = hdr10PlusToolExe?.absolutePath ?: "hdr10plus_tool"

            // 1. Extract HEVC stream
            logger.info("Extracting HEVC stream from ${videoFile.name}...")
            val extractCommand =
                    arrayOf(
                            "ffmpeg",
                            "-y",
                            "-i",
                            videoFile.absolutePath,
                            "-c:v",
                            "copy",
                            "-bsf:v",
                            "hevc_mp4toannexb",
                            extractedHevcFile.absolutePath
                    )
            val extractResult = commandRunner.runCommand(extractCommand)
            if (extractResult.first != 0) {
                throw RuntimeException("Failed to extract HEVC stream. ${extractResult.second}")
            }

            // 2. Extract DoVi RPU using dovi_tool
            logger.info("Extracting DoVi RPU from HEVC stream using dovi_tool...")
            val extractRpuCommand =
                    arrayOf(
                            doviToolPath,
                            "extract-rpu",
                            "-i",
                            extractedHevcFile.absolutePath,
                            "-o",
                            extractedRpuFile.absolutePath
                    )
            val extractRpuResult = commandRunner.runCommand(extractRpuCommand)
            if (extractRpuResult.first != 0) {
                throw RuntimeException(
                        "Failed to extract DoVi RPU with dovi_tool. ${extractRpuResult.second}"
                )
            }
            if (!extractedRpuFile.exists() || extractedRpuFile.length() == 0L) {
                throw RuntimeException("RPU.bin was not generated or is empty.")
            }

            // 3. Generate HDR10+ JSON using dovi_tool generate
            logger.info("Generating HDR10+ JSON using dovi_tool...")
            val doviToolCommand =
                    arrayOf(
                            doviToolPath,
                            "generate",
                            "-i",
                            extractedRpuFile.absolutePath,
                            "--hdr10plus-json",
                            hdr10PlusJsonFile.absolutePath
                    )
            val doviResult = commandRunner.runCommand(doviToolCommand)
            if (doviResult.first != 0) {
                throw RuntimeException(
                        "Failed to generate HDR10+ JSON with dovi_tool. Make sure it is installed and in PATH. ${doviResult.second}"
                )
            }
            if (!hdr10PlusJsonFile.exists() || hdr10PlusJsonFile.length() == 0L) {
                throw RuntimeException("hdr10plus.json was not generated correctly.")
            }

            // 3. Inject HDR10+ JSON into HEVC stream using hdr10plus_tool
            logger.info("Injecting HDR10+ metadata into HEVC stream...")
            val injectCommand =
                    arrayOf(
                            hdr10PlusToolPath,
                            "inject",
                            "-j",
                            hdr10PlusJsonFile.absolutePath,
                            "-i",
                            extractedHevcFile.absolutePath,
                            "-o",
                            injectedHevcFile.absolutePath
                    )
            val injectResult = commandRunner.runCommand(injectCommand)
            if (injectResult.first != 0) {
                throw RuntimeException(
                        "Failed to inject HDR10+ metadata with hdr10plus_tool. Make sure it is installed and in PATH. ${injectResult.second}"
                )
            }

            // 4. Remux the new HEVC stream with original audio and subtitles
            logger.info("Remuxing final file...")
            val remuxCommand =
                    arrayOf(
                            "ffmpeg",
                            "-y",
                            "-i",
                            videoFile.absolutePath,
                            "-i",
                            injectedHevcFile.absolutePath,
                            "-map",
                            "1:v", // Replace video stream with the new one
                            "-map",
                            "0:a?", // Keep all audio
                            "-map",
                            "0:s?", // Keep all subtitles
                            "-map",
                            "0:t?", // Keep attachments (fonts) if needed
                            "-c",
                            "copy", // Copy without re-encoding
                            // Some formats might need strict experimental
                            finalOutputFile.absolutePath
                    )
            val remuxResult = commandRunner.runCommand(remuxCommand)
            if (remuxResult.first != 0) {
                throw RuntimeException("Failed to remux the final file. ${remuxResult.second}")
            }

            logger.info("Successfully converted Dolby Vision to HDR10+: ${finalOutputFile.name}")
            userNotifier.showInfo(messages.getString("dovi_convertido_sucesso"))
        } finally {
            logger.info("Cleaning up temporary directory...")
            tempDir.deleteRecursively()
        }
    }
}
