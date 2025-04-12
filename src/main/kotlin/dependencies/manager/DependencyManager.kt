package dependencies.manager

import data.command.CommandRunner

interface DependencyManager {

    fun checkAndInstallDependencies(commandRunner: CommandRunner)

}
