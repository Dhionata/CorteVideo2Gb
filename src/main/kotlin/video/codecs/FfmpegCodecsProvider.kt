package video.codecs

import data.command.CommandRunner
import java.util.logging.Logger

class FfmpegCodecsProvider(private val commandRunner: CommandRunner) : CodecsProvider {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getAvailableCodecs(): Array<String> {
        val availableEncoders = mutableListOf<String>()
        var inListSection = false
        val ffmpegCommand = arrayOf("ffmpeg", "-hide_banner", "-encoders")

        try {
            val (_, output) = commandRunner.runCommand(ffmpegCommand)

            output.lines().forEach { line ->
                val trimmedLine = line.trim()

                if (!inListSection) {
                    if (trimmedLine.startsWith("------")) {
                        inListSection = true
                    }
                } else {
                    if (trimmedLine.isNotBlank()) {
                        val matchResult = Regex("""^[VASFXBD.]{6}\s+(\S+)""").find(trimmedLine)
                        matchResult?.let {
                            val encoderName = it.groupValues[1]
                            availableEncoders.add(encoderName)
                        }
                    }
                }
            }
        } catch (e: RuntimeException) {
            logger.severe("Failed to retrieve FFmpeg codecs using CommandRunner. Command: '${ffmpegCommand.joinToString(" ")}'. Error: ${e.message}")

            return emptyArray()

        } catch (e: Exception) {
            logger.severe("An unexpected error occurred while parsing FFmpeg codecs output. Error: ${e.message}")
            e.printStackTrace()
            return emptyArray()
        }

        return availableEncoders.toTypedArray().also {
            if (it.isNotEmpty()) {
                logger.info("Successfully retrieved ${it.size} FFmpeg encoders: ${it.contentToString()}")
            } else {
                logger.warning("No FFmpeg encoders found or an error occurred during retrieval.")
            }
        }
    }
}
