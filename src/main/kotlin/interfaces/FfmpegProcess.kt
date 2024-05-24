package interfaces

import DefaultSegmentTimeCalculator
import FfmpegBitrateCalculator
import java.io.File

interface FfmpegProcessor {
    fun processVideo(
        selectedFile: File,
        bitrateCalculator: BitrateCalculator =
            FfmpegBitrateCalculator(),
        segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator(),
    )
}
