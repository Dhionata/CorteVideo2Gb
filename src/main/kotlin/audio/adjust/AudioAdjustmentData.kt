package audio.adjust

import data.streams.audio.AudioStream

/**
 * Data class representing the parameters for an audio timing adjustment operation.
 *
 * This class encapsulates the user's choices regarding which audio streams should be adjusted
 * and the specific time offset to apply.
 *
 * @property selectedStreams The list of [AudioStream] objects that have been selected for adjustment.
 * @property adjustmentValue The numerical value of the time adjustment to be applied, typically in seconds or milliseconds.
 * @property isAdvance A boolean flag indicating the direction of the adjustment. 
 *                     If `true`, the audio will be advanced (moved forward in time relative to the video). 
 *                     If `false`, the audio will be delayed (moved backward in time).
 */
data class AudioAdjustmentData(
    val selectedStreams: List<AudioStream>,
    val adjustmentValue: Double,
    val isAdvance: Boolean,
)
