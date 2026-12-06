package download.m3u8

/**
 * Supported lossless container formats for M3U8 stream-copy downloads.
 *
 * @property extension The file extension (without dot) used for output files.
 * @property displayLabel Human-readable label shown in UI controls.
 */
enum class M3u8OutputFormat(
    val extension: String,
    val displayLabel: String,
) {
    MP4("mp4", "MP4 (.mp4)"),
    MKV("mkv", "MKV (.mkv)"),
    TS("ts", "MPEG-TS (.ts)");

    override fun toString(): String = displayLabel
}
