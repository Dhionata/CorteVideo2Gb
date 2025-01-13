package data.command

import data.segment.DefaultTimeCalculator
import data.segment.TimeCalculator
import ui.JOptionPaneUserNotifier
import ui.UserNotifier

interface CommandRunner {
    fun runCommand(
        command: Array<String>,
        streamTime: Double = 0.0,
        timeCalculator: TimeCalculator = DefaultTimeCalculator(),
        notifier: UserNotifier? = JOptionPaneUserNotifier(),
    ): Pair<Int, String>
}
