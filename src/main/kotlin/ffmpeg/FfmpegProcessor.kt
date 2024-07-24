package ffmpeg

import interfaces.BitrateCalculator
import interfaces.MkvToMp4
import interfaces.Processor
import interfaces.SegmentProcessor
import interfaces.SegmentTimeCalculator
import java.io.File
import java.util.logging.Logger

class FfmpegProcessor : Processor {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun processVideo(
        selectedFile: File,
        bitrateCalculator: BitrateCalculator,
        segmentTimeCalculator: SegmentTimeCalculator,
        mkvToMp4: MkvToMp4,
        segmentProcessor: SegmentProcessor,
    ) {
        val mp4File = mkvToMp4.convertToMp4(selectedFile)
        logger.info("output .mp4 file path: ${mp4File.absolutePath}")

        if (mp4File.length() < 2_000_000_000L) {
            return
        }

        val bitrate = bitrateCalculator.calculateBitrate(mp4File)
        var segmentTimeSeconds = segmentTimeCalculator.calculateSegmentTime(bitrate)

        segmentProcessor.processSegments(mp4File, segmentTimeSeconds)
    }
}
