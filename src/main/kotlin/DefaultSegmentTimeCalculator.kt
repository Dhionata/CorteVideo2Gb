import interfaces.SegmentTimeCalculator
import kotlin.math.ceil

class DefaultSegmentTimeCalculator : SegmentTimeCalculator {
    override fun calculateSegmentTime(bitrate: Long): Long {
        val targetSizeBits = 1.7 * 1024 * 1024 * 1024 * 8
        return ceil(targetSizeBits / bitrate).toLong()
    }
}
