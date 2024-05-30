package interfaces

import java.io.File

interface BitrateCalculator {
    fun calculateBitrate(file: File): Double
}
