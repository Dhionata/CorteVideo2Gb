package ui

import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.timeCalculator.TimeCalculator
import java.util.*
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier

/**
 * Factory for standard desktop Swing interface.
 */
class ClassicUiFactory : UiFactory {
    override fun createUserNotifier(messages: ResourceBundle): UserNotifier =
        JOptionPaneUserNotifier(messages)

    override fun createProgress(timeCalculator: TimeCalculator, messages: ResourceBundle): Progress =
        ProgressDefault(timeCalculator, messages)

    override fun createFileUtilities(): FileUtilities =
        FileUtilitiesDefault()
}
