package merge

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
import java.io.File
import java.util.*

class AudioMergerTest {
    private val file1: File = TODO("Implement the path to the first file")
    private val file2: File = TODO("Implement the path to the second file")


    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val streamsImplementations = setOf<Streams>(FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator))
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val audioMerger: AudioMerger = FfprobeAudioMerger(streamsImplementations, audioStreamToFlac, userNotifier, commandRunner, fileUtilities)

    @Test
    fun mergeTest() {
        Assertions.assertDoesNotThrow { audioMerger.merge(file1, file2) }
    }
}
