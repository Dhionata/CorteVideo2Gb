package cut

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.MediaAnalyser
import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.*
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

class CutterTest {
    private val file: File = File("src/test/resources/test.mkv")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(progress)
    private val streamsImplementations: Set<Streams> = setOf(
        FfprobeStreams(commandRunner), MediainfoStreams(commandRunner)
    )
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val mediaAnalyser = MediaAnalyser(streamsImplementations)
    private val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner)
    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
    private val videoFlacCombiner: VideoFlacCombiner = FfmpegVideoFlacCombiner(commandRunner, fileUtilities, codecsProvider, userNotifier, audioStreamToFlac, timeCalculator)
    private val converterMp4: ConverterMp4 = FfmpegConverterMp4(commandRunner, audioStreamToFlac, videoFlacCombiner, fileUtilities, mediaAnalyser, timeCalculator)
    private val ffmpegCutter: Cutter = FfmpegCutter(timeCalculator, converterMp4, commandRunner, fileUtilities)

    @Test
    fun cutTest() {
        Assertions.assertDoesNotThrow {
            ffmpegCutter.cut(file)
        }
    }
}
