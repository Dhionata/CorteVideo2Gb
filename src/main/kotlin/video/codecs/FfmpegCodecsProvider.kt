package video.codecs

import java.util.logging.Logger

class FfmpegCodecsProvider : CodecsProvider {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getAvailableCodecs(): Array<String> {
        val availableEncoders = mutableListOf<String>()

        try {
            val process = ProcessBuilder("ffmpeg", "-encoders").redirectErrorStream(true).start()
            process.inputStream.bufferedReader().use { reader ->
                var line: String
                var inListSection = false

                while (reader.readLine().also { line = it } != null) {
                    line = line.trim()

                    if (line.startsWith("------")) {
                        inListSection = true
                        continue
                    }

                    if (inListSection && line.isNotBlank()) {
                        val matchResult = Regex("""^[VASFSXBD\.]{6}\s+(\S+)""").find(line)

                        if (matchResult != null) {
                            val encoderName = matchResult.groupValues[1]
                            availableEncoders.add(encoderName)
                        }
                    }
                }
            }
            process.waitFor()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return availableEncoders.toTypedArray().also { logger.info("availableEncoders:\n$it") }
    }
}
