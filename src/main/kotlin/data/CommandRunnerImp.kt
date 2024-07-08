package data

import interfaces.CommandRunner
import interfaces.SegmentTimeCalculator
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import java.util.logging.Logger

class CommandRunnerImp : CommandRunner {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun runCommand(
        command: Array<String>,
        streamTime: Double,
        segmentTimeCalculator: SegmentTimeCalculator,
        notifier: UserNotifier
    ) {
        if (notifier is JOptionPaneUserNotifier) {
            logger.info("notifier is JoptionPaneUserNotifier")
            val progressFrame = notifier.ProgressFrame()

            var totalDuration = streamTime

            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val reader = process.inputStream.bufferedReader()

            var lastTime = 0.0

            reader.lines().forEach { line ->
                logger.info(line)

                // Procura pela duração total na saída do FFMPEG (ajuste o regex se necessário)
                if (totalDuration == 0.0 && line.contains("Duration:")) {
                    val durationRegex = """Duration:\s*([\d:.]+)""".toRegex()
                    val durationMatch = durationRegex.find(line)?.groupValues?.getOrNull(1)
                    if (durationMatch != null) {
                        totalDuration = segmentTimeCalculator.parseTimeToSeconds(durationMatch)
                        logger.info("Total Processing Duration: $totalDuration seconds")
                    }
                }

                if (line.contains("time=") && line.contains("speed=")) {
                    val timeRegex = """time=([\d:.]+)""".toRegex()
                    val speedRegex = """speed=\s*([\d.]+)\s*x""".toRegex()

                    val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
                    val speedMatch = speedRegex.find(line)?.groupValues?.getOrNull(1)

                    logger.info("Time Match: $timeMatch")
                    logger.info("Speed Match: $speedMatch")

                    if (timeMatch != null && speedMatch != null && totalDuration > 0) { // Verifica se totalDuration foi definido
                        val currentTime = segmentTimeCalculator.parseTimeToSeconds(timeMatch)
                        val speed = speedMatch.toDouble()

                        val progress = (currentTime / totalDuration * 100).coerceAtMost(100.0)
                        val estimatedTimeRemaining = ((totalDuration - currentTime) / speed).coerceAtLeast(0.0)

                        val progressText = "Tempo restante: ${
                            "%.2f".format(
                                estimatedTimeRemaining
                            )
                        }s"

                        progressFrame.updateProgress(progress.toInt())
                        progressFrame.updateStatusLabel(progressText)

                        logger.info(
                            "progress: $progress seconds remaining: $estimatedTimeRemaining"
                        )

                        lastTime = currentTime
                    } else {
                        logger.warning("Invalid time or speed information, or total duration not yet found: $line")
                    }
                } else if (line.contains("time=N/A") || line.contains("speed=N/A")) {
                    logger.warning("Time or speed information not available: $line")
                    progressFrame.close()
                }
            }

            val exitCode = process.waitFor()
            if (exitCode != 0) {
                notifier.showError("Process failed with exit code: $exitCode")
                throw RuntimeException("Process failed with exit code: $exitCode")
            }

            progressFrame.close()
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
}
