package data.bitrate

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import java.io.File

interface BitRateCalculator {
    fun calculateBitRate(file: File, commandRunner: CommandRunner = CommandRunnerDefault()): Double
}
