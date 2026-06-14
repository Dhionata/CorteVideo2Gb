package ui

import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.timeCalculator.TimeCalculator
import java.util.*
import ui.progress.Progress
import ui.progress.WebProgress
import ui.userNotifier.UserNotifier
import ui.userNotifier.WebFileUtilitiesWrapper
import ui.userNotifier.WebUserNotifier

/**
 * Factory for browser-based Web dashboard interface.
 */
class WebUiFactory : UiFactory {
    override fun createUserNotifier(messages: ResourceBundle): UserNotifier =
        WebUserNotifier(messages)

    override fun createProgress(timeCalculator: TimeCalculator, messages: ResourceBundle): Progress =
        WebProgress(timeCalculator, messages)

    override fun createFileUtilities(): FileUtilities =
        WebFileUtilitiesWrapper(FileUtilitiesDefault())
}
