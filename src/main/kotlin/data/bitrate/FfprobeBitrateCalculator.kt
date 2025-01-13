package data.bitrate

import data.command.CommandRunner
import java.io.File
import java.util.logging.Logger

class FfprobeBitrateCalculator : BitRateCalculator {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun calculateBitRate(file: File, commandRunner: CommandRunner): Double {
        val bitrate = commandRunner.runCommand(
            arrayOf(
                "ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "format=bit_rate", "-of", "default=noprint_wrappers=1:nokey=1", file.absolutePath
            ), notifier = null
        ).second.toDouble()

        return if (bitrate > 0) {
            bitrate
        } else {
            commandRunner.runCommand(
                arrayOf(
                    "ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=bit_rate", "-of", "default=noprint_wrappers=1:nokey=1", file.absolutePath
                ), notifier = null
            ).second.toDouble()
        }.also { logger.info("${javaClass.name} result: $it") }
    }
}
