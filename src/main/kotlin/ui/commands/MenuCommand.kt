package ui.commands

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.ResourceBundle

/**
 * Interface que define um comando do menu da aplicação.
 * Cada implementação lida com uma operação específica de mídia.
 */
interface MenuCommand {
    fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    )
}
