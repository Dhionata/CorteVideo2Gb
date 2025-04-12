package data.command

/**
 * Defines a contract for components responsible for executing external command-line processes.
 *
 * Implementations handle the details of:
 * - Starting a system process with the given command and arguments.
 * - Capturing the standard output (and potentially standard error) of the process.
 * - Waiting for the process to complete and obtaining its exit code.
 * - Potentially integrating with progress reporting mechanisms (as seen in [CommandRunnerDefault]).
 * - Handling errors during process execution, such as failure to start or non-zero exit codes.
 *
 * @see CommandRunnerDefault An example implementation that uses [ProcessBuilder] and integrates with a [ui.progress.Progress] handler.
 */
interface CommandRunner {

    /**
     * Executes the specified command as an external process.
     *
     * Implementations are expected to block until the command completes.
     * They should capture the process's standard output (and potentially standard error,
     * often redirected to standard output).
     *
     * Based on the behavior of [CommandRunnerDefault], implementations *may* throw a
     * [RuntimeException] (or a similar exception) if the executed command returns a
     * non-zero exit code, indicating a failure. Successful execution typically implies
     * an exit code of 0.
     *
     * @param command An array of strings representing the command and its arguments.
     *                The first element is typically the executable path or name,
     *                followed by its arguments.
     * @return A [Pair] containing:
     *         - `first` ([Int]): The exit code returned by the completed process.
     *         - `second` ([String]): The captured standard output (and potentially standard error)
     *                                from the process execution.
     * @throws RuntimeException Implementations like [CommandRunnerDefault] may throw this
     *                          if the process fails to start or returns a non-zero exit code.
     *                          Other implementations might have different error handling strategies.
     * @see CommandRunnerDefault.runCommand
     */
    fun runCommand(
        command: Array<String>,
    ): Pair<Int, String>
}
