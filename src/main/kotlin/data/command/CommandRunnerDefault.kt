package data.command

import java.io.File
import java.io.IOException
import java.util.Collections
import java.util.HashSet
import org.slf4j.LoggerFactory
import ui.progress.Progress

class CommandRunnerDefault(private val progress: Progress) : CommandRunner {
    companion object {
        private val logger = LoggerFactory.getLogger(CommandRunnerDefault::class.java)
        private val runningProcesses = Collections.synchronizedSet(HashSet<Process>())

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

    override fun runCommand(
        command: Array<String>,
        workingDirectory: File?,
        totalDuration: Double?,
    ): Pair<Int, String> {
        logger.info("Executing command: ${command.joinToString(" ")}")

        if (workingDirectory != null) {
            logger.info("Working Directory: ${workingDirectory.absolutePath}")
        } else {
            logger.info("Using default working directory.")
        }

        val processBuilder = ProcessBuilder(*command).redirectErrorStream(true)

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
            if (totalDuration == null || totalDuration <= 0) {
                logger.warn("No total duration provided for progress calculation. Progress bar will not be shown.")
            }

            try {
                reader.forEachLine { line ->
                    outputStringBuilder.append(line).append("\n")
                    totalDuration?.let { duration ->
                        if (duration > 0) progress.handleProgressUpdate(line, duration)
                    }
                }
            } finally {
                reader.close()
                progress.close()
            }

            val output = outputStringBuilder.toString().trim()
            val exitCode = process.waitFor()
            logger.info("Full Output:\n$output")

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
