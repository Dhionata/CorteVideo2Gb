package merge

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import java.io.File

interface AudioMerger {
    val setStreams: Set<Streams>
        get() = setOf<Streams>(FfprobeStreams(), MediainfoStreams())

    fun merge(
        file1: File,
        file2: File,
        commandRunner: CommandRunner = CommandRunnerDefault(),
        userNotifier: UserNotifier = JOptionPaneUserNotifier(),
        audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(),
    )
}
