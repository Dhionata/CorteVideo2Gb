package mp4.converter

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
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

class ConverterMp4Test {
    private val file: File = TODO("Implement your")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val streamsImplementations: Set<Streams> = setOf(
        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
    )
    private val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)
    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
    private val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val videoFlacCombiner: VideoFlacCombiner = FfmpegVideoFlacCombiner(commandRunner, fileUtilities, codecsProvider, userNotifier, audioStreamToFlac)
    private val converterMp4: ConverterMp4 = FfmpegConverterMp4(commandRunner, audioStreamToFlac, videoFlacCombiner, fileUtilities, streamsImplementations)

    @Test
    fun convertToMp4Test() {
        Assertions.assertDoesNotThrow {
            converterMp4.convertToMp4(file)
        }
    }
}
