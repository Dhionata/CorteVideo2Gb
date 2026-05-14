package cut

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.timeCalculator.TimeCalculator
import java.io.File
import mp4.converter.ConverterMp4
import org.slf4j.LoggerFactory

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
            val outputFilePattern =
                "${outputDir.path}/${mp4File.nameWithoutExtension} part %0d.mp4"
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
