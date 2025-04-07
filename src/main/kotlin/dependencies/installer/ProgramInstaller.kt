package dependencies.installer

import data.command.CommandRunner

interface ProgramInstaller {
    fun installProgram(installCommand: List<String>, commandRunner: CommandRunner): Boolean
}
