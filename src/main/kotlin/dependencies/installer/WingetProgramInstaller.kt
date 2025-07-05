package dependencies.installer

import data.command.CommandRunner
import org.slf4j.LoggerFactory

class WingetProgramInstaller : ProgramInstaller {
    companion object {
        private val logger = LoggerFactory.getLogger(WingetProgramInstaller::class.java)
    }

    override fun installProgram(installCommand: List<String>, commandRunner: CommandRunner): Boolean {
        return try {
            val pair = commandRunner.runCommand(installCommand.toTypedArray())
            pair.first == 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
