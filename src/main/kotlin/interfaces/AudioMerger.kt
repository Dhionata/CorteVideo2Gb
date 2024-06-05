package interfaces

import ffmpeg.CommandRunnerImp
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File

interface AudioMerger {
    fun merge(
        file1: File,
        file2: File,
        commandRunner: CommandRunner = CommandRunnerImp(),
        userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    )
}
