package cut

import data.bitrate.BitRateCalculator
import data.bitrate.FfprobeBitrateCalculator
import data.segment.DefaultTimeCalculator
import data.segment.TimeCalculator
import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import java.io.File

interface Cutter {
    fun cut(
        selectedFile: File,
        bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(),
        timeCalculator: TimeCalculator = DefaultTimeCalculator(),
        converterMp4: ConverterMp4 = FfmpegConverterMp4(),
    )
}
