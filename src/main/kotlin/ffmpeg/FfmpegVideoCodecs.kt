package ffmpeg

import interfaces.Codecs
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.logging.Logger

class FfmpegVideoCodecs : Codecs {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getAvailableCodecs(): Array<String> {
        val availableEncoders = mutableListOf<String>()
        try {
            val process = ProcessBuilder("ffmpeg", "-encoders")
                .redirectErrorStream(true)
                .start()

            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line: String?
                var inListSection = false
                while (reader.readLine().also { line = it } != null) {
                    line = line?.trim() ?: continue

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
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return availableEncoders.toTypedArray().also { logger.info(it.toList().toString()) }
    }
}
