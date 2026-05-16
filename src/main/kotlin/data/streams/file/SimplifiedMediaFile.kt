package data.streams.file

import data.streams.StreamUtils
import java.io.File

/**
 * A concrete implementation of [MediaFile] that simplifies and unifies container metadata from different providers.
 *
 * It maps raw property maps from analysis tools into standard [MediaFile] properties and provides
 * a factory method to merge data from multiple providers.
 */
class SimplifiedMediaFile(
    override var originalFile: File? = null,
    override var formatName: String? = null,
    override var duration: String? = null,
    override var fileSize: String? = null,
    override var bitrate: String? = null,
    override var title: String? = null,
    override var encoder: String? = null,
) : MediaFile {

    constructor(streamMap: Map<String, String>, originalSourceFile: File?) : this() {
        this.originalFile = originalSourceFile
        this.formatName = streamMap["format_long_name"] ?: streamMap["Format"]
        this.duration = streamMap["tags.DURATION-eng"] ?: streamMap["duration"] ?: streamMap["Duration"] ?: streamMap["tags.DURATION"]
        this.fileSize = streamMap["size"] ?: streamMap["FileSize"]
        this.bitrate = streamMap["bit_rate"] ?: streamMap["OverallBitRate"]
        this.title = streamMap["tags.title"] ?: streamMap["Title"]
        this.encoder = streamMap["tags.encoder"] ?: streamMap["Encoded_Application_Name"]
    }

    companion object {
        internal fun createFromProviders(providers: List<MediaFile>, originalFile: File): SimplifiedMediaFile {
            val merged = SimplifiedMediaFile(originalFile)
            merged.formatName = StreamUtils.mergeProperty("formatName", providers, MediaFile::formatName)
            merged.duration = StreamUtils.mergeProperty("duration", providers, MediaFile::duration)
            merged.fileSize = StreamUtils.mergeProperty("fileSize", providers, MediaFile::fileSize)
            merged.bitrate = StreamUtils.mergeProperty("bitrate", providers, MediaFile::bitrate)
            merged.title = StreamUtils.mergeProperty("title", providers, MediaFile::title)
            merged.encoder = StreamUtils.mergeProperty("encoder", providers, MediaFile::encoder)
            return merged
        }
    }
}
