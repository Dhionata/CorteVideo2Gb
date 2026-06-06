import audio.adjust.AudioAdjustmentCommand
import cut.CutCommand
import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import dependencies.installer.ProgramInstaller
import dependencies.installer.WingetProgramInstaller
import dependencies.manager.DefaultDependencyManager
import dependencies.manager.DependencyManager
import dependencies.programChecker.DefaultProgramChecker
import dependencies.programChecker.ProgramChecker
import java.util.*
import javax.swing.JFrame
import javax.swing.JOptionPane
import join.JoinCommand
import merge.MergeCommand
import mp4.converter.ConvertToMp4Command
import mp4.extension.ChangeExtensionCommand
import org.slf4j.LoggerFactory
import ui.MenuOption
import ui.OperationCancelledException
import ui.ThemeConfig
import ui.fileSelector.AwtFileDialogVideoFileSelector
import ui.fileSelector.VideoFileSelector
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.progress.WebProgress
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import ui.userNotifier.WebFileUtilitiesWrapper
import ui.userNotifier.WebUserNotifier
import video.quality.QualityCalculationCommand
import video.reencode.RecodeCommand
import video.reencode.hdr.strip.RemoveDoviKeepHdr10PlusCommand
import video.reencode.hdr.tenplus.DoviToHdr10PlusCommand
import video.reencode.hdr.tenplus.dynamic.DoviToHdr10PlusDynamicCommand
import video.subtitle.SubtitleCommand

/**
 * The main entry point for the CorteVideo2Gb application.
 *
 * This function initializes the UI theme, sets up the core dependencies, verifies external
 * tool availability (like FFmpeg and MediaInfo), and then enters the main application loop.
 * Within the loop, it prompts the user to select an operation, gathers necessary inputs
 * (like files), and delegates the execution to the appropriate service from [ApplicationDependencies].
 */
fun main() {
    ThemeConfig.setup()
    val messages: ResourceBundle = Message().messages
    val selectionOptions = arrayOf("Interface Clássica", "Interface Web")
    val ownerFrame = JFrame().apply {
        defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
        setSize(0, 0)
        isUndecorated = true
        setLocationRelativeTo(null)
        isVisible = true
    }
    val userSelection = JOptionPane.showOptionDialog(
        ownerFrame,
        "Escolha o estilo de interface:",
        "CorteVideo2Gb - Interface",
        JOptionPane.DEFAULT_OPTION,
        JOptionPane.PLAIN_MESSAGE,
        null,
        selectionOptions,
        selectionOptions[1]
    )
    ownerFrame.dispose()
    val userNotifier: UserNotifier = if (userSelection == 0) {
        JOptionPaneUserNotifier(messages)
    } else {
        WebUserNotifier(messages)
    }
    val logger = LoggerFactory.getLogger("Main")

    try {
        logger.info("Application starting.")
        val programChecker: ProgramChecker = DefaultProgramChecker()
        val programInstaller: ProgramInstaller = WingetProgramInstaller()
        val dependencyManager: DependencyManager =
            DefaultDependencyManager(programChecker, programInstaller, userNotifier, messages)

        val timeCalculator: TimeCalculator = DefaultTimeCalculator()
        val progress: Progress = if (userSelection == 0) {
            ProgressDefault(timeCalculator, messages)
        } else {
            WebProgress(timeCalculator, messages)
        }
        val commandRunner: CommandRunner = CommandRunnerDefault(progress)

        dependencyManager.checkAndInstallDependencies(commandRunner)

        val fileUtilities: FileUtilities = if (userSelection == 0) {
            FileUtilitiesDefault()
        } else {
            WebFileUtilitiesWrapper(FileUtilitiesDefault())
        }
        val fileSelector: VideoFileSelector =
            AwtFileDialogVideoFileSelector(userNotifier, fileUtilities, messages)

        val dependencies =
            ApplicationDependencies(
                userNotifier,
                commandRunner,
                fileUtilities,
                timeCalculator,
                messages
            )

        val commands = mapOf(
            MenuOption.CUT to CutCommand(),
            MenuOption.MERGE to MergeCommand(),
            MenuOption.JOIN to JoinCommand(),
            MenuOption.SUBTITLE to SubtitleCommand(),
            MenuOption.AUDIO_ADJUSTMENT to AudioAdjustmentCommand(),
            MenuOption.RECODE to RecodeCommand(),
            MenuOption.CHANGE_EXTENSION to ChangeExtensionCommand(),
            MenuOption.QUALITY_CALCULATION to QualityCalculationCommand(),
            MenuOption.CONVERT_TO_MP4 to ConvertToMp4Command(),
            MenuOption.DOVI_TO_HDR10PLUS to DoviToHdr10PlusCommand(),
            MenuOption.DOVI_TO_HDR10PLUS_DYNAMIC to DoviToHdr10PlusDynamicCommand(),
            MenuOption.REMOVE_DOVI_KEEP_HDR10PLUS to RemoveDoviKeepHdr10PlusCommand()
        )

        while (true) {
            val option =
                try {
                    userNotifier.option()
                } catch (e: OperationCancelledException) {
                    logger.info("Main menu closed by user. ${e.message}")
                    break
                }
            logger.info("User selected option: $option")

            try {
                val menuOption = MenuOption.fromId(option)
                val command = commands[menuOption]
                if (command != null) {
                    command.execute(
                        dependencies,
                        fileSelector,
                        fileUtilities,
                        userNotifier,
                        messages
                    )
                } else {
                    logger.warn("Invalid option selected: $option")
                    userNotifier.showError(messages.getString("opcao_invalida"))
                }
            } catch (e: OperationCancelledException) {
                logger.info("Operation cancelled by user: {}", e.message)
                continue
            }
        }
    } catch (e: Exception) {
        logger.error("An unhandled exception occurred in main.", e)
        userNotifier.showError("${messages.getString("desfecho")}\n${e.message}")
    }
}
