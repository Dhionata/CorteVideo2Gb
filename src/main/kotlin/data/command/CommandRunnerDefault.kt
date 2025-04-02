package data.command

import data.segment.TimeCalculator
import ui.UserNotifier
import ui.progress.Progress
import ui.progress.ProgressFrame
import java.io.IOException
import java.util.logging.Logger

class CommandRunnerDefault : CommandRunner {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun runCommand(
        command: Array<String>,
        streamTime: Double,
        timeCalculator: TimeCalculator,
        userNotifier: UserNotifier,
    ): Pair<Int, String> {
        logger.info("command:\n${command.joinToString(" ")}")

        val processBuilder = ProcessBuilder(*command).redirectErrorStream(true)

        val process: Process = try {
            processBuilder.start()
        } catch (e: IOException) {
            logger.severe("Failed to start the process: ${e.message}")
            throw RuntimeException("Failed to start the process: ${e.message}", e)
        }

        val progress: Progress? = ProgressFrame(process, timeCalculator)

        val outputStringBuilder = StringBuilder()
        val reader = process.inputStream.bufferedReader()

        try {
            reader.forEachLine { line ->
                outputStringBuilder.append(line).append("\n")
                progress?.handleProgressUpdate(line, streamTime)
            }
        } finally {
            reader.close()
            progress?.close()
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
