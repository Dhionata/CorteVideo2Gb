import interfaces.BitrateCalculator
import java.io.File
import java.util.logging.Logger

class FfmpegBitrateCalculator : BitrateCalculator {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun calculateBitrate(file: File): Double {
        val bitrate = executeFfprobeCommand(
            arrayOf(
                "ffprobe", "-v", "error", "-select_streams", "v:0",
                "-show_entries", "format=bit_rate", "-of", "default=noprint_wrappers=1:nokey=1", file.absolutePath
            )
        )

        return if (bitrate > 0) {
            bitrate
        } else {
            executeFfprobeCommand(
                arrayOf(
                    "ffprobe", "-v", "error", "-select_streams", "v:0",
                    "-show_entries", "stream=bit_rate", "-of", "default=noprint_wrappers=1:nokey=1", file.absolutePath
                )
            )
        }.also { logger.info("FfmpegBitrateCalculator result: $it") }
    }

    private fun executeFfprobeCommand(command: Array<String>): Double {
        return try {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText().trim()
            val bitrate = output.toDouble()
            bitrate
        } catch (e: Exception) {
            throw RuntimeException(e)
        }
    }
}
