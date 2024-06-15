package interfaces

import data.DefaultSegmentTimeCalculator
import ffmpeg.FfmpegSegmentProcessor
import ffprobe.FfprobeBitrateCalculator
import ffprobe.FfprobeMkvToMp4
import java.io.File

interface Processor {
    fun processVideo(
        selectedFile: File,
        bitrateCalculator: BitrateCalculator = FfprobeBitrateCalculator(),
        segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator(),
        mkvToMp4: MkvToMp4 = FfprobeMkvToMp4(),
        segmentProcessor: SegmentProcessor = FfmpegSegmentProcessor(),
    )
}
