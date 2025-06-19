package cut

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.Message
import data.bitrate.BitRateCalculator
import data.bitrate.FfprobeBitrateCalculator
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider
import video.combine.FfmpegVideoFlacCombiner
import video.combine.VideoFlacCombiner
import java.io.File
import java.util.*

class CutterTest {
    private val file: File = TODO("Implement Yours")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val streamsImplementations: Set<Streams> = setOf(
        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
    )
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)
    private val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)
    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
    private val videoFlacCombiner: VideoFlacCombiner = FfmpegVideoFlacCombiner(commandRunner, fileUtilities, codecsProvider, userNotifier, audioStreamToFlac)
    private val converterMp4: ConverterMp4 = FfmpegConverterMp4(commandRunner, audioStreamToFlac, videoFlacCombiner, fileUtilities, streamsImplementations)
    private val ffmpegCutter: Cutter = FfmpegCutter(bitRateCalculator, timeCalculator, converterMp4, commandRunner, fileUtilities)

    @Test
    fun cutTest() {
        Assertions.assertDoesNotThrow {
            ffmpegCutter.cut(file)
        }
    }
}
