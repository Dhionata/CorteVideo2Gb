package data.command

import data.segment.TimeCalculator
import ui.JOptionPaneUserNotifier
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
        notifier: UserNotifier?,
    ): Pair<Int, String> {
        logger.info("command:\n${command.joinToString(" ")}")

        val processBuilder = ProcessBuilder(*command)
        processBuilder.redirectErrorStream(true)

        val process: Process
        try {
            process = processBuilder.start()
        } catch (e: IOException) {
            logger.severe("Failed to start the process: ${e.message}")
            throw RuntimeException("Failed to start the process: ${e.message}", e)
        }

        val useProgress = notifier is JOptionPaneUserNotifier
        val progressFrame: Progress? = if (useProgress) ProgressFrame(process) else null
        var totalDuration = streamTime
        val outputStringBuilder = StringBuilder()
        val reader = process.inputStream.bufferedReader()

        try {
            reader.forEachLine { line ->
                outputStringBuilder.append(line).append("\n")

                if (useProgress && totalDuration == 0.0) {
                    val durationRegex = """(?:Duration:|"DURATION":)\s*([\d:.]+)""".toRegex(RegexOption.IGNORE_CASE)
                    durationRegex.find(line)?.groupValues?.getOrNull(1)?.let { durationMatch ->
                        totalDuration = timeCalculator.parseTimeToSeconds(durationMatch)
                        logger.info("Total Processing Duration: $totalDuration seconds")
                    }
                }

                if (useProgress) {
                    progressFrame?.handleProgressUpdate(line, totalDuration, progressFrame, timeCalculator)
                }
            }
        } finally {
            reader.close()
            progressFrame?.close()
        }

        val output = outputStringBuilder.toString().trim()
        val exitCode = process.waitFor()

        logger.info("Full Output:\n$output")

        if (exitCode != 0) {
            logger.warning("Process failed with exit code: ${exitCode}.")
            throw RuntimeException("Process failed with exit code: $exitCode.")
        }

        return Pair(exitCode, output)
    }
}
