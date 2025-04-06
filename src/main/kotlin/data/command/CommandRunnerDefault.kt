package data.command

import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import ui.progress.Progress
import ui.progress.ProgressFrame
import java.io.File
import java.io.IOException
import java.util.logging.Logger

class CommandRunnerDefault : CommandRunner {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun runCommand(
        command: Array<String>,
        totalDuration: Double,
    ): Pair<Int, String> {
        logger.info("command:\n${command.joinToString(" ")}")

        val processBuilder = ProcessBuilder(*command).redirectErrorStream(true)

        val process: Process = try {
            processBuilder.start()
        } catch (e: IOException) {
            logger.severe("Failed to start the process: ${e.message}")
            throw RuntimeException("Failed to start the process: ${e.message}", e)
        }

        val progress: Progress? = ProgressFrame(process)

        val outputStringBuilder = StringBuilder()
        val reader = process.inputStream.bufferedReader()

        val streamTime = streamTime(command)

        try {
            reader.forEachLine { line ->
                outputStringBuilder.append(line).append("\n")
                progress?.handleProgressUpdate(line, if (totalDuration > streamTime) totalDuration else streamTime)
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

    private fun streamTime(command: Array<String>): Double {
        val file: File? = if (command.none { command.contains("ffprobe") || command.contains("mediainfo") } && command.any { File(it).exists() }) {
            File(command.first { File(it).exists() })
        } else {
            null
        }

        val streamTime = if (file != null && file.isFile) {
            listOf<Streams>(FfprobeStreams(), MediainfoStreams()).firstNotNullOf { streamImplementation ->
                streamImplementation.getVideoDurationInSeconds(file).takeIf { it != 0.0 }
            }
        } else {
            0.0
        }
        return streamTime
    }
}
