package merge

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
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
    )
}
