package cut

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.bitrate.BitRateCalculator
import data.bitrate.FfprobeBitrateCalculator
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.segment.DefaultTimeCalculator
import data.segment.TimeCalculator
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import video.codecs.Codecs
import video.codecs.FfmpegCodecs
import video.codecs.FfmpegVideoCodec
import video.codecs.VideoCodec
import java.io.File

class CutterTest {
    private val file: File = TODO("Implement Yours")

    val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    val streamsImplementations: Set<Streams> = setOf(
        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
    )
    val userNotifier: UserNotifier = JOptionPaneUserNotifier()
    val progress: Progress = ProgressDefault(timeCalculator)
    val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress)
    val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)
    val fileUtilities: FileUtilities = FileUtilitiesDefault()
    val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)
    val codecs: Codecs = FfmpegCodecs()
    val videoCodec: VideoCodec = FfmpegVideoCodec(commandRunner, fileUtilities, codecs, userNotifier, audioStreamToFlac)

    val converterMp4: ConverterMp4 = FfmpegConverterMp4(commandRunner, audioStreamToFlac, videoCodec, fileUtilities, streamsImplementations)

    private val ffmpegCutter: Cutter = FfmpegCutter(bitRateCalculator, timeCalculator, converterMp4, commandRunner, fileUtilities)

    @Test
    fun cutTest() {
        Assertions.assertDoesNotThrow {
            ffmpegCutter.cut(file)
        }
    }
}
