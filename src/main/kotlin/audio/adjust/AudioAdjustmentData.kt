package audio.adjust

import data.streams.audio.AudioStream

data class AudioAdjustmentData(
    val selectedStreams: List<AudioStream>,
    val adjustmentValue: Double,
    val isAdvance: Boolean,
)
