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
        val mp4File = converterMp4.convertToMp4(selectedFile)
        logger.info("output .mp4 file: $mp4File")

        if (mp4File.length() < MAX_FILE_SIZE_BYTES) {
            logger.info("${mp4File.name} < 2GB")
            return
        }

        val bitRate = bitRateCalculator.calculateBitRate(mp4File)
        val segmentTimeSeconds = timeCalculator.calculateSegmentTime(bitRate)

        processSegments(mp4File, segmentTimeSeconds)
    }

    private fun processSegments(
        mp4File: File,
        segmentTimeSeconds: Double,
    ) {
        val outputDir = File(mp4File.parent, mp4File.nameWithoutExtension)

        if (!outputDir.exists()) {
            outputDir.mkdir()

            if (outputDir.exists()) {
                logger.info("$outputDir created")
            } else {
                logger.warning("$outputDir NOT CREATED")
            }
        }

        fileUtilities.openOnExit(outputDir)

        var segmentTime = segmentTimeSeconds

        while (true) {
            val outputFilePattern = "${outputDir.path}/${mp4File.nameWithoutExtension} part %0d.mp4"
            logger.info("outputFilePattern: $outputFilePattern")

            val ffmpegCommand = mutableListOf<String>(
                "ffmpeg",
                "-hide_banner",
                "-i",
                mp4File.path,
                "-c",
                "copy",
                "-map",
                "0",
                "-map_metadata",
                "0",
                "-f",
                "segment",
                "-segment_time",
                segmentTime.toString(),
                "-reset_timestamps",
                "1",
                outputFilePattern
            )

            commandRunner.runCommand(ffmpegCommand.toTypedArray())

            if (areAllSegmentsBelowLimit(outputDir)) {
                break
            } else {
                segmentTime = segmentTime * CUT_RETRY_SEGMENT_TIME_FACTOR
                fileUtilities.clearDirectory(outputDir)
                logger.info("Decreased segmentTimeSeconds to $segmentTime")
            }
        }
    }

    private fun areAllSegmentsBelowLimit(outputDir: File, sizeLimit: Long = MAX_FILE_SIZE_BYTES): Boolean {
        val segmentFiles = outputDir.listFiles()?.filter { it.isFile } ?: emptyList()

        return segmentFiles.all { it.length() < sizeLimit }
    }
}
