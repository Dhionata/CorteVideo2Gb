package data.command

import data.segment.DefaultTimeCalculator
import data.segment.TimeCalculator
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import ui.JOptionPaneUserNotifier
import ui.UserNotifier

interface CommandRunner {
    fun runCommand(
        command: Array<String>,
        timeCalculator: TimeCalculator = DefaultTimeCalculator(),
        notifier: UserNotifier = JOptionPaneUserNotifier(),
        setOfStreams: Set<Streams> = setOf<Streams>(FfprobeStreams(), MediainfoStreams()),
    ): Pair<Int, String>
}
