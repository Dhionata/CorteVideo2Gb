package data.streams.audio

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
        get() = listOf(index, language, codec, sampleRate, channels, bitrate, title).count { it == null }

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
            streamMap["index"] ?: streamMap["@typeorder"],
            streamMap["language"] ?: streamMap["tags.language"] ?: streamMap["Language"],
            streamMap["codec_long_name"] ?: streamMap["codec_name"] ?: streamMap["Format"] ?: streamMap["codec_tag_string"],
            streamMap["sample_rate"] ?: streamMap["SamplingRate"],
            streamMap["channels"] ?: streamMap["Channels"],
            streamMap["bit_rate"] ?: streamMap["tags.BPS"] ?: streamMap["tags.BPS-eng"] ?: streamMap["BitRate"] ?: streamMap["ts_packetsize"],
            streamMap["Title"] ?: streamMap["Format_Commercial_IfAny"] ?: streamMap["profile"]
        )
    }

}
