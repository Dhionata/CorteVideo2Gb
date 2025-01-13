package dependencies.installer

import data.command.CommandRunner

class WingetProgramInstaller : ProgramInstaller {

    override fun installProgram(installCommand: List<String>, commandRunner: CommandRunner): Boolean {
        return try {
            val pair = commandRunner.runCommand(installCommand.toTypedArray(), notifier = null)
            pair.first == 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
