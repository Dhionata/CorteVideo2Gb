package interfaces

import ffmpeg.FfmpegCommandRunnerImp
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File

interface AudioMerger {
    fun merge(
        file1: File,
        file2: File,
        commandRunner: FfmpegCommandRunner = FfmpegCommandRunnerImp(),
        userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    )
}
