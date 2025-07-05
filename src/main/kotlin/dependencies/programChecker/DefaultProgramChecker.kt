package dependencies.programChecker

import data.command.CommandRunner
import java.util.logging.Logger

class DefaultProgramChecker : ProgramChecker {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun isProgramInstalled(programName: String, versionArgument: String, commandRunner: CommandRunner): Boolean {
        return try {
            val command = arrayOf(programName, versionArgument)
            val pair = commandRunner.runCommand(command)
            pair.first == 0
        } catch (e: Exception) {
            logger.warning("Installation verification failed!\n${e.message}")
            false
        }
    }
}
