import interfaces.BitrateCalculator
import java.io.File

class FfmpegBitrateCalculator : BitrateCalculator {
    override fun calculateBitrate(file: File): Long {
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
        }
    }

    private fun executeFfprobeCommand(command: Array<String>): Long {
        return try {
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().readText().trim()
            val bitrate = output.toLongOrNull()
            bitrate ?: -1
        } catch (e: Exception) {
            throw RuntimeException(e)
        }
    }
}
