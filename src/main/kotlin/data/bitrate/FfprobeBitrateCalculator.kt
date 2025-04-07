package data.bitrate

import data.command.CommandRunner
import java.io.File
import java.util.logging.Logger

class FfprobeBitrateCalculator(private val commandRunner: CommandRunner) : BitRateCalculator {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun calculateBitRate(file: File): Double {
        val array = arrayOf(
            "ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "format=bit_rate", "-of", "default=noprint_wrappers=1:nokey=1", file.path
        )

        val bitrate = commandRunner.runCommand(array).second.toDouble()

        return if (bitrate > 0) {
            bitrate
        } else {
            array[6] = "stream=bit_rate"
            commandRunner.runCommand(array).second.toDouble()
        }.also { logger.info("bitrate: $it") }
    }
}
