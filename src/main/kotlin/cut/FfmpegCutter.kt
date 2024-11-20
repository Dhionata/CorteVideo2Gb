package cut

import data.bitrate.BitRateCalculator
import data.command.CommandRunner
import data.command.CommandRunnerImp
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.segment.SegmentTimeCalculator
import data.streams.FfprobeStreams
import data.streams.Streams
import mp4.ConverterMp4
import java.io.File
import java.util.logging.Logger

class FfmpegCutter : Cutter {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun cut(
        selectedFile: File,
        bitRateCalculator: BitRateCalculator,
        segmentTimeCalculator: SegmentTimeCalculator,
        converterMp4: ConverterMp4,
    ) {
        val mp4File = converterMp4.convertToMp4(selectedFile)
        logger.info("output .mp4 file path: ${mp4File.absolutePath}")

        if (mp4File.length() < 2_000_000_000L) {
            return
        }

        val bitRate = bitRateCalculator.calculateBitRate(mp4File)
        val segmentTimeSeconds = segmentTimeCalculator.calculateSegmentTime(bitRate)

        processSegments(mp4File, segmentTimeSeconds)
    }

    private fun processSegments(
        mp4File: File,
        segmentTimeSeconds: Double,
        commandRunner: CommandRunner = CommandRunnerImp(),
        streams: Streams = FfprobeStreams(),
        fileUtilities: FileUtilities = FileUtilitiesDefault(),
    ) {
        val outputDir = File(mp4File.parent, mp4File.nameWithoutExtension)

        if (!outputDir.exists()) {
            outputDir.mkdir()
        }

        fileUtilities.openOnExit(outputDir)

        var segmentTime = segmentTimeSeconds

        while (true) {
            val outputFilePattern = "${outputDir.absolutePath}/${mp4File.nameWithoutExtension} part %0d.mp4"
            logger.info("outputFilePattern: $outputFilePattern")

            val ffmpegCommand = mutableListOf<String>(
                "ffmpeg", "-i", mp4File.absolutePath, "-c", "copy", "-map", "0"
            )

            ffmpegCommand.add("-map_metadata")
            ffmpegCommand.add("0")

            ffmpegCommand.addAll(
                listOf(
                    "-f", "segment", "-segment_time", segmentTime.toString(), "-reset_timestamps", "1", outputFilePattern
                )
            )

            logger.info("processSegments ffmpeg command: ${ffmpegCommand.joinToString(" ")}")

            commandRunner.runCommand(
                ffmpegCommand.toTypedArray(), streams.getDuration(mp4File)
            )

            if (areAllSegmentsBelowLimit(outputDir)) {
                break
            } else {
                segmentTime = segmentTime * 0.9
                fileUtilities.clearDirectory(outputDir)
                logger.info("Decreased segmentTimeSeconds to $segmentTime")
            }
        }
    }

    private fun areAllSegmentsBelowLimit(outputDir: File, sizeLimit: Long = 2_000_000_000L): Boolean {
        val segmentFiles = outputDir.listFiles()?.filter { it.isFile } ?: emptyList()

        return segmentFiles.all { it.length() < sizeLimit }
    }
}
