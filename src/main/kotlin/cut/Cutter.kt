package cut

import data.bitrate.BitRateCalculator
import data.bitrate.FfprobeBitrateCalculator
import data.segment.DefaultSegmentTimeCalculator
import data.segment.SegmentTimeCalculator
import mp4.ConverterMp4
import mp4.FfprobeConverterMp4
import java.io.File

interface Cutter {
    fun cut(
        selectedFile: File,
        bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(),
        segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator(),
        converterMp4: ConverterMp4 = FfprobeConverterMp4(),
    )
}
