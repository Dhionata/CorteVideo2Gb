package dependencies.programChecker

import data.command.CommandRunner
import data.command.CommandRunnerDefault

interface ProgramChecker {
    fun isProgramInstalled(programName: String, version: String, commandRunner: CommandRunner = CommandRunnerDefault()): Boolean
}
