package video.codecs

import java.io.IOException
import java.util.logging.Logger

class FfmpegCodecsProvider : CodecsProvider {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getAvailableCodecs(): Array<String> {
        val availableEncoders = mutableListOf<String>()
        var inListSection = false

        try {
            val process = ProcessBuilder("ffmpeg", "-hide_banner", "-encoders").redirectErrorStream(true).start()

            process.inputStream.bufferedReader().use { reader ->
                reader.forEachLine { line ->
                    val trimmedLine = line.trim()

                    if (!inListSection) {
                        if (trimmedLine.startsWith("------")) {
                            inListSection = true
                        }
                        return@forEachLine
                    }

                    if (trimmedLine.isNotBlank()) {
                        val matchResult = Regex("""^[VASFXBD.]{6}\s+(\S+)""").find(trimmedLine)
                        matchResult?.let {
                            val encoderName = it.groupValues[1]
                            availableEncoders.add(encoderName)
                        }
                    }
                }
            }

            val exitCode = process.waitFor()
            if (exitCode != 0) {
                logger.warning("ffmpeg process exited with code: $exitCode")
            }

        } catch (e: IOException) {
            logger.severe("Failed to run ffmpeg. Is it installed and in the system PATH? Error: ${e.message}")
            e.printStackTrace()
        } catch (e: Exception) {
            logger.severe("An error occurred while getting FFmpeg codecs: ${e.message}")
            e.printStackTrace()
        }

        return availableEncoders.toTypedArray().also {
            logger.info("Found ${it.size} available encoders. List: ${it.contentToString()}")
        }
    }
}
