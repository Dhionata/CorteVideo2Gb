package data.segment

interface TimeCalculator {
    fun calculateSegmentTime(bitrate: Double): Double
    fun parseTimeToSeconds(timeString: String): Double
    fun extractDurationFromKeyToSeconds(durationKey: String): Double
}
