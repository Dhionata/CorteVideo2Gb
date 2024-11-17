package audio.adjust

data class AudioAdjustmentData(
    val selectedStreams: List<Map<String, String>>,
    val adjustmentValue: Double,
    val isAdvance: Boolean,
)
