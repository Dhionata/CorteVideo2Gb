package interfaces

interface SegmentTimeCalculator {
    fun calculateSegmentTime(bitrate: Long): Long
}
