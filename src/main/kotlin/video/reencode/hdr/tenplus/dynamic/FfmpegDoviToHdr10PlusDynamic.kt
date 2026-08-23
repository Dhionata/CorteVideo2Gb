package video.reencode.hdr.tenplus.dynamic

import data.MediaAnalyser
import data.command.CommandRunner
import data.fileUtilities.OutputPathResolver
import dependencies.installer.ToolDownloader
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.reencode.hdr.AbstractDoviPipelineRunner
import video.reencode.hdr.tenplus.DoviRpuToHdr10PlusConverter
import java.io.File
import java.util.*

/**
 * FFmpeg and external tool-based implementation of [DoviToHdr10PlusDynamic].
 *
 * Orchestrates a complex pipeline:
 * 1. Extract HEVC using FFmpeg.
 * 2. Extract RPU binary using `dovi_tool`.
 * 3. Export RPU to JSON.
 * 4. Convert DoVi JSON to HDR10+ JSON using [DoviRpuToHdr10PlusConverter].
 * 5. Inject HDR10+ metadata and remux using `hdr10plus_tool` and FFmpeg.
 *
 * @property commandRunner Service for executing standalone commands.
 * @property toolDownloader Service to ensure external binaries are present.
 * @property mediaAnalyser Service to extract framerate and other properties.
 * @property converter Service that performs the mathematical conversion of metadata JSONs.
 */
class FfmpegDoviToHdr10PlusDynamic(
    private val commandRunner: CommandRunner,
    private val toolDownloader: ToolDownloader,
    private val mediaAnalyser: MediaAnalyser,
    private val converter: DoviRpuToHdr10PlusConverter = DoviRpuToHdr10PlusConverter(),
) : AbstractDoviPipelineRunner(), DoviToHdr10PlusDynamic {

    override val outputSpaceMultiplier: Double = 1.1
    override val tempSpaceMultiplier: Double = 1.0

    companion object {
        private val logger =
            LoggerFactory.getLogger(FfmpegDoviToHdr10PlusDynamic::class.java)
    }

    private var doviToolExe: File? = null
    private var hdr10PlusToolExe: File? = null

    override fun verifyDependencies(userNotifier: UserNotifier) {
        val (first, second) = toolDownloader.ensureToolsAreDownloaded()
        doviToolExe = first
        hdr10PlusToolExe = second
    }

    /**
     * Runs the dynamic HDR metadata conversion pipeline.
     */
    override fun convert(
        videoFile: File,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val uniqueProcessId = UUID.randomUUID().toString()
        // Use system temp dir to avoid special characters (commas, etc.) in path
        // that break dovi_tool's -d flag which uses commas as separators
        val tempDir =
            File(System.getProperty("java.io.tmpdir"), "temp_dovi_dyn_$uniqueProcessId")

        if (!tempDir.exists() && !tempDir.mkdirs()) {
            throw IllegalStateException(
                "Failed to create temporary directory for processing."
            )
        }

        try {
            val baseName = videoFile.nameWithoutExtension
            val extractedRpuFile = File(tempDir, "RPU.bin")
            val rpuJsonFile = File(tempDir, "RPU_export.json")
            val hdr10PlusJsonFile = File(tempDir, "hdr10plus_metadata.json")
            val finalOutputFile =
                OutputPathResolver.uniqueSiblingFile(
                    File(
                        videoFile.parentFile,
                        "${baseName}_HDR10Plus_Dynamic.${videoFile.extension}"
                    )
                )

            if (doviToolExe == null || hdr10PlusToolExe == null) {
                logger.warn("External tools not available. Aborting conversion.")
                userNotifier.showError(
                    "As ferramentas necessárias (dovi_tool, hdr10plus_tool) não foram encontradas. Conversão cancelada."
                )
                return
            }

            val doviToolPath = (doviToolExe ?: return).absolutePath
            val hdr10PlusToolPath = (hdr10PlusToolExe ?: return).absolutePath

            // ── Step 0: Analyze original file for framerate ─────────────
            logger.info("Analyzing original file for metadata...")
            val (_, videoStreams) = mediaAnalyser.analyse(videoFile)
            val fps = videoStreams.firstOrNull()?.frameRate ?: "24000/1001"
            logger.info("Detected framerate: $fps")

            logger.info("Starting optimized pipelined DoVi to HDR10+ Dynamic conversion for: ${videoFile.name}")

            // Comando base para extrair HEVC (reutilizado nas duas etapas de pipeline)
            val baseExtractCmd = buildBaseExtractCmd(videoFile)

            // Optimização: Pipe ffmpeg -> dovi_tool extract-rpu
            // Para não salvar o hevc enorme no disco apenas para extrair o RPU.
            val doviExtractCmd = listOf(
                doviToolPath, "extract-rpu", "-", "-o", extractedRpuFile.absolutePath
            )

            runPipeline(listOf(baseExtractCmd, doviExtractCmd))

            // ── Step 3: Export RPU to JSON ───────────────────────────────
            val exportCommand =
                arrayOf(
                    doviToolPath,
                    "export",
                    "-i",
                    extractedRpuFile.absolutePath,
                    "-d",
                    "all=${rpuJsonFile.absolutePath}"
                )
            val (first, second) = commandRunner.runCommand(exportCommand)
            if (first != 0) {
                throw RuntimeException(
                    "Failed to export RPU to JSON. $second"
                )
            }

            // ── Step 4: Convert DoVi JSON → HDR10+ JSON ─────────────────
            val framesConverted = converter.convert(rpuJsonFile, hdr10PlusJsonFile)
            if (framesConverted == 0) {
                throw RuntimeException(
                    "No frames were converted. The DoVi metadata may not contain the expected L1 data."
                )
            }

            // ── Step 5b: Optimização Pipeline Inject ─────────
            val tempBLFile = File(tempDir, "temp_bl.hevc")

            logger.info("Stripping Dolby Vision layers to temporary HEVC stream...")
            val doviRemoveCmd = listOf(
                doviToolPath, "remove", "-i", "-", "-o", tempBLFile.absolutePath
            )
            runPipeline(listOf(baseExtractCmd, doviRemoveCmd))

            if (!tempBLFile.exists() || tempBLFile.length() == 0L) {
                throw RuntimeException("Failed to generate the stripped HEVC stream.")
            }

            logger.info("Injecting HDR10+ metadata and remuxing...")
            val pipeInjectCmd = listOf(
                hdr10PlusToolPath, "inject", "-i", tempBLFile.absolutePath, "-j", hdr10PlusJsonFile.absolutePath, "-o", "-"
            )

            val pipeRemuxCmd = listOf(
                "ffmpeg", "-n",
                "-f", "hevc", "-r", fps, "-i", "-", // Read injected HEVC from stdin
                "-i", videoFile.absolutePath, // Read original file for audio/subs
                "-map", "0:v", "-map", "1:a?", "-map", "1:s?", "-map", "1:t?",
                "-c", "copy",
                finalOutputFile.absolutePath
            )

            runPipeline(listOf(pipeInjectCmd, pipeRemuxCmd))

            userNotifier.showInfo(
                messages.getString("dovi_convertido_dinamico_sucesso")
            )
        } finally {
            logger.info("Cleaning up temporary directory...")
            tempDir.deleteRecursively()
        }
    }
}
