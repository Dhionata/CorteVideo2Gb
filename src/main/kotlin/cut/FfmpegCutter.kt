package cut

import data.bitrate.BitRateCalculator
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.timeCalculator.TimeCalculator
import mp4.converter.ConverterMp4
import java.io.File
import java.util.logging.Logger

class FfmpegCutter(
    private val bitRateCalculator: BitRateCalculator,
    private val timeCalculator: TimeCalculator,
    private val converterMp4: ConverterMp4,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
) : Cutter {
    private val logger = Logger.getLogger(this.javaClass.name)

    companion object AppConstants {
        const val MAX_FILE_SIZE_BYTES: Long = 2_000_000_000L
        const val CUT_RETRY_SEGMENT_TIME_FACTOR: Double = 0.9
    }

    override fun cut(
        selectedFile: File,
    ) {
        logger.info("Starting cut process for file: ${selectedFile.name}")
        val mp4File = converterMp4.convertToMp4(selectedFile)
        logger.info("File to be cut (after potential conversion): ${mp4File.name}")

        if (mp4File.length() < MAX_FILE_SIZE_BYTES) {
            logger.info("File '${mp4File.name}' is smaller than $MAX_FILE_SIZE_BYTES bytes. No cutting needed.")
            return
        }

        val bitRate = bitRateCalculator.calculateBitRate(mp4File)
        logger.info("Calculated bitrate for '${mp4File.name}': $bitRate bps")
        if (bitRate <= 0) {
            logger.severe("Cannot cut file because bitrate is zero or could not be calculated.")
            throw IllegalStateException("Bitrate for ${mp4File.name} is zero, cannot calculate segment time.")
        }

        val initialSegmentTime = timeCalculator.calculateSegmentTime(bitRate)
        logger.info("Initial calculated segment time: $initialSegmentTime seconds")

        processSegments(mp4File, initialSegmentTime)
        logger.info("Finished cut process for file: ${selectedFile.name}")
    }

    private fun processSegments(
        mp4File: File,
        segmentTimeSeconds: Double,
    ) {
        val outputDir = File(mp4File.parent, mp4File.nameWithoutExtension)
        logger.info("Segments will be placed in directory: ${outputDir.absolutePath}")

        if (!outputDir.exists()) {
            val created = outputDir.mkdir()
            if (created) {
                logger.info("Output directory created successfully.")
            } else {
                logger.severe("Failed to create output directory: ${outputDir.absolutePath}")
                throw IllegalStateException("Could not create directory for segments: ${outputDir.absolutePath}")
            }
        }

        fileUtilities.openOnExit(outputDir)

        var currentSegmentTime = segmentTimeSeconds
        var attempt = 1

        while (true) {
            logger.info("Segmentation attempt #$attempt with segment time: $currentSegmentTime seconds.")
            val outputFilePattern = "${outputDir.path}/${mp4File.nameWithoutExtension} part %0d.mp4"
            logger.info("Using output file pattern: $outputFilePattern")

            val ffmpegCommand = arrayOf(
                "ffmpeg",
                "-hide_banner",
                "-i", mp4File.path,
                "-c", "copy",
                "-map", "0",
                "-map_metadata", "0",
                "-f", "segment",
                "-segment_time", currentSegmentTime.toString(),
                "-reset_timestamps", "1",
                outputFilePattern
            )

            commandRunner.runCommand(ffmpegCommand)

            if (areAllSegmentsBelowLimit(outputDir)) {
                logger.info("All segments are below the size limit. Segmentation successful.")
                break
            } else {
                logger.warning("One or more segments exceeded the size limit. Retrying with a smaller segment time.")
                currentSegmentTime *= CUT_RETRY_SEGMENT_TIME_FACTOR
                fileUtilities.clearDirectory(outputDir)
                logger.info("Decreased segment time to $currentSegmentTime seconds for next attempt.")
                attempt++
            }
        }
    }

    private fun areAllSegmentsBelowLimit(outputDir: File, sizeLimit: Long = MAX_FILE_SIZE_BYTES): Boolean {
        val segmentFiles = outputDir.listFiles()?.filter { it.isFile } ?: emptyList()
        if (segmentFiles.isEmpty()) {
            logger.warning("No segment files found in output directory after segmentation command.")
            return false
        }
        logger.info("Checking ${segmentFiles.size} generated segments against size limit of $sizeLimit bytes.")
        return segmentFiles.all {
            val isBelow = it.length() < sizeLimit
            if (!isBelow) {
                logger.warning("Segment '${it.name}' is too large: ${it.length()} bytes.")
            }
            isBelow
        }
    }
}
