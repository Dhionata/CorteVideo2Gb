package dependencies.programChecker

import data.command.CommandRunner
import org.slf4j.LoggerFactory

/**
 * Default implementation of the [ProgramChecker] interface.
 *
 * It runs the specified command with the version argument to determine
 * if the program is installed and accessible in the system environment.
 */
class DefaultProgramChecker : ProgramChecker {
    companion object {
        private val logger = LoggerFactory.getLogger(DefaultProgramChecker::class.java)
    }

    override fun isProgramInstalled(programName: String, versionArgument: String, commandRunner: CommandRunner): Boolean {
        return try {
            val command = arrayOf(programName, versionArgument)
            val pair = commandRunner.runCommand(command)
            pair.first == 0
        } catch (e: Exception) {
            logger.warn("Installation verification failed!\n${e.message}", e)
            false
        }
    }
}
