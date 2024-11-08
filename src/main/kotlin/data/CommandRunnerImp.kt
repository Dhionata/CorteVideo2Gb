package data

import interfaces.CommandRunner
import interfaces.Progress
import interfaces.SegmentTimeCalculator
import ui.JOptionPaneUserNotifier
import ui.interfaces.ProgressFrame
import ui.interfaces.UserNotifier
import java.io.File
import java.util.logging.Logger

class CommandRunnerImp : CommandRunner {
    private val logger = Logger.getLogger(this.javaClass.name)
    private val messages = Message().messages

    override fun runCommand(
        command: Array<String>,
        streamTime: Double,
        segmentTimeCalculator: SegmentTimeCalculator,
        notifier: UserNotifier
    ) {
        logger.info("command: ${command.joinToString(" ")}")

        if (notifier is JOptionPaneUserNotifier) {
            logger.info("notifier is JOptionPaneUserNotifier")

            var totalDuration = streamTime

            val process =
                ProcessBuilder(*command).directory(File(command[2]).parentFile).redirectErrorStream(true).start()

            val progressFrame = ProgressFrame(process)
            progressFrame.process = process

            val reader = process.inputStream.bufferedReader()

            reader.lines().forEach { line ->
                logger.info(line)

                if (totalDuration == 0.0 && line.contains("Duration:")) {
                    val durationRegex = """Duration:\s*([\d:.]+)""".toRegex()
                    val durationMatch = durationRegex.find(line)?.groupValues?.getOrNull(1)

                    if (durationMatch != null) {
                        totalDuration = segmentTimeCalculator.parseTimeToSeconds(durationMatch)
                        logger.info("Total Processing Duration: $totalDuration seconds")
                    }
                }

                handleProgressUpdate(line, totalDuration, progressFrame, segmentTimeCalculator)
            }
            progressFrame.close()

            val exitCode = process.waitFor()

            if (exitCode != 0 && !progressFrame.userCancelled) {
                logger.info("process.errorStream: ${process.errorStream}")
                throw RuntimeException("Process failed with exit code: $exitCode")
            }
        } else {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            process.inputStream.bufferedReader().use { reader ->
                reader.lines().forEach { logger.info(it) }
            }

            val exitCode = process.waitFor()

            if (exitCode != 0) {
                throw RuntimeException("Process failed with exit code: $exitCode")
            }
        }
    }

    private fun handleProgressUpdate(
        line: String,
        totalDuration: Double,
        notifier: Progress,
        segmentTimeCalculator: SegmentTimeCalculator
    ) {
        val result = processLine(line, segmentTimeCalculator)
        if (result != null) {
            val (currentTime, speed) = result

            if (totalDuration > 0) {
                val progress = (currentTime / totalDuration * 100).coerceAtLeast(0.0).coerceAtMost(100.0)
                val estimatedTimeRemaining = ((totalDuration - currentTime) / speed).coerceAtLeast(0.0)

                val progressText = "${messages.getString("tempo_restante")}: ${"%.2f".format(estimatedTimeRemaining)}s"

                notifier.updateProgress(progress.toInt(), progressText)

                logger.info("progress: $progress seconds remaining: $estimatedTimeRemaining")
            }
        }
    }

    private fun processLine(line: String, segmentTimeCalculator: SegmentTimeCalculator): Pair<Double, Double>? {
        return if (line.contains("time=") && line.contains("speed=")) {
            val timeRegex = """time=([\d:.]+)""".toRegex()
            val speedRegex = """speed=\s*([\d.]+)\s*x""".toRegex()

            val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
            val speedMatch = speedRegex.find(line)?.groupValues?.getOrNull(1)

            logger.info("Time Match: $timeMatch")
            logger.info("Speed Match: $speedMatch")

            if (timeMatch != null && speedMatch != null) {
                val currentTime = segmentTimeCalculator.parseTimeToSeconds(timeMatch)
                val speed = speedMatch.toDouble()
                Pair(currentTime, speed)
            } else {
                null
            }
        } else {
            null
        }
    }
}
