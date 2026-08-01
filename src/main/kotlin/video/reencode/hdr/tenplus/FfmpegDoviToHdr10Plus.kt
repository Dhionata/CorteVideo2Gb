package video.reencode.hdr.tenplus

import data.command.CommandRunner
import data.fileUtilities.OutputPathResolver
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
 * @property commandRunner Service used for executing standalone commands.
 * @property toolDownloader Service used to ensure required external binaries are present.
 */
class FfmpegDoviToHdr10Plus(
    private val commandRunner: CommandRunner,
    private val toolDownloader: ToolDownloader,
) : AbstractDoviPipelineRunner(), DoviToHdr10Plus {

    override val outputSpaceMultiplier: Double = 1.1
    override val tempSpaceMultiplier: Double = 1.0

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
            OutputPathResolver.uniqueSiblingFile(
                File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_HDR10Plus.${videoFile.extension}")
            )

        // Tools should already be verified via verifyDependencies
        if (doviToolExe == null) {
            logger.warn("dovi_tool not available. Aborting conversion.")
            userNotifier.showError(
                "A ferramenta dovi_tool não foi encontrada. Conversão cancelada."
            )
            return
        }

        val doviToolPath = (doviToolExe ?: return).absolutePath

        val uniqueProcessId = UUID.randomUUID().toString()
        val tempDir = File(System.getProperty("java.io.tmpdir"), "temp_dovi_to_hdr10_$uniqueProcessId")

        if (!tempDir.exists() && !tempDir.mkdirs()) {
            throw IllegalStateException("Failed to create temporary directory for processing.")
        }

        try {
            logger.info("Starting piped DoVi to HDR10 conversion for: ${videoFile.name}")

            val tempBLFile = File(tempDir, "temp_bl.hevc")
            val baseExtractCmd = buildBaseExtractCmd(videoFile)

            val doviToolConvertCmd = listOf(
                doviToolPath, "-m", "2", "convert", "--discard", "-", "-o", tempBLFile.absolutePath
            )

            logger.info("Extracting and converting Dolby Vision RPU to Base Layer...")
            runPipeline(listOf(baseExtractCmd, doviToolConvertCmd))

            if (!tempBLFile.exists() || tempBLFile.length() == 0L) {
                throw RuntimeException("Failed to generate the converted HEVC stream.")
            }

            logger.info("Remuxing into final video using FFmpeg...")
            val ffmpegRemuxCmd = arrayOf(
                "ffmpeg", "-n",
                "-i", videoFile.absolutePath,
                "-f", "hevc", "-i", tempBLFile.absolutePath,
                "-map", "1:v", "-map", "0:a?", "-map", "0:s?", "-map", "0:t?",
                "-c", "copy", finalOutputFile.absolutePath
            )

            val (exitCode, output) = commandRunner.runCommand(ffmpegRemuxCmd)
            if (exitCode != 0) {
                throw RuntimeException("ffmpeg remux failed with exit code $exitCode. Output: $output")
            }

            logger.info("Successfully converted Dolby Vision to HDR10: ${finalOutputFile.name}")
            userNotifier.showInfo(messages.getString("dovi_convertido_sucesso"))

        } catch (e: Exception) {
            logger.error("Error during DoVi to HDR10 conversion pipeline", e)
            throw RuntimeException("Failed to process Dolby Vision. ${e.message}")
        } finally {
            logger.info("Cleaning up temporary directory...")
            tempDir.deleteRecursively()
        }
    }
}
