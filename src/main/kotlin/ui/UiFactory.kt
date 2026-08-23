package ui

import data.fileUtilities.FileUtilities
import data.timeCalculator.TimeCalculator
import ui.progress.Progress
import ui.userNotifier.UserNotifier
import java.util.*

/**
 * Abstract Factory defining the contract to instantiate related UI components: Notifiers, Progress frames,
 * and specific FileUtilities wrappers.
 */
interface UiFactory {
    fun createUserNotifier(messages: ResourceBundle): UserNotifier
    fun createProgress(timeCalculator: TimeCalculator, messages: ResourceBundle): Progress
    fun createFileUtilities(): FileUtilities
}
