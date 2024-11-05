package ffmpeg

import data.FileUtilitiesDefault
import interfaces.CommandRunner
import interfaces.FileUtilities
import interfaces.SegmentProcessor
import interfaces.Streams
import java.io.File
import java.util.logging.Logger

class FfmpegSegmentProcessor(private val fileUtilities: FileUtilities = FileUtilitiesDefault()) : SegmentProcessor {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun processSegments(
        mp4File: File,
        segmentTimeSeconds: Double,
        commandRunner: CommandRunner,
        streams: Streams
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

            val ffmpegCommand = arrayOf(
                "ffmpeg",
                "-i",
                mp4File.absolutePath,
                "-c",
                "copy",
                "-map",
                "0",
                "-f",
                "segment",
                "-segment_time",
                segmentTime.toString(),
                "-reset_timestamps",
                "1",
                outputFilePattern
            )

            commandRunner.runCommand(
                ffmpegCommand, streams.getDuration(mp4File)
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
