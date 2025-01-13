package dependencies.programChecker

import data.command.CommandRunner
import java.util.logging.Logger

class DefaultProgramChecker : ProgramChecker {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun isProgramInstalled(programName: String, version: String, commandRunner: CommandRunner): Boolean {
        return try {
            val command = arrayOf<String>(programName, version)
            logger.info(command.joinToString(" "))
            val pair = commandRunner.runCommand(command, notifier = null)
            pair.first == 0
        } catch (e: Exception) {
            logger.warning("Installation verification failed!\n${e.message}")
            false
        }
    }
}
