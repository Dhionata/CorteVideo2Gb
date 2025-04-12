package dependencies.installer

import data.command.CommandRunner

/**
 * Defines a contract for components responsible for installing external programs
 * or dependencies using a specific installation mechanism (e.g., Winget, apt, scoop).
 *
 * Implementations encapsulate the logic required to invoke an installer tool
 * via the command line.
 *
 * @see WingetProgramInstaller An example implementation using the Windows Package Manager (Winget).
 * @see CommandRunner The interface used to execute the installation command.
 */
interface ProgramInstaller {

    /**
     * Attempts to install a program by executing the provided installation command.
     *
     * Implementations should use the given [commandRunner] to execute the [installCommand].
     * They are expected to handle potential errors during command execution (e.g.,
     * non-zero exit codes, exceptions) and report the overall success or failure.
     *
     * Based on the [WingetProgramInstaller] implementation, success is typically defined
     * as the command completing with an exit code of 0. Any exception during execution
     * or a non-zero exit code should result in failure.
     *
     * @param installCommand A list of strings representing the command and its arguments
     *                       required to install the program (e.g., `listOf("winget", "install", "SomeProgram")`).
     * @param commandRunner The [CommandRunner] instance used to execute the installation command.
     * @return `true` if the installation command executed successfully (typically indicated
     *         by a zero exit code from the underlying process) and no exceptions occurred,
     *         `false` otherwise (non-zero exit code or exception during execution).
     * @see CommandRunner.runCommand
     */
    fun installProgram(installCommand: List<String>, commandRunner: CommandRunner): Boolean
}
