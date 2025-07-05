package dependencies.manager

import data.command.CommandRunner
import data.fileUtilities.FileUtilitiesDefault
import dependencies.installer.ProgramInstaller
import dependencies.programChecker.ProgramChecker
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import java.io.File
import java.text.MessageFormat
import java.util.*
import kotlin.system.exitProcess

class DefaultDependencyManager(
    private val programChecker: ProgramChecker,
    private val programInstaller: ProgramInstaller,
    private val userNotifier: UserNotifier,
    private val messages: ResourceBundle,
) : DependencyManager {
    companion object {
        private val logger = LoggerFactory.getLogger(DefaultDependencyManager::class.java)
    }

    private val dependencies = listOf(
        Dependency(
            "MediaInfo", "mediainfo", "--version", listOf(
                "winget",
                "install",
                "--id",
                "MediaArea.MediaInfo",
                "--exact",
                "--source",
                "winget",
                "--accept-source-agreements",
                "--accept-package-agreements",
                "--silent",
                "--force"
            )
        ), Dependency(
            "FFmpeg", "ffmpeg", "-version", listOf(
                "winget",
                "install",
                "--id",
                "Gyan.FFmpeg",
                "--exact",
                "--source",
                "winget",
                "--accept-source-agreements",
                "--disable-interactivity",
                "--silent",
                "--accept-package-agreements",
                "--force"
            )
        )
    )

    override fun checkAndInstallDependencies(commandRunner: CommandRunner) {
        dependencies.forEach { dependency ->
            if (!programChecker.isProgramInstalled(dependency.command, dependency.version, commandRunner)) {
                val shouldInstallText = MessageFormat.format(messages.getString("nao_instalado_deseja_instalar"), dependency.name)
                val shouldInstall = userNotifier.confirmation(shouldInstallText)

                if (shouldInstall) {
                    logger.info("installing ${dependency.name}...")
                    val success = programInstaller.installProgram(dependency.installArgs, commandRunner)

                    if (!success) {
                        val manualInstallText = MessageFormat.format(messages.getString("instale_manualmente"), dependency.name)
                        userNotifier.showError(manualInstallText)

                        exitProcess(1)
                    } else {
                        logger.info("Installation of ${dependency.name} completed successfully\n")

                        val jar = File(getJarPath())
                        FileUtilitiesDefault().openOnExit(jar)

                        logger.info("Added ${jar.name} to be opened again\n'restarting'")

                        exitProcess(0)
                    }
                } else {
                    val neededToExecutionText = MessageFormat.format(messages.getString("necessario_execusao"), dependency.name)
                    userNotifier.showError(neededToExecutionText)

                    exitProcess(1)
                }
            } else {
                logger.info("${dependency.name} is already installed.")
            }
        }
    }

    private fun getJarPath(): String {
        return try {
            val codeSource = this::class.java.protectionDomain.codeSource
            val jarFile = File(codeSource.location.toURI())
            jarFile.path
        } catch (e: Exception) {
            userNotifier.showError("${e.message}")
            ""
        }
    }
}
