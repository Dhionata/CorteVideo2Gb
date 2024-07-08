package interfaces

import data.DefaultSegmentTimeCalculator
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier

interface CommandRunner {
    fun runCommand(
        command: Array<String>,
        streamTime: Double,
        segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator(),
        notifier: UserNotifier = JOptionPaneUserNotifier(),
    )
}
