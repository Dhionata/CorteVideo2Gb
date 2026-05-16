package video.subtitle

import data.MediaAnalysisResult
import data.Message
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import data.timeCalculator.TimeCalculator
import java.io.File
import java.text.MessageFormat
import java.util.*
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider

/**
 * FFmpeg-based implementation of the [VideoSubtitle] interface for burning hardcoded subtitles.
 *
 * This class uses FFmpeg's subtitle filters (e.g., `-vf subtitles=...` or `-vf ass=...`) to permanently
 * render a subtitle file onto the video frames. It manages temporary file creation for the subtitle to avoid
 * path-related issues with FFmpeg filters and prompts the user for the preferred video codec for re-encoding.
 *
 * @property commandRunner The service responsible for executing external FFmpeg commands.
 * @property fileUtilities Utility class for managing file operations.
 * @property codecsProvider Provider to retrieve available video codecs for user selection.
 * @property userNotifier The service used to interact with the user and display warnings/errors.
 * @property streamsImplementations A set of stream utilities to verify format compatibility.
 * @property timeCalculator Utility for calculating durations for progress tracking.
 */
class FfmpegVideoSubtitle(
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val codecsProvider: CodecsProvider,
    private val userNotifier: UserNotifier,
    private val streamsImplementations: Set<Streams>,
    private val timeCalculator: TimeCalculator,
) : VideoSubtitle {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegVideoSubtitle::class.java)
    }

    /**
     * Executes the process of hardcoding subtitles into the video stream.
     *
     * It validates the subtitle file format, creates a safe temporary copy to avoid FFmpeg path issues,
     * constructs the complex FFmpeg command with the appropriate video filter (`-vf`), handles audio stream
     * mapping (potentially compressing unsupported ones to FLAC if necessary), and executes the command.
     *
     * @param analysisResult The pre-analyzed result of the source video file.
     * @param subtitleFile The subtitle file to be burned into the video.
     * @throws IllegalArgumentException If the original media file is missing from the [analysisResult].
     */
    override fun hardSubtitles(analysisResult: MediaAnalysisResult, subtitleFile: File) {
        val videoFile =
            analysisResult.mediaFile.originalFile
                ?: throw IllegalArgumentException(
                    "Original file not found in analysis result."
                )
        logger.info("Starting hard subtitle process for ${videoFile.name} with pre-analyzed data.")

        val streamsUtil = streamsImplementations.first()

        if (!streamsUtil.isSubtitleExtensionSupportedForHardcoding(subtitleFile)) {
            val message =
                MessageFormat.format(
                    Message().messages.getString("unsupported_subtitle_format"),
                    subtitleFile.extension
                )
            userNotifier.showError(message)
            logger.error(message)
            return
        }

        val availableCodecs = codecsProvider.getAvailableCodecs()

        val outputFile =
            fileUtilities.generateUniqueFileName(
                File(
                    videoFile.parentFile,
                    "${videoFile.nameWithoutExtension}_with_subs.mp4"
                )
            )

        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info("User selected codec for subtitle burn-in: $selectedCodec")

        val temporarySubtitleFile = prepareSubtitleFilterInput(videoFile.parentFile, subtitleFile)

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-hide_banner")
        command.add("-i")
        command.add(videoFile.path)

        try {
            val subtitleFilter = buildSubtitleFilter(temporarySubtitleFile)
            command.add("-vf")
            command.add(subtitleFilter)
            logger.debug("Applying subtitle filter: $subtitleFilter")

            command.add("-c:v")
            command.add(selectedCodec)

            command.add("-map")
            command.add("0:s?")

            if (selectedCodec.lowercase() == "av1_nvenc") {
                command.add("-cq:v")
                command.add("0")
                command.add("-b:v")
                command.add("0")
                command.add("-preset")
                command.add("medium")
            } else {
                command.add("-b:v")
                command.add("0")
                command.add("-preset")
                command.add("medium")
            }

            val audioStreams = analysisResult.audioStreams
            val unsupportedAudioStreams =
                audioStreams.filter { it.codec !in streamsUtil.supportedAudioCodecs }
            logger.info(
                "Found ${audioStreams.size} total audio streams, ${unsupportedAudioStreams.size} of which are unsupported and will be converted."
            )

            val streamIndexToFlacFileIndex =
                unsupportedAudioStreams
                    .mapIndexed { index, audioStream ->
                        audioStream.index?.toInt() to (index + 1)
                    }
                    .toMap()

            command.add("-map")
            command.add("0:v")

            audioStreams.forEach { audioStream ->
                val streamIndex = audioStream.index ?: error("Audio stream index not found")
                command.add("-map")
                command.add("0:$streamIndex")
            }

            audioStreams.forEachIndexed { i, audioStream ->
                val streamIndex =
                    audioStream.index?.toIntOrNull() ?: error("Audio stream index not found")
                val audioCodec =
                    if (streamIndexToFlacFileIndex.containsKey(streamIndex)) "flac" else "copy"
                command.add("-c:a:$i")
                command.add(audioCodec)
                if (audioCodec == "flac") {
                    command.add("-compression_level")
                    command.add("8")
                }
            }

            command.add("-c:s")
            command.add("mov_text")

            command.add("-map_metadata")
            command.add("0")
            command.add(outputFile.path)

            val durationInSeconds =
                analysisResult.mediaFile.duration?.let { timeCalculator.parseTimeToSeconds(it) }
            if (durationInSeconds == null) {
                logger.warn(
                    "Could not determine video duration for ${videoFile.name}. Progress bar may not be accurate."
                )
            }

            logger.info("Executing FFmpeg command for hard subtitling.")
            commandRunner.runCommand(
                command.toTypedArray(),
                videoFile.parentFile,
                totalDuration = durationInSeconds
            )
            logger.info("Hard subtitle process completed for ${videoFile.name}.")
        } finally {
            if (temporarySubtitleFile.exists() && !temporarySubtitleFile.delete()) {
                logger.warn(
                    "Failed to delete temporary subtitle copy {}",
                    temporarySubtitleFile.absolutePath
                )
            }
        }
    }

    /**
     * Prepares a temporary, sanitized copy of the subtitle file in the same directory as the video.
     *
     * FFmpeg's subtitle filter often struggles with complex absolute paths or special characters in filenames.
     * This method mitigates those issues by creating a temporary copy with a simple UUID-based name.
     *
     * @param videoDirectory The directory where the original video file resides.
     * @param subtitleFile The original subtitle file selected by the user.
     * @return A [File] pointing to the newly created temporary subtitle copy.
     */
    internal fun prepareSubtitleFilterInput(videoDirectory: File, subtitleFile: File): File {
        val sanitizedName = "subtitle_${UUID.randomUUID().toString().replace("-", "")}.${subtitleFile.extension.lowercase()}"
        val targetFile = File(videoDirectory, sanitizedName)
        val copiedFile = subtitleFile.copyTo(targetFile, overwrite = true)
        logger.info(
            "Prepared sanitized subtitle copy {} for filter processing.",
            copiedFile.absolutePath
        )
        return copiedFile
    }

    /**
     * Builds the appropriate FFmpeg video filter string based on the subtitle file extension.
     *
     * It properly escapes characters like colons, backslashes, and single quotes that have special
     * meaning within FFmpeg filter graphs.
     *
     * @param subtitleFile The sanitized temporary subtitle file.
     * @return A [String] representing the FFmpeg filter syntax (e.g., `ass='...'` or `subtitles='...'`).
     */
    internal fun buildSubtitleFilter(subtitleFile: File): String {
        val escapedSubtitlePath =
            subtitleFile.name.replace("\\", "\\\\").replace(":", "\\:").replace("'", "\\'")

        return if (subtitleFile.extension.equals("ass", ignoreCase = true)) {
            "ass='$escapedSubtitlePath'"
        } else {
            "subtitles='$escapedSubtitlePath'"
        }
    }
}
