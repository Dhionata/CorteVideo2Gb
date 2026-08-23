package data.command

import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import ui.progress.Progress
import java.io.File
import java.io.IOException
import java.util.*

/**
 * Default implementation of the [CommandRunner] interface using [ProcessBuilder].
 *
 * This class manages the execution of external processes. It redirects the standard error
 * stream to standard output, captures the output, and integrates with a [Progress] handler
 * to provide real-time feedback. It also includes a shutdown hook to terminate any
 * running processes if the JVM is stopped unexpectedly.
 *
 * @property progress The progress handler used to track and report process execution progress.
 */
class CommandRunnerDefault(private val progress: Progress) : CommandRunner {
    companion object {
        private val logger = LoggerFactory.getLogger(CommandRunnerDefault::class.java)
        private val runningProcesses = Collections.synchronizedSet(HashSet<Process>())
        private const val MAX_CAPTURED_OUTPUT_CHARS = 2_000_000

        init {
            Runtime.getRuntime().addShutdownHook(Thread {
                if (runningProcesses.isNotEmpty()) {
                    logger.info("Shutdown hook triggered. Killing ${runningProcesses.size} running processes.")
                    synchronized(runningProcesses) {
                        runningProcesses.forEach {
                            try {
                                if (it.isAlive) {
                                    it.destroy()
                                }
                            } catch (e: Exception) {
                                logger.error("Failed to destroy process: ${e.message}")
                            }
                        }
                        runningProcesses.clear()
                    }
                }
            })
        }
    }

    /**
     * Executes the specified command array as an external process.
     *
     * @param command The command and its arguments.
     * @param workingDirectory The directory where the process should run.
     * @param totalDuration The expected total duration (in seconds) of the media being processed, used for progress calculation.
     * @param totalFrames The expected total number of frames being processed, used for progress calculation.
     * @return A [Pair] containing the exit code and the full output string.
     * @throws RuntimeException If the process fails to start or exits with a non-zero code.
     * @throws OperationCancelledException If the user cancels the process via the progress UI.
     */
    override fun runCommand(
        command: Array<String>,
        workingDirectory: File?,
        totalDuration: Double?,
        totalFrames: Long?,
    ): Pair<Int, String> {
        val resolvedCommand = ExecutableResolver.resolve(command)
        logger.info("Executing command: ${resolvedCommand.joinToString(" ")}")

        if (workingDirectory != null) {
            logger.info("Working Directory: ${workingDirectory.absolutePath}")
        } else {
            logger.info("Using default working directory.")
        }

        val processBuilder = ProcessBuilder(*resolvedCommand).redirectErrorStream(true)

        workingDirectory?.let {
            processBuilder.directory(it)
        }

        val process: Process = try {
            processBuilder.start()
        } catch (e: IOException) {
            logger.error("Failed to start the process: ${e.message}", e)
            throw RuntimeException("Failed to start the process: ${e.message}", e)
        }

        runningProcesses.add(process)

        try {
            progress.process = process

            val outputStringBuilder = StringBuilder()
            val reader = process.inputStream.bufferedReader()

            logger.info("Command started. Monitoring output for progress.")
            if ((totalDuration == null || totalDuration <= 0) && (totalFrames == null || totalFrames <= 0)) {
                logger.warn("No total duration or total frames provided for progress calculation. Progress bar will not be shown.")
            }

            try {
                reader.forEachLine { line ->
                    outputStringBuilder.append(line).append("\n")
                    if (outputStringBuilder.length > MAX_CAPTURED_OUTPUT_CHARS) {
                        val excess = outputStringBuilder.length - MAX_CAPTURED_OUTPUT_CHARS
                        outputStringBuilder.delete(0, excess)
                    }
                    progress.handleProgressUpdate(line, totalDuration ?: 0.0, totalFrames)
                }
            } finally {
                reader.close()
                progress.close()
            }

            val output = outputStringBuilder.toString().trim()
            val exitCode = process.waitFor()
            logger.info("Command output (last $MAX_CAPTURED_OUTPUT_CHARS characters):\n$output")

            if (progress.wasCancelled) {
                logger.info("Process execution cancelled by user.")
                throw OperationCancelledException("Process cancelled by user.")
            }

            if (exitCode != 0) {
                logger.warn("Process failed with exit code: $exitCode.")
                throw RuntimeException("Process failed with exit code: $exitCode.")
            }
            return Pair(exitCode, output)
        } finally {
            runningProcesses.remove(process)
        }
    }

}
