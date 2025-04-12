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
 * - Potentially terminate the application if required dependencies are missing and cannot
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
     * 3. Handle success (potentially logging and scheduling an application restart) or
     *    failure (potentially showing an error and exiting).
     * 4. If the user declines installation, show an error message indicating the dependency
     *    is required and exit the application.
     *
     * This method relies on the provided [commandRunner] to execute underlying commands
     * for checking program versions and running installers.
     *
     * **Note:** Implementations like [DefaultDependencyManager] may call `exitProcess`
     * under various conditions (e.g., installation failure, user refusal, successful
     * installation requiring restart), meaning the application might terminate during
     * or after the execution of this method.
     *
     * @param commandRunner The [CommandRunner] instance used to execute external commands
     *                      for checking and installing dependencies.
     */
    fun checkAndInstallDependencies(commandRunner: CommandRunner)
}
