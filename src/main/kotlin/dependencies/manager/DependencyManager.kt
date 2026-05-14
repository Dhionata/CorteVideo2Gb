package dependencies.manager

import data.command.CommandRunner

/**
 * Defines a contract for components responsible for managing external program dependencies
 * required by the application.
 *
 * Implementations are expected to:
 * - Identify the necessary external programs (e.g., FFmpeg, MediaInfo).
 * - Check if these programs are installed and accessible in the system's environment.
 * - Interact with the user, potentially asking for confirmation before attempting installation.
 * - Trigger the installation process for missing dependencies, often delegating to a
 *   [dependencies.installer.ProgramInstaller].
 * - Handle the outcome of the installation attempt (success or failure).
 * - Propagate a clear failure when required dependencies are missing and cannot
 *   be installed or if the user declines installation.
 * - May require a restart of the application after successful installation.
 *
 * @see DefaultDependencyManager An example implementation managing FFmpeg and MediaInfo.
 * @see dependencies.programChecker.ProgramChecker Used to check if programs are installed.
 * @see dependencies.installer.ProgramInstaller Used to perform the actual installation.
 * @see ui.userNotifier.UserNotifier Used for user interaction (confirmation, errors).
 */
interface DependencyManager {

    /**
     * Checks if all required external program dependencies are installed and attempts
     * to install any missing ones after potentially confirming with the user.
     *
     * Implementations will typically iterate through a predefined list of dependencies.
     * For each missing dependency, they might:
     * 1. Prompt the user for installation confirmation.
     * 2. If confirmed, attempt installation using a [dependencies.installer.ProgramInstaller].
     * 3. Handle success (potentially requiring a restart before the tools are visible to
     *    the current process) or failure (showing an error and propagating it).
     * 4. If the user declines installation, show an error message indicating the dependency
     *    is required and propagate the failure to the caller.
     *
     * This method relies on the provided [commandRunner] to execute underlying commands
     * for checking program versions and running installers.
     *
     * @param commandRunner The [CommandRunner] instance used to execute external commands
     *                      for checking and installing dependencies.
     */
    fun checkAndInstallDependencies(commandRunner: CommandRunner)
}
