package data.bitrate

import java.io.File

interface BitRateCalculator {
    fun calculateBitRate(file: File): Double
}
