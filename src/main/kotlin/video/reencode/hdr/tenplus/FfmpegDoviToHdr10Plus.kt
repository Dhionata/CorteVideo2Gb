package video.reencode.hdr.tenplus

import dependencies.installer.ToolDownloader
import java.io.File
import java.util.*
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.reencode.hdr.AbstractDoviPipelineRunner

/**
 * FFmpeg-based implementation of [DoviToHdr10Plus].
 *
 * Uses a pipelined approach with FFmpeg and `dovi_tool` to extract the HEVC stream,
 * strip the Dolby Vision metadata using `dovi_tool convert --discard`, and remux
 * the resulting HDR10-compatible stream back into an output container.
 *
 * @property toolDownloader Service used to ensure required external binaries are present.
 */
class FfmpegDoviToHdr10Plus(
    private val toolDownloader: ToolDownloader,
) : AbstractDoviPipelineRunner(), DoviToHdr10Plus {

    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegDoviToHdr10Plus::class.java)
    }

    private var doviToolExe: File? = null
    private var hdr10PlusToolExe: File? = null

    override fun verifyDependencies(userNotifier: UserNotifier) {
        val (first, second) = toolDownloader.ensureToolsAreDownloaded()
        doviToolExe = first
        hdr10PlusToolExe = second
    }

    /**
     * Runs the pipeline to discard Dolby Vision metadata, falling back to the HDR10 base layer.
     */
    override fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle) {
        val finalOutputFile =
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_HDR10Plus.${videoFile.extension}")

        // Tools should already be verified via verifyDependencies
        if (doviToolExe == null) {
            logger.warn("dovi_tool not available. Aborting conversion.")
            userNotifier.showError(
                "A ferramenta dovi_tool não foi encontrada. Conversão cancelada."
            )
            return
        }

        val doviToolPath = (doviToolExe ?: return).absolutePath

        try {
            logger.info("Starting piped DoVi to HDR10 conversion for: ${videoFile.name}")

            val baseExtractCmd = buildBaseExtractCmd(videoFile)

            val doviToolConvertCmd = listOf(
                doviToolPath, "-m", "2", "convert", "--discard", "-", "-o", "-" // Read from stdin, write to stdout
            )

            val ffmpegRemuxCmd = listOf(
                "ffmpeg", "-y", "-i", videoFile.absolutePath,
                "-f", "hevc", "-i", "-", // Read second input (converted video) from stdin
                "-map", "1:v", "-map", "0:a?", "-map", "0:s?", "-map", "0:t?",
                "-c", "copy", finalOutputFile.absolutePath
            )

            runPipeline(listOf(baseExtractCmd, doviToolConvertCmd, ffmpegRemuxCmd))

            logger.info("Successfully converted Dolby Vision to HDR10 using pipes: ${finalOutputFile.name}")
            userNotifier.showInfo(messages.getString("dovi_convertido_sucesso"))

        } catch (e: Exception) {
            logger.error("Error during DoVi to HDR10 conversion pipeline", e)
            throw RuntimeException("Failed to process Dolby Vision. ${e.message}")
        }
    }
}
