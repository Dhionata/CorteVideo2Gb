package download.m3u8

/**
 * Classification of an inspected media URL used to select the optimal lossless download strategy.
 */
enum class StreamSourceType {
    HLS_PLAYLIST,
    DASH_MANIFEST,
    SEGMENT_SEQUENCE,
    WEBPAGE_OR_GENERIC,
}
