package interfaces

import java.io.File

// Interface for bitrate calculation
interface BitrateCalculator {
    fun calculateBitrate(file: File): Long
}
