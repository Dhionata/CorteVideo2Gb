package video.reencode.hdr.tenplus

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import java.util.*
import ui.commands.MenuCommand
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier

class DoviToHdr10PlusCommand : MenuCommand {
    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val videoFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)
        dependencies.doviConversionRunner.runConversion(
            videoFiles,
            dependencies.doviToHdr10Plus,
            "DoVi to HDR10+",
            userNotifier,
            messages
        )
    }
}
