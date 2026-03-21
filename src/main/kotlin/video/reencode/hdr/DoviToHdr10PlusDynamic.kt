package video.reencode.hdr

import data.MediaAnalyser
import data.command.CommandRunner
import dependencies.installer.ToolDownloader
import java.io.File
import java.util.*
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier

/**
 * Converts Dolby Vision dynamic metadata to HDR10+ dynamic metadata using the full pipeline:
 * 1. ffmpeg: Extract HEVC from MKV
 * 2. dovi_tool extract-rpu: Extract RPU binary
 * 3. dovi_tool export: Export RPU as JSON
 * 4. DoviRpuToHdr10PlusConverter: Convert DoVi JSON → HDR10+ JSON (custom Kotlin code)
 * 5. hdr10plus_tool inject: Inject HDR10+ metadata into HEVC stream
 * 6. ffmpeg: Remux with original audio/subtitles
 */
interface DoviToHdr10PlusDynamic {
    fun verifyDependencies(userNotifier: UserNotifier)
    fun convert(videoFile: File, userNotifier: UserNotifier, messages: ResourceBundle)
}

class FfmpegDoviToHdr10PlusDynamic(
    private val commandRunner: CommandRunner,
    private val toolDownloader: ToolDownloader,
    private val mediaAnalyser: MediaAnalyser,
    private val converter: DoviRpuToHdr10PlusConverter = DoviRpuToHdr10PlusConverter(),
) : DoviToHdr10PlusDynamic {

    companion object {
        private val logger =
            LoggerFactory.getLogger(FfmpegDoviToHdr10PlusDynamic::class.java)
    }

    private var doviToolExe: File? = null
    private var hdr10PlusToolExe: File? = null

    override fun verifyDependencies(userNotifier: UserNotifier) {
        val tools = toolDownloader.ensureToolsAreDownloaded()
        doviToolExe = tools.first
        hdr10PlusToolExe = tools.second
    }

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
            val extractedHevcFile = File(tempDir, "$baseName.hevc")
            val cleanedHevcFile = File(tempDir, "${baseName}_cleaned.hevc")
            val extractedRpuFile = File(tempDir, "RPU.bin")
            val rpuJsonFile = File(tempDir, "RPU_export.json")
            val hdr10PlusJsonFile = File(tempDir, "hdr10plus_metadata.json")
            val injectedHevcFile = File(tempDir, "${baseName}_hdr10plus.hevc")
            val finalOutputFile =
                File(
                    videoFile.parentFile,
                    "${baseName}_HDR10Plus_Dynamic.${videoFile.extension}"
                )

            if (doviToolExe == null || hdr10PlusToolExe == null) {
                logger.warn("External tools not available. Aborting conversion.")
                userNotifier.showError(
                    "As ferramentas necessárias (dovi_tool, hdr10plus_tool) não foram encontradas. Conversão cancelada."
                )
                return
            }

            val doviToolPath = doviToolExe!!.absolutePath
            val hdr10PlusToolPath = hdr10PlusToolExe!!.absolutePath

            // ── Step 0: Analyze original file for framerate ─────────────
            logger.info("Analyzing original file for metadata...")
            val analysis = mediaAnalyser.analyse(videoFile)
            val fps = analysis.videoStreams.firstOrNull()?.frameRate ?: "24000/1001"
            logger.info("Detected framerate: $fps")

            // ── Step 1: Extract HEVC stream from container ──────────────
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
                throw RuntimeException(
                    "Failed to extract HEVC stream. ${extractResult.second}"
                )
            }

            // ── Step 2: Extract DoVi RPU ────────────────────────────────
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
                    "Failed to extract DoVi RPU. ${extractRpuResult.second}"
                )
            }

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
            val exportResult = commandRunner.runCommand(exportCommand)
            if (exportResult.first != 0) {
                throw RuntimeException(
                    "Failed to export RPU to JSON. ${exportResult.second}"
                )
            }

            // ── Step 4: Convert DoVi JSON → HDR10+ JSON ─────────────────
            val framesConverted = converter.convert(rpuJsonFile, hdr10PlusJsonFile)
            if (framesConverted == 0) {
                throw RuntimeException(
                    "No frames were converted. The DoVi metadata may not contain the expected L1 data."
                )
            }

            // ── Step 5a: Strip original DoVi RPU from HEVC ───────────────
            val removeRpuCommand =
                arrayOf(
                    doviToolPath,
                    "remove",
                    "-i",
                    extractedHevcFile.absolutePath,
                    "-o",
                    cleanedHevcFile.absolutePath
                )
            val removeRpuResult = commandRunner.runCommand(removeRpuCommand)
            if (removeRpuResult.first != 0) {
                throw RuntimeException(
                    "Failed to strip original RPU. ${removeRpuResult.second}"
                )
            }

            // ── Step 5b: Inject HDR10+ metadata into HEVC stream ─────────
            val injectCommand =
                arrayOf(
                    hdr10PlusToolPath,
                    "inject",
                    "-i",
                    cleanedHevcFile.absolutePath,
                    "-j",
                    hdr10PlusJsonFile.absolutePath,
                    "-o",
                    injectedHevcFile.absolutePath
                )
            val injectResult = commandRunner.runCommand(injectCommand)
            if (injectResult.first != 0) {
                throw RuntimeException(
                    "Failed to inject HDR10+ metadata. ${injectResult.second}"
                )
            }

            // ── Step 6: Remux with original audio and subtitles ─────────

            // Step 6a: Heal raw HEVC into a temporary MP4 with generated timestamps
            // MP4 muxer is very robust for raw HEVC annex-b and missing timestamps.
            val healedVideoFile = File(tempDir, "${baseName}_healed.mp4")
            val healCommand =
                arrayOf(
                    "ffmpeg",
                    "-y",
                    "-f",
                    "hevc",
                    "-r",
                    fps,
                    "-i",
                    injectedHevcFile.absolutePath,
                    "-c",
                    "copy",
                    healedVideoFile.absolutePath
                )
            val healResult = commandRunner.runCommand(healCommand)
            if (healResult.first != 0) {
                throw RuntimeException(
                    "Failed to heal HEVC stream timestamps. ${healResult.second}"
                )
            }

            // Step 6b: Merge healed video with original audio, subtitles, and
            // attachments
            val remuxCommand =
                arrayOf(
                    "ffmpeg",
                    "-y",
                    "-i",
                    videoFile.absolutePath,
                    "-i",
                    healedVideoFile.absolutePath,
                    "-map",
                    "1:v", // Take healed video
                    "-map",
                    "0:a?", // Original audio
                    "-map",
                    "0:s?", // Original subtitles
                    "-map",
                    "0:t?", // Original attachments
                    "-c",
                    "copy",
                    finalOutputFile.absolutePath
                )
            val remuxResult = commandRunner.runCommand(remuxCommand)
            if (remuxResult.first != 0) {
                throw RuntimeException(
                    "Failed to remux the final file. ${remuxResult.second}"
                )
            }

            userNotifier.showInfo(
                messages.getString("dovi_convertido_dinamico_sucesso")
            )
        } finally {
            logger.info("Cleaning up temporary directory...")
            tempDir.deleteRecursively()
        }
    }
}
