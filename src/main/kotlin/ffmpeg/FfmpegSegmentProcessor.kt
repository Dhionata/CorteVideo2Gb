package ffmpeg

import data.FileUtilities
import interfaces.CommandRunner
import interfaces.SegmentProcessor
import interfaces.Streams
import java.io.File
import java.util.logging.Logger

class FfmpegSegmentProcessor : SegmentProcessor {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun processSegments(
        mp4File: File,
        parentDir: File,
        segmentTimeSeconds: Double,
        commandRunner: CommandRunner,
        streams: Streams
    ) {
        val outputDir = File(parentDir, mp4File.nameWithoutExtension)
        if (!outputDir.exists()) {
            outputDir.mkdir()
        }

        FileUtilities().openOnExit(outputDir)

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
                "-strict",
                "-2",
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
                segmentTime = segmentTime * 0.9 // Decrease segment time by 10%
                FileUtilities().clearDirectory(outputDir)
                logger.info("Decreased segmentTimeSeconds to $segmentTime")
            }
        }
    }

    private fun areAllSegmentsBelowLimit(outputDir: File, sizeLimit: Long = 2_000_000_000L): Boolean {
        val segmentFiles = outputDir.listFiles()?.filter { it.isFile } ?: emptyList()
        return segmentFiles.all { it.length() < sizeLimit }
    }
}
