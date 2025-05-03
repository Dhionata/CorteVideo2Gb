package data.command

import data.streams.Streams
import data.timeCalculator.TimeCalculator
import ui.progress.Progress
import java.io.File
import java.io.IOException
import java.util.logging.Logger

class CommandRunnerDefault(private val streamsImplementations: Set<Streams>, private val progress: Progress, private val timeCalculator: TimeCalculator) : CommandRunner {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun runCommand(
        command: Array<String>,
        workingDirectory: File?,
    ): Pair<Int, String> {
        logger.info("command:\n${command.joinToString(" ")}")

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
            logger.severe("Failed to start the process: ${e.message}")
            throw RuntimeException("Failed to start the process: ${e.message}", e)
        }

        progress.process = process

        val outputStringBuilder = StringBuilder()
        val reader = process.inputStream.bufferedReader()

        val totalDuration = timeCalculator.totalDuration(command, streamsImplementations)

        try {
            reader.forEachLine { line ->
                outputStringBuilder.append(line).append("\n")
                progress.handleProgressUpdate(line, totalDuration)
            }
        } finally {
            reader.close()
            progress.close()
        }

        val output = outputStringBuilder.toString().trim()
        val exitCode = process.waitFor()
        logger.info("Full Output:\n$output")

        if (exitCode != 0) {
            logger.warning("Process failed with exit code: $exitCode.")
            throw RuntimeException("Process failed with exit code: $exitCode.")
        }
        return Pair(exitCode, output)
    }
}
