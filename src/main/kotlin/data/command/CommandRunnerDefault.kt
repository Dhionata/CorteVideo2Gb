package data.command

import data.streams.Streams
import ui.progress.Progress
import java.io.File
import java.io.IOException
import java.util.logging.Logger

class CommandRunnerDefault(private val streamsImplementations: Set<Streams>, private val progress: Progress) : CommandRunner {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun runCommand(
        command: Array<String>,
    ): Pair<Int, String> {
        logger.info("command:\n${command.joinToString(" ")}")

        val processBuilder = ProcessBuilder(*command).redirectErrorStream(true)

        val process: Process = try {
            processBuilder.start()
        } catch (e: IOException) {
            logger.severe("Failed to start the process: ${e.message}")
            throw RuntimeException("Failed to start the process: ${e.message}", e)
        }

        progress.process = process

        val outputStringBuilder = StringBuilder()
        val reader = process.inputStream.bufferedReader()

        val totalDuration = totalDuration(command)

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

    private fun totalDuration(command: Array<String>): Double {
        val file: File? = if (command.any { File(it).exists() }) {
            File(command.first { File(it).exists() })
        } else {
            null
        }

        val streamTime = if (file != null && file.isFile) {
            streamsImplementations.firstNotNullOf { streamImplementation ->
                streamImplementation.getVideoStreamDurationInSeconds(file).takeIf { it != 0.0 }
            }
        } else {
            0.0
        }
        return streamTime
    }
}
