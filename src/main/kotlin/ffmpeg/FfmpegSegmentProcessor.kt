package ffmpeg

import FileUtilities
import interfaces.FfmpegCommandRunner
import interfaces.SegmentProcessor
import java.io.File
import java.util.logging.Logger

class FfmpegSegmentProcessor(private val commandRunner: FfmpegCommandRunner = FfmpegCommandRunnerImp()) :
    SegmentProcessor {
    private val logger = Logger.getLogger(this::class.java.name)

    override fun processSegments(mp4File: File, parentDir: File, segmentTimeSeconds: Double) {
        val outputDir = File(parentDir, mp4File.nameWithoutExtension)
        if (!outputDir.exists()) {
            outputDir.mkdir()
        }

        var segmentTime = segmentTimeSeconds
        while (true) {
            val outputFilePattern = "${outputDir.absolutePath}/${mp4File.nameWithoutExtension}_part%0d.mp4"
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

            commandRunner.runCommand(ffmpegCommand)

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
