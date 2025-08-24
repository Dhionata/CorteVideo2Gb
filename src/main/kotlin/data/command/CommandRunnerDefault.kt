package data.command

import data.streams.Streams
import data.timeCalculator.TimeCalculator
import java.io.File
import java.io.IOException
import org.slf4j.LoggerFactory
import ui.progress.Progress

class CommandRunnerDefault(private val streamsImplementations: Set<Streams>, private val progress: Progress, private val timeCalculator: TimeCalculator) : CommandRunner {
    companion object {
        private val logger = LoggerFactory.getLogger(CommandRunnerDefault::class.java)
    }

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
            logger.error("Failed to start the process: ${e.message}", e)
            throw RuntimeException("Failed to start the process: ${e.message}", e)
        }

        progress.process = process

        val outputStringBuilder = StringBuilder()
        val reader = process.inputStream.bufferedReader()

        val totalDuration = timeCalculator.getTotalDurationFromCommand(command, streamsImplementations)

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
            logger.warn("Process failed with exit code: $exitCode.")
            throw RuntimeException("Process failed with exit code: $exitCode.")
        }
        return Pair(exitCode, output)
    }
}
