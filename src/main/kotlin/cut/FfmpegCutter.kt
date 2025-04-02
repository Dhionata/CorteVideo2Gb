package cut

import data.bitrate.BitRateCalculator
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.segment.TimeCalculator
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import mp4.converter.ConverterMp4
import java.io.File
import java.util.logging.Logger

class FfmpegCutter : Cutter {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun cut(
        selectedFile: File,
        bitRateCalculator: BitRateCalculator,
        timeCalculator: TimeCalculator,
        converterMp4: ConverterMp4,
    ) {
        val mp4File = converterMp4.convertToMp4(selectedFile)
        logger.info("output .mp4 file: $mp4File")

        if (mp4File.length() < 2_000_000_000L) {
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
        commandRunner: CommandRunner = CommandRunnerDefault(),
        fileUtilities: FileUtilities = FileUtilitiesDefault(),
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

            val streamsImplementations = listOf<Streams>(FfprobeStreams(), MediainfoStreams())

            val streamTime = streamsImplementations.firstNotNullOf { impl ->
                impl.getVideoDurationInSeconds(mp4File).takeIf { it != 0.0 }
            }

            commandRunner.runCommand(ffmpegCommand.toTypedArray(), streamTime)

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
