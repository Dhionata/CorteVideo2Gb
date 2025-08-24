package audio

import audio.adjust.AudioAdjustment
import audio.adjust.FfmpegAudioAdjustment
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
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier

class AudioAdjustmentTest {
    private val file: File = TODO("Implement the path to the file")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val streamsImplementations: Set<Streams> = setOf(
        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
    )
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val audioAdjustment: AudioAdjustment = FfmpegAudioAdjustment(userNotifier, commandRunner, fileUtilities, streamsImplementations, messages)

    @Test
    fun adjustAudioTest() {
        Assertions.assertDoesNotThrow {
            audioAdjustment.adjustAudio(file)
        }
    }
}
