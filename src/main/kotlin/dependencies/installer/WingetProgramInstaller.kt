package dependencies.installer

import data.command.CommandRunner
import org.slf4j.LoggerFactory

/**
 * Implementation of [ProgramInstaller] that uses the Windows Package Manager (Winget).
 */
class WingetProgramInstaller : ProgramInstaller {
    companion object {
        private val logger = LoggerFactory.getLogger(WingetProgramInstaller::class.java)
    }

    override fun installProgram(installCommand: List<String>, commandRunner: CommandRunner): Boolean {
        return try {
            val (first) = commandRunner.runCommand(installCommand.toTypedArray())
            first == 0
        } catch (e: Exception) {
            logger.error(e.message)
            false
        }
    }
}
