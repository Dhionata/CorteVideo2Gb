package interfaces

import DefaultSegmentTimeCalculator
import ffprobe.FfprobeBitrateCalculator
import java.io.File

interface FfmpegProcessor {
    fun processVideo(
        selectedFile: File,
        bitrateCalculator: BitrateCalculator = FfprobeBitrateCalculator(),
        segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator(),
    )
}
