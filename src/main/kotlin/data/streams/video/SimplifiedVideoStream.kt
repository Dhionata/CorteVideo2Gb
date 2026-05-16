package data.streams.video

import data.streams.StreamUtils
import java.io.File

/**
 * A concrete implementation of [VideoStream] that unifies metadata from different providers.
 *
 * It maps raw property maps from analysis tools into standard [VideoStream] properties like resolution,
 * framerate, and bitrate. It also provides a factory method to merge data from multiple providers.
 */
class SimplifiedVideoStream(
    // Implement properties from VideoStream interface
    override var originalFile: File? = null,
    override var index: String? = null,
    override var codec: String? = null,
    override var language: String? = null,
    override var title: String? = null,
    override var width: String? = null,
    override var height: String? = null,
    override var displayAspectRatio: String? = null,
    override var frameRate: String? = null,
    override var bitrate: String? = null,
    override var pixelFormat: String? = null,
    override var frameCount: String? = null,
) : VideoStream {

    constructor(streamMap: Map<String, String>, originalSourceFile: File?) : this() {
        this.originalFile = originalSourceFile
        this.index = streamMap["index"] ?: streamMap["StreamOrder"]
        this.codec = streamMap["codec_name"] ?: streamMap["Format"]
        this.language = streamMap["tags.language"] ?: streamMap["Language"]
        this.title = streamMap["tags.title"] ?: streamMap["Title"]
        this.width = streamMap["width"] ?: streamMap["Width"]
        this.height = streamMap["height"] ?: streamMap["Height"]
        this.displayAspectRatio = streamMap["display_aspect_ratio"] ?: streamMap["DisplayAspectRatio"]
        this.frameRate = streamMap["avg_frame_rate"] ?: streamMap["FrameRate"]
        this.bitrate = streamMap["bit_rate"] ?: streamMap["BitRate"] ?: streamMap["tags.BPS"]
        this.pixelFormat = streamMap["pix_fmt"] ?: streamMap["ColorSpace"]
        this.frameCount = streamMap["tags.NUMBER_OF_FRAMES"] ?: streamMap["FrameCount"]
    }

    companion object {
        fun createFromProviders(providers: List<VideoStream>, originalFile: File): SimplifiedVideoStream {
            val merged = SimplifiedVideoStream(originalFile = originalFile)
            merged.index = StreamUtils.mergeProperty("index", providers, VideoStream::index)
            merged.codec = StreamUtils.mergeProperty("codec", providers, VideoStream::codec)
            merged.language = StreamUtils.mergeProperty("language", providers, VideoStream::language)
            // ... merge all other properties ...
            merged.width = StreamUtils.mergeProperty("width", providers, VideoStream::width)
            merged.height = StreamUtils.mergeProperty("height", providers, VideoStream::height)
            merged.displayAspectRatio = StreamUtils.mergeProperty("displayAspectRatio", providers, VideoStream::displayAspectRatio)
            merged.frameRate = StreamUtils.mergeProperty("frameRate", providers, VideoStream::frameRate)
            merged.bitrate = StreamUtils.mergeProperty("bitrate", providers, VideoStream::bitrate)
            merged.pixelFormat = StreamUtils.mergeProperty("pixelFormat", providers, VideoStream::pixelFormat)
            merged.title = StreamUtils.mergeProperty("title", providers, VideoStream::title)
            merged.frameCount = StreamUtils.mergeProperty("frameCount", providers, VideoStream::frameCount)
            return merged
        }
    }
}
