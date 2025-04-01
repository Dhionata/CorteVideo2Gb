package merge

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.AudioStream
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File

interface AudioMerger {
    fun merge(
        file1: File,
        file2: File,
        commandRunner: CommandRunner = CommandRunnerDefault(),
        userNotifier: UserNotifier = JOptionPaneUserNotifier(),
        setStreams: Set<Streams> = setOf<Streams>(FfprobeStreams(), MediainfoStreams()),
        audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(),
    )

    fun convertMapsToCommandForFlacStreams(
        inputFile: File,
        ffmpegCommand: MutableList<String>,
        streams: Set<Streams> = setOf<Streams>(FfprobeStreams(), MediainfoStreams()),
    ): List<AudioStream>
}
