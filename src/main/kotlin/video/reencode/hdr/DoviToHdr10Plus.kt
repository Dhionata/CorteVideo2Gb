package video.reencode.hdr

import data.command.CommandRunner
import dependencies.installer.ToolDownloader
import java.io.File
import java.util.*
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier

interface DoviToHdr10Plus {
    fun verifyDependencies(userNotifier: UserNotifier)
    fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle)
}

class FfmpegDoviToHdr10Plus(
    private val commandRunner: CommandRunner,
    private val toolDownloader: ToolDownloader,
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
            val convertedHevcFile = File(tempDir, "${baseName}_converted.hevc")
            val finalOutputFile =
                File(videoFile.parentFile, "${baseName}_HDR10Plus.${videoFile.extension}")

            // Tools should already be verified via verifyDependencies
            if (doviToolExe == null) {
                logger.warn("dovi_tool not available. Aborting conversion.")
                userNotifier.showError(
                    "A ferramenta dovi_tool não foi encontrada. Conversão cancelada."
                )
                return
            }

            val doviToolPath = doviToolExe!!.absolutePath

            // 1. Extract HEVC stream from container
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

            // 2. Use dovi_tool convert to strip the Dolby Vision RPU layer
            //    and keep the HDR10-compatible base layer.
            //    Mode 2 converts the RPU to be profile 8.1 compatible, removing mapping.
            //    This effectively removes the DV layer, leaving clean HDR10 metadata.
            val convertCommand =
                arrayOf(
                    doviToolPath,
                    "-m",
                    "2",
                    "convert",
                    "--discard",
                    "-i",
                    extractedHevcFile.absolutePath,
                    "-o",
                    convertedHevcFile.absolutePath
                )
            val convertResult = commandRunner.runCommand(convertCommand)
            if (convertResult.first != 0) {
                throw RuntimeException(
                    "Failed to convert DoVi HEVC with dovi_tool. ${convertResult.second}"
                )
            }
            if (!convertedHevcFile.exists() || convertedHevcFile.length() == 0L) {
                throw RuntimeException("Converted HEVC file was not generated correctly.")
            }

            // 3. Remux the converted HEVC stream with original audio and subtitles
            val remuxCommand =
                arrayOf(
                    "ffmpeg",
                    "-y",
                    "-i",
                    videoFile.absolutePath,
                    "-i",
                    convertedHevcFile.absolutePath,
                    "-map",
                    "1:v", // Replace video stream with the converted one
                    "-map",
                    "0:a?", // Keep all audio
                    "-map",
                    "0:s?", // Keep all subtitles
                    "-map",
                    "0:t?", // Keep attachments (fonts, covers) if needed
                    "-c",
                    "copy", // Copy without re-encoding
                    finalOutputFile.absolutePath
                )
            val remuxResult = commandRunner.runCommand(remuxCommand)
            if (remuxResult.first != 0) {
                throw RuntimeException("Failed to remux the final file. ${remuxResult.second}")
            }

            logger.info("Successfully converted Dolby Vision to HDR10: ${finalOutputFile.name}")
            userNotifier.showInfo(messages.getString("dovi_convertido_sucesso"))
        } finally {
            logger.info("Cleaning up temporary directory...")
            tempDir.deleteRecursively()
        }
    }
}
