package data.command

import data.segment.DefaultSegmentTimeCalculator
import data.segment.SegmentTimeCalculator
import ui.JOptionPaneUserNotifier
import ui.UserNotifier

interface CommandRunner {
    fun runCommand(
        command: Array<String>,
        streamTime: Double = 0.0,
        segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator(),
        notifier: UserNotifier = JOptionPaneUserNotifier(),
    )
}
