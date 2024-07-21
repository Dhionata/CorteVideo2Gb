package data

import interfaces.CommandRunner
import interfaces.SegmentTimeCalculator
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import java.util.logging.Logger

class CommandRunnerImp(
    private val segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator(),
    private val notifier: UserNotifier = JOptionPaneUserNotifier()
) : CommandRunner {
    private val logger = Logger.getLogger(this.javaClass.name)
    private lateinit var progressFrame: JOptionPaneUserNotifier.ProgressFrame
    private val messages = Message().messages

    override fun runCommand(
        command: Array<String>,
        streamTime: Double,
    ) {
        if (notifier is JOptionPaneUserNotifier) {
            logger.info("notifier is JoptionPaneUserNotifier")

            var totalDuration = streamTime

            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            progressFrame = notifier.ProgressFrame(process)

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

                handleProgressUpdate(line, totalDuration)
            }
            progressFrame.close()

            val exitCode = process.waitFor()
            if (exitCode != 0 && !progressFrame.userCancelled) {
                notifier.showError("Process failed with exit code: $exitCode")
                throw RuntimeException("Process failed with exit code: $exitCode")
            }
        } else {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            process.inputStream.bufferedReader().use { reader ->
                reader.lines().forEach { logger.info(it) }
            }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                notifier.showError("Process failed with exit code: $exitCode")
                throw RuntimeException("Process failed with exit code: $exitCode")
            }
        }
    }

    private fun handleProgressUpdate(line: String, totalDuration: Double) {
        val result = processLine(line)
        if (result != null) {
            val (currentTime, speed) = result

            if (totalDuration > 0) {
                val progress = (currentTime / totalDuration * 100).coerceAtLeast(0.0).coerceAtMost(100.0)
                val estimatedTimeRemaining = ((totalDuration - currentTime) / speed).coerceAtLeast(0.0)

                val progressText = "${messages.getString("tempo_restante")}: ${"%.2f".format(estimatedTimeRemaining)}s"

                progressFrame.frame.isVisible = true
                progressFrame.updateProgress(progress.toInt())
                progressFrame.updateStatusLabel(progressText)

                logger.info("progress: $progress seconds remaining: $estimatedTimeRemaining")
            }
        } else {
            progressFrame.frame.isVisible = false
        }
    }

    private fun processLine(line: String): Pair<Double, Double>? {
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
