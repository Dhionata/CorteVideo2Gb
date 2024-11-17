package dependencies.manager

import data.fileUtilities.FileUtilitiesDefault
import dependencies.installer.ProgramInstaller
import dependencies.installer.WingetProgramInstaller
import dependencies.programChecker.DefaultProgramChecker
import dependencies.programChecker.ProgramChecker
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File
import java.util.logging.Logger
import kotlin.system.exitProcess

class DependencyManager(
    private val programChecker: ProgramChecker = DefaultProgramChecker(),
    private val programInstaller: ProgramInstaller = WingetProgramInstaller(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
) {
    private val logger = Logger.getLogger(this.javaClass.name)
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

    fun checkAndInstallDependencies() {
        dependencies.forEach { dependency ->
            if (!programChecker.isProgramInstalled(dependency.command, dependency.version)) {
                val shouldInstall = userNotifier.confirmation("${dependency.name} não está instalado. Deseja instalá-lo agora?")
                if (shouldInstall) {
                    logger.info("Instalando ${dependency.name}...")
                    val success = programInstaller.installProgram(dependency.installArgs)
                    if (!success) {
                        userNotifier.showError("Falha ao instalar ${dependency.name}. Por favor, instale manualmente.")
                        exitProcess(1)
                    } else {
                        logger.info("Instalação de ${dependency.name} concluída com sucesso\n")
                        val jar = File(getJarPath())
                        FileUtilitiesDefault().openOnExit(jar)
                        logger.info("Adicionado ${jar.name} para ser aberto novamente\n'reiniciando'")
                        exitProcess(0)
                    }
                } else {
                    userNotifier.showError("${dependency.name} é necessário para executar este programa. Encerrando.")
                    exitProcess(1)
                }
            } else {
                logger.info("${dependency.name} já está instalado.")
            }
        }
    }

    private fun getJarPath(): String {
        return try {
            val codeSource = this::class.java.protectionDomain.codeSource
            val jarFile = File(codeSource.location.toURI())
            jarFile.absolutePath
        } catch (e: Exception) {
            userNotifier.showError("${e.message}")
            ""
        }
    }
}
