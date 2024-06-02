package ffmpeg

import ffprobe.FfprobeMkvToMp4
import interfaces.BitrateCalculator
import interfaces.FfmpegProcessor
import interfaces.SegmentTimeCalculator
import java.io.File
import java.util.logging.Logger

class FfmpegProcessorImp : FfmpegProcessor {
    private val logger = Logger.getLogger(this::class.java.name)
    private val ffprobeMkvToMp4 = FfprobeMkvToMp4()
    private val ffmpegSegmentProcessor = FfmpegSegmentProcessor()

    override fun processVideo(
        selectedFile: File,
        bitrateCalculator: BitrateCalculator,
        segmentTimeCalculator: SegmentTimeCalculator,
    ) {
        val fileName = selectedFile.nameWithoutExtension
        val parentDir = selectedFile.parentFile

        val outputFilePath = ffprobeMkvToMp4.convertToMp4(selectedFile, parentDir, fileName)
        logger.info("outputFilePath: $outputFilePath")

        val mp4File = File(parentDir, "$fileName.mp4")
        if (mp4File.length() < 2_000_000_000L) {
            return
        }

        val bitrate = bitrateCalculator.calculateBitrate(mp4File)
        var segmentTimeSeconds = segmentTimeCalculator.calculateSegmentTime(bitrate)

        ffmpegSegmentProcessor.processSegments(mp4File, parentDir, fileName, segmentTimeSeconds)
    }
}
