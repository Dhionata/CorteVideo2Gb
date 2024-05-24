package interfaces

// Interface for segment time calculation
interface SegmentTimeCalculator {
    fun calculateSegmentTime(bitrate: Long): Long
}
