package data.command

import data.segment.SegmentTimeCalculator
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
        segmentTimeCalculator: SegmentTimeCalculator,
        notifier: UserNotifier,
    ) {
        logger.info("command: ${command.joinToString(" ")}")

        if (notifier is JOptionPaneUserNotifier) {
            logger.info("notifier is JOptionPaneUserNotifier")

            var totalDuration = streamTime

            val process = ProcessBuilder(*command).directory(File(command[2]).parentFile).redirectErrorStream(true).start()

            val progressFrame = ProgressFrame(process)
            progressFrame.process = process

            val inputAndErrorStreamBuffered = process.inputStream.bufferedReader()

            inputAndErrorStreamBuffered.forEachLine { line ->
                logger.info(line)

                if (totalDuration == 0.0 && line.contains("Duration:")) {
                    val durationRegex = """Duration:\s*([\d:.]+)""".toRegex()
                    val durationMatch = durationRegex.find(line)?.groupValues?.getOrNull(1)

                    if (durationMatch != null) {
                        totalDuration = segmentTimeCalculator.parseTimeToSeconds(durationMatch)
                        logger.info("Total Processing Duration: $totalDuration seconds")
                    }
                }

                progressFrame.handleProgressUpdate(line, totalDuration, progressFrame, segmentTimeCalculator)
            }

            progressFrame.close()

            val exitCode = process.waitFor()

            if (exitCode != 0) {
                logger.warning("process.errorStream:\n${process.errorStream}")
                throw RuntimeException("Process failed with exit code: $exitCode")
            }
        } else {
            val process = ProcessBuilder(*command).start()

            process.inputStream.bufferedReader().use { reader ->
                reader.forEachLine { logger.info(it) }
            }

            process.errorStream.bufferedReader().use { reader ->
                reader.forEachLine { logger.warning(it) }
            }

            val exitCode = process.waitFor()

            if (exitCode != 0) {
                throw RuntimeException("Process failed with exit code: $exitCode")
            }
        }
    }
}
