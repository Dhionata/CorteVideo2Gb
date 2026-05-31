package video.reencode.hdr.strip

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import java.util.*
import ui.commands.MenuCommand
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier

/**
 * Menu command that executes the Dolby Vision removal while retaining HDR10+ metadata.
 */
class RemoveDoviKeepHdr10PlusCommand : MenuCommand {
    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val videoFiles = fileSelector.selectVideoFiles(true, true)
        dependencies.doviConversionRunner.runConversion(
            videoFiles,
            dependencies.removeDoviKeepHdr10Plus,
            "Dolby Vision Strip (Keep HDR10+)",
            userNotifier,
            messages
        )
    }
}
