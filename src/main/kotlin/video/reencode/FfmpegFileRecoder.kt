package video.reencode

import data.MediaAnalysisResult
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.audio.AudioStream
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.*
import kotlin.math.pow
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider

/**
 * FFmpeg-based implementation of the [FileRecoder] interface.
 *
 * This class handles the re-encoding of video files, allowing users to select a target codec
 * and optionally compress the video to fit within a specific target file size (in GB).
 * It preserves the original audio streams (converting PCM to FLAC if wrapping in an MP4 container)
 * and attempts to preserve subtitles and metadata.
 *
 * @property codecsProvider Service used to discover available video codecs.
 * @property userNotifier Service to interact with the user for codec and extension selection.
 * @property commandRunner Service used to execute external FFmpeg commands.
 * @property fileUtilities Utility class for managing output files and generating unique filenames.
 * @property timeCalculator Utility used to calculate durations for progress tracking.
 */
class FfmpegFileRecoder(
    private val codecsProvider: CodecsProvider,
    private val userNotifier: UserNotifier,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val timeCalculator: TimeCalculator,
) : FileRecoder {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegFileRecoder::class.java)
        private val SAFE_EXTENSION = Regex("^[a-z0-9]{1,10}$")
    }

    /**
     * Executes the FFmpeg re-encoding process.
     *
     * It dynamically calculates the necessary video bitrate if [desiredSizeInGB] is provided,
     * builds the complex FFmpeg command (mapping streams, applying presets), and runs the process.
     *
     * @param analysisResult Pre-computed metadata analysis of the source file.
     * @param desiredSizeInGB Optional target size in Gigabytes. If provided, the video bitrate
     *                        is constrained to hit this target. If `null`, it attempts to use
     *                        the original bitrate or relies on the encoder's constant quality defaults.
     * @return A [File] pointing to the newly re-encoded video.
     * @throws IllegalArgumentException If the original file cannot be found in the analysis result.
     * @throws IllegalStateException If the video duration is invalid (preventing bitrate calculation).
     */
    override fun recodeFile(analysisResult: MediaAnalysisResult, desiredSizeInGB: Double?): File {
        val inputFile = analysisResult.mediaFile.originalFile ?: throw IllegalArgumentException("Original file not found in analysis result.")
        logger.info("Starting recode for ${inputFile.name} with pre-analyzed data.")

        val availableCodecs = codecsProvider.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info("User selected codec: $selectedCodec")

        val audioStreams = analysisResult.audioStreams
        val durationString = analysisResult.mediaFile.duration
        val durationInSeconds = durationString?.let { timeCalculator.parseTimeToSeconds(it) } ?: 0.0

        if (durationInSeconds <= 0) {
            throw IllegalStateException("Video duration could not be determined, cannot recode.")
        }

        logger.info("Video duration: $durationInSeconds seconds")
        logger.info("Found ${audioStreams.size} audio streams.")

        val videoBitrate = if (desiredSizeInGB == null) {
            val originalBitrate = analysisResult.videoStreams.firstOrNull()?.bitrate?.toDoubleOrNull()
                ?: analysisResult.mediaFile.bitrate?.toDoubleOrNull()
            logger.info("Desired size not specified. Using original bitrate: $originalBitrate bps")
            originalBitrate ?: 0.0
        } else {
            val totalTargetBitrate = desiredSizeInGB * 8 * 1024.0.pow(3) / durationInSeconds
            val audioBitrate = audioStreams.sumOf { stream ->
                val br = stream.bitrate?.replace("k", "000")?.replace("kb/s", "000")?.replace(" ", "")?.toDoubleOrNull()
                br ?: 192000.0 // Default to 192kbps per audio stream if missing
            }
            // Allocate remaining space for video, with a 7% safety margin for container formatting and subtitle/metadata overhead
            val rawVideoBitrate = (totalTargetBitrate - audioBitrate) * 0.93
            val videoBitrate = rawVideoBitrate.coerceAtLeast(150000.0) // Clamp to a minimum of 150kbps
            logger.info("Total target bitrate: $totalTargetBitrate bps, accumulated audio bitrate: $audioBitrate bps")
            logger.info("Calculated raw video bitrate: $rawVideoBitrate bps. Coerced to: $videoBitrate bps")
            if (rawVideoBitrate < 150000.0) {
                logger.warn("Calculated raw video bitrate was too low ($rawVideoBitrate bps). Coerced to 150kbps to ensure encoding does not fail. Note: output file might slightly exceed desiredSizeInGB.")
            }
            videoBitrate
        }

        if (videoBitrate <= 0.0) {
            logger.warn("Could not determine a valid video bitrate. Using Constant Quality mode if applicable.")
        }

        val requestedExtension = normalizeExtension(
            inputFile.extension,
            userNotifier.whichExtension(inputFile.extension)
        )

        val outputFile = fileUtilities.generateUniqueFileName(
            File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_recoded.$requestedExtension"),
        )

        val ffmpegCommand = buildFfmpegCommand(
            inputFile, outputFile, selectedCodec, audioStreams, videoBitrate
        )

        logger.info("Executing FFmpeg command for recode.")
        commandRunner.runCommand(ffmpegCommand.toTypedArray(), totalDuration = durationInSeconds)
        logger.info("Recode process completed for ${inputFile.name}.")
        return outputFile
    }

    private fun buildFfmpegCommand(
        inputFile: File,
        outputFile: File,
        selectedCodec: String,
        audioStreams: List<AudioStream>,
        videoBitrate: Double,
    ): List<String> {
        val ffmpegCommand = mutableListOf<String>()
        ffmpegCommand.add("ffmpeg")
        ffmpegCommand.add("-hide_banner")
        ffmpegCommand.add("-n")
        ffmpegCommand.add("-i")
        ffmpegCommand.add(inputFile.path)

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:v:0")

        audioStreams.forEach { audioStream ->
            val index = audioStream.index ?: throw IllegalStateException("Audio stream index is missing for stream with title: ${audioStream.title}")
            ffmpegCommand.add("-map")
            ffmpegCommand.add("0:$index")
        }
        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:s?")

        ffmpegCommand.add("-c:v")
        ffmpegCommand.add(selectedCodec)

        ffmpegCommand.add("-b:v")
        ffmpegCommand.add(videoBitrate.toString())

        ffmpegCommand.add("-c:s")

        if (outputFile.extension.equals("mp4", ignoreCase = true)) {
            ffmpegCommand.add("mov_text")
        } else {
            ffmpegCommand.add("copy")
        }

        val codecPresetMap = mapOf(
            "libsvtav1" to "8",
            "av1_nvenc" to "p4", // Adjusted from p7 to p4 (medium) for speed
            "hevc_nvenc" to "p4", // Adjusted from p7 to p4 (medium) for speed
            "libx264" to "medium",
            "libx265" to "medium"
        )

        ffmpegCommand.add("-preset")

        val preset = codecPresetMap[selectedCodec] ?: "medium"
        ffmpegCommand.add(preset)

        audioStreams.forEachIndexed { i, audioStream ->
            val outputContainerExtension = outputFile.extension.lowercase()
            val audioCodec = if (audioStream.codec?.contains("pcm", true) == true && outputContainerExtension == "mp4") {
                logger.info("Audio stream ${audioStream.index} is PCM and output is MP4. Converting to FLAC.")
                "flac"
            } else {
                "copy"
            }
            ffmpegCommand.add("-c:a:$i")
            ffmpegCommand.add(audioCodec)

            if (audioCodec == "flac") {
                ffmpegCommand.add("-compression_level")
                ffmpegCommand.add("5")
            }
        }

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")
        ffmpegCommand.add("-map_chapters")
        ffmpegCommand.add("0")

        ffmpegCommand.add(outputFile.path)
        return ffmpegCommand
    }

    private fun normalizeExtension(originalExtension: String, requestedExtension: String): String {
        val normalized = requestedExtension.trim().removePrefix(".").lowercase(Locale.ROOT)
        val fallback = originalExtension.trim().removePrefix(".").lowercase(Locale.ROOT)
        val extension = normalized.ifBlank { fallback }
        require(extension.matches(SAFE_EXTENSION)) {
            "Invalid output extension. Use only 1 to 10 letters or numbers, without a path."
        }
        return extension
    }
}
