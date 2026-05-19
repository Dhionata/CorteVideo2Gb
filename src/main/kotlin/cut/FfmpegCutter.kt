package cut

import cut.FfmpegCutter.Companion.MAX_FILE_SIZE_BYTES
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.timeCalculator.TimeCalculator
import java.io.File
import mp4.converter.ConverterMp4
import org.slf4j.LoggerFactory

/**
 * FFmpeg-based implementation of the [Cutter] interface.
 *
 * This class splits a video file into smaller segments if it exceeds a predefined maximum size
 * ([MAX_FILE_SIZE_BYTES]). It dynamically calculates the necessary segment duration based on the
 * total bitrate of the video and audio streams to target a safe segment size. It uses FFmpeg's
 * `segment` muxer to perform the actual cutting.
 *
 * @property timeCalculator Utility for calculating segment durations and parsing time strings.
 * @property converterMp4 Service to ensure the input file is in MP4 format before cutting.
 * @property commandRunner Service used to execute external FFmpeg commands.
 * @property fileUtilities Utility class for managing output directories.
 */
class FfmpegCutter(
    private val timeCalculator: TimeCalculator,
    private val converterMp4: ConverterMp4,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
) : Cutter {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegCutter::class.java)
        const val MAX_FILE_SIZE_BYTES: Long = 2_000_000_000L
        const val CUT_RETRY_SEGMENT_TIME_FACTOR: Double = 0.85
    }

    /**
     * Executes the cutting process.
     *
     * It first attempts to convert the file to MP4 if necessary. Then, it checks if the file size
     * exceeds the limit. If so, it calculates the optimal segment time and initiates the FFmpeg
     * segmentation process.
     *
     * @param selectedFile The original input video file to be cut.
     * @throws IllegalStateException If the total bitrate cannot be calculated, making it impossible
     *                               to determine segment duration.
     */
    override fun cut(
        selectedFile: File,
    ) {
        logger.info("Starting cut process for file: ${selectedFile.name}")

        val (mp4File, analysisResult) = converterMp4.convertToMp4(selectedFile)
        logger.info("File to be cut (after potential conversion): ${mp4File.name}")

        if (mp4File.length() < MAX_FILE_SIZE_BYTES) {
            logger.info(
                "File '${mp4File.name}' is smaller than $MAX_FILE_SIZE_BYTES bytes. No cutting needed."
            )
            return
        }

        val videoBitrate =
            analysisResult.videoStreams.firstOrNull()?.bitrate?.toDoubleOrNull()
                ?: run {
                    val fallbackBitrate =
                        analysisResult.mediaFile.bitrate?.toDoubleOrNull()
                            ?: 0.0
                    logger.warn(
                        "Could not find video stream bitrate. Falling back to overall media bitrate: $fallbackBitrate"
                    )
                    fallbackBitrate
                }

        val audioBitrate =
            analysisResult.audioStreams.sumOf { it.bitrate?.toDoubleOrNull() ?: 0.0 }
        val totalBitrate = videoBitrate + audioBitrate

        logger.info(
            "Using video bitrate: ${videoBitrate}bps, total audio bitrate: ${audioBitrate}bps. Combined bitrate for calculation: $totalBitrate bps"
        )
        if (totalBitrate <= 0) {
            logger.error(
                "Cannot cut file because total bitrate is zero or could not be calculated."
            )
            throw IllegalStateException(
                "Total bitrate for ${mp4File.name} is zero, cannot calculate segment time."
            )
        }

        // Apply a 15% safety margin to the max file size to account for container overhead.
        val targetSegmentSizeBytes = (MAX_FILE_SIZE_BYTES * 0.85).toLong()
        val initialSegmentTime =
            timeCalculator.calculateSegmentTime(totalBitrate, targetSegmentSizeBytes)
        logger.info(
            "Initial calculated segment time: $initialSegmentTime seconds for a target size of $targetSegmentSizeBytes bytes"
        )

        val durationInSeconds =
            analysisResult.mediaFile.duration?.let {
                timeCalculator.parseTimeToSeconds(it)
            }
        if (durationInSeconds == null) {
            logger.warn(
                "Could not determine video duration for ${mp4File.name}. Progress bar may not be shown."
            )
        }

        processSegments(mp4File, initialSegmentTime, durationInSeconds)
        logger.info("Finished cut process for file: ${selectedFile.name}")
    }

    private fun processSegments(
        mp4File: File,
        segmentTimeSeconds: Double,
        totalDuration: Double?,
    ) {
        val outputDir = File(mp4File.parent, mp4File.nameWithoutExtension)
        logger.info("Segments will be placed in directory: ${outputDir.absolutePath}")

        if (!outputDir.exists()) {
            val created = outputDir.mkdir()
            if (created) {
                logger.info("Output directory created successfully.")
            } else {
                logger.error(
                    "Failed to create output directory: ${outputDir.absolutePath}"
                )
                throw IllegalStateException(
                    "Could not create directory for segments: ${outputDir.absolutePath}"
                )
            }
        }

        fileUtilities.openOnExit(outputDir)

        var currentSegmentTime = segmentTimeSeconds
        var attempt = 1

        while (true) {
            logger.info(
                "Segmentation attempt #$attempt with segment time: $currentSegmentTime seconds."
            )
            val escapedOutputDirPath = outputDir.path.replace("%", "%%")
            val escapedBaseName = mp4File.nameWithoutExtension.replace("%", "%%")
            val outputFilePattern =
                "$escapedOutputDirPath/$escapedBaseName part %0d.mp4"
            logger.info("Using output file pattern: $outputFilePattern")

            val ffmpegCommand =
                arrayOf(
                    "ffmpeg",
                    "-hide_banner",
                    "-i",
                    mp4File.path,
                    "-c",
                    "copy",
                    "-map",
                    "0:v",
                    "-map",
                    "0:a",
                    "-map",
                    "0:s?",
                    "-map_metadata",
                    "0",
                    "-f",
                    "segment",
                    "-segment_time",
                    currentSegmentTime.toString(),
                    "-reset_timestamps",
                    "1",
                    outputFilePattern
                )

            commandRunner.runCommand(ffmpegCommand, totalDuration = totalDuration)

            if (areAllSegmentsBelowLimit(outputDir)) {
                logger.info(
                    "All segments are below the size limit. Segmentation successful."
                )
                break
            } else {
                logger.warn(
                    "One or more segments exceeded the size limit. Retrying with a smaller segment time."
                )
                currentSegmentTime *= CUT_RETRY_SEGMENT_TIME_FACTOR
                fileUtilities.clearDirectory(outputDir)
                logger.info(
                    "Decreased segment time to $currentSegmentTime seconds for next attempt."
                )
                attempt++
            }
        }
    }

    private fun areAllSegmentsBelowLimit(
        outputDir: File,
        sizeLimit: Long = MAX_FILE_SIZE_BYTES,
    ): Boolean {
        val segmentFiles = outputDir.listFiles()?.filter { it.isFile } ?: emptyList()
        if (segmentFiles.isEmpty()) {
            logger.warn(
                "No segment files found in output directory after segmentation command."
            )
            return false
        }
        logger.info(
            "Checking ${segmentFiles.size} generated segments against size limit of $sizeLimit bytes."
        )
        return segmentFiles.all {
            val isBelow = it.length() < sizeLimit
            if (!isBelow) {
                logger.warn(
                    "Segment '${it.name}' is too large: ${it.length()} bytes."
                )
            }
            isBelow
        }
    }
}
