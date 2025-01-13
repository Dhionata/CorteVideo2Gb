package dependencies.installer

import data.command.CommandRunner
import data.command.CommandRunnerDefault

interface ProgramInstaller {
    fun installProgram(installCommand: List<String>, commandRunner: CommandRunner = CommandRunnerDefault()): Boolean
}
