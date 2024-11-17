package data.streams

class SimplifiedAudioStream(
    val index: String = "Unknown",
    val language: String = "Unknown",
    val codec: String = "Unknown",
    val sampleRate: String = "Unknown",
    val channels: String = "Unknown",
    val bitrate: String = "Unknown",
    val title: String? = null,
) {
    val unknownCount: Int
        get() = listOf(language, codec, sampleRate, channels, bitrate).count { it == "Unknown" }

    fun defaultSelectedStream(streamMap: Map<String, String>): SimplifiedAudioStream {
        return SimplifiedAudioStream(
            streamMap["index"] ?: streamMap["@typeorder"] ?: "Unknown",
            streamMap["language"] ?: streamMap["tags.language"] ?: streamMap["Language"] ?: "Unknown",
            streamMap["codec_name"] ?: streamMap["Format"] ?: streamMap["codec_tag_string"] ?: "Unknown",
            streamMap["sample_rate"] ?: streamMap["SamplingRate"] ?: "Unknown",
            streamMap["channels"] ?: streamMap["Channels"] ?: "Unknown",
            streamMap["bit_rate"] ?: streamMap["tags.BPS"] ?: streamMap["tags.BPS-eng"] ?: streamMap["BitRate"] ?: "Unknown",
            streamMap["Title"] ?: streamMap["Format_Commercial_IfAny"]
        )
    }
}
