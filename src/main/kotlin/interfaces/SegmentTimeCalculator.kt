package interfaces

interface SegmentTimeCalculator {
    fun calculateSegmentTime(bitrate: Double): Double
    fun parseTimeToSeconds(timeString: String): Double
}
