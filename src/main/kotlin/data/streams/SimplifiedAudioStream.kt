package data.streams

class SimplifiedAudioStream(
    var index: String? = null,
    var language: String? = null,
    var codec: String? = null,
    var sampleRate: String? = null,
    var channels: String? = null,
    var bitrate: String? = null,
    var title: String? = null,
) {
    val unknownOrNullCount: Int
        get() = listOf(index, language, codec, sampleRate, channels, bitrate, title).count { it == "Unknown" || it == null }

    constructor(streamMap: Map<String, String>) : this() {
        val simplifiedAudioStream = defaultSelectedStream(streamMap)
        index = simplifiedAudioStream.index
        language = simplifiedAudioStream.language
        codec = simplifiedAudioStream.codec
        sampleRate = simplifiedAudioStream.sampleRate
        channels = simplifiedAudioStream.channels
        bitrate = simplifiedAudioStream.bitrate
        title = simplifiedAudioStream.title
    }

    private fun defaultSelectedStream(streamMap: Map<String, String>): SimplifiedAudioStream {
        return SimplifiedAudioStream(
            streamMap["index"] ?: streamMap["@typeorder"] ?: "Unknown",
            streamMap["language"] ?: streamMap["tags.language"] ?: streamMap["Language"] ?: "Unknown",
            streamMap["codec_long_name"] ?: streamMap["codec_name"] ?: streamMap["Format"] ?: streamMap["codec_tag_string"] ?: "Unknown",
            streamMap["sample_rate"] ?: streamMap["SamplingRate"] ?: "Unknown",
            streamMap["channels"] ?: streamMap["Channels"] ?: "Unknown",
            streamMap["bit_rate"] ?: streamMap["tags.BPS"] ?: streamMap["tags.BPS-eng"] ?: streamMap["BitRate"] ?: streamMap["ts_packetsize"] ?: "Unknown",
            streamMap["Title"] ?: streamMap["Format_Commercial_IfAny"] ?: streamMap["profile"] ?: "Unknown"
        )
    }

}
