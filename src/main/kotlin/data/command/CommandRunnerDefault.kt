package data.command

import data.segment.TimeCalculator
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import ui.progress.ProgressFrame
import java.io.File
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

        if (notifier is JOptionPaneUserNotifier) {
            logger.info("notifier is JOptionPaneUserNotifier")

            var totalDuration = streamTime

            val process = ProcessBuilder(*command).directory(File(command[2]).parentFile).redirectErrorStream(true).start()

            val progressFrame = ProgressFrame(process)
            progressFrame.process = process

            val inputAndErrorStreamBuffered = process.inputStream.bufferedReader()

            val outputStringBuilder = StringBuilder()

            inputAndErrorStreamBuffered.forEachLine { line ->
                outputStringBuilder.append(line).append("\n")

                if (totalDuration == 0.0) {
                    val durationRegex = """(?:Duration:|"DURATION":)\s*([\d:.]+)""".toRegex(RegexOption.IGNORE_CASE)
                    val durationMatch = durationRegex.find(line)?.groupValues?.getOrNull(1)

                    if (durationMatch != null) {
                        totalDuration = timeCalculator.parseTimeToSeconds(durationMatch)
                        logger.info("Total Processing Duration: $totalDuration seconds")
                    }
                }

                progressFrame.handleProgressUpdate(line, totalDuration, progressFrame, timeCalculator)
            }

            val output = outputStringBuilder.toString().trim()

            progressFrame.close()

            val exitCode = process.waitFor()

            if (exitCode != 0) {
                logger.warning("process.errorStream:\n${process.errorStream}")
                throw RuntimeException("Process failed with exit code: $exitCode")
            }

            logger.info("Output:\n$output")

            logger.info("exitCode:\n$exitCode")

            return Pair(exitCode, output)
        } else {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()

            val output = process.inputStream.bufferedReader().readText().trim()
            logger.info("Output:\n$output")

            val exitCode = process.waitFor()

            if (exitCode != 0) {
                throw RuntimeException("Process failed with exit code: $exitCode")
            }

            logger.info("exitCode:\n$exitCode")

            return Pair(exitCode, output)
        }
    }
}
