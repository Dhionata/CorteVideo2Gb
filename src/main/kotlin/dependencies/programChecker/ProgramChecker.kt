package dependencies.programChecker

import data.command.CommandRunner

/**
 * Defines a contract for components responsible for checking if a specific
 * external command-line program is installed and accessible in the system's
 * environment.
 *
 * Implementations typically attempt to execute the program with a specific
 * argument (like a version flag) to verify its existence and executability.
 *
 * @see DefaultProgramChecker An example implementation that executes the program
 *                            with a version flag using a [CommandRunner].
 */
interface ProgramChecker {

    /**
     * Checks if the specified program is installed by attempting to execute it
     * with a given argument (typically a version flag).
     *
     * Implementations like [DefaultProgramChecker] construct a command using
     * `programName` and `versionArgument` (e.g., `arrayOf("ffmpeg", "-hide_banner", "-version")`)
     * and use the provided [commandRunner] to execute it.
     *
     * The program is considered "installed" if the command executes successfully,
     * typically indicated by an exit code of 0. Any exception during execution
     * or a non-zero exit code usually signifies that the program is not installed
     * or not correctly configured in the system's PATH.
     *
     * @param programName The name or path of the executable program to check
     *                    (e.g., "ffmpeg", "mediainfo").
     * @param versionArgument The argument to pass to the program to check its
     *                        existence or version (e.g., "-version", "--version", "version").
     * @param commandRunner The [CommandRunner] instance used to execute the check command.
     * @return `true` if the check command executes successfully (typically exit code 0),
     *         `false` otherwise (non-zero exit code or exception during execution).
     * @see DefaultProgramChecker.isProgramInstalled
     * @see CommandRunner.runCommand
     */
    fun isProgramInstalled(programName: String, versionArgument: String, commandRunner: CommandRunner): Boolean
}
