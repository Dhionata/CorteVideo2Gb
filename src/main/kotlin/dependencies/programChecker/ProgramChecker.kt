package dependencies.programChecker

import data.command.CommandRunner

interface ProgramChecker {
    fun isProgramInstalled(programName: String, version: String, commandRunner: CommandRunner): Boolean
}
