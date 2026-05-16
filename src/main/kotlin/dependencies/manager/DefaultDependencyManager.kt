package dependencies.manager

import data.command.CommandRunner
import dependencies.installer.ProgramInstaller
import dependencies.programChecker.ProgramChecker
import java.text.MessageFormat
import java.util.*
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier

/**
 * Default implementation of the [DependencyManager] interface.
 *
 * It checks the system for required dependencies (like MediaInfo and FFmpeg)
 * and uses winget to install them if they are missing, prompting the user for confirmation first.
 *
 * @property programChecker Service used to check if programs are already installed.
 * @property programInstaller Service used to install missing programs.
 * @property userNotifier Service used to interact with the user via UI prompts.
 * @property messages Resource bundle for localized text.
 */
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
                        throw IllegalStateException(manualInstallText)
                    }

                    logger.info("Installation of ${dependency.name} completed successfully")
                    val installedNow =
                        programChecker.isProgramInstalled(
                            dependency.command,
                            dependency.version,
                            commandRunner
                        )

                    if (!installedNow) {
                        val restartRequiredText =
                            MessageFormat.format(
                                messages.getString("dependencia_instalada_reinicie"),
                                dependency.name
                            )
                        throw IllegalStateException(restartRequiredText)
                    }

                    val successText =
                        MessageFormat.format(
                            messages.getString("dependencia_instalada_sucesso"),
                            dependency.name
                        )
                    userNotifier.showInfo(successText)
                } else {
                    val neededToExecutionText = MessageFormat.format(messages.getString("necessario_execusao"), dependency.name)
                    throw IllegalStateException(neededToExecutionText)
                }
            } else {
                logger.info("${dependency.name} is already installed.")
            }
        }
    }
}
