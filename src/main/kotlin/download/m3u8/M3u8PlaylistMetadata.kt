package download.m3u8

/**
 * Metadata obtained from inspecting an M3U8 playlist before invoking FFmpeg.
 *
 * @property effectiveUrl The URL that FFmpeg should open (either the original URL or a resolved best variant URL).
 * @property selectedProgramIndex Zero-based FFmpeg HLS program index when [effectiveUrl] is a master playlist
 *                                with separate `#EXT-X-MEDIA` renditions, or `null` otherwise.
 * @property isDirectMediaPlaylist `true` when [effectiveUrl] is known to be a single media playlist.
 * @property totalDurationSeconds Total VOD duration in seconds computed from `#EXTINF` tags, or `null` if unknown/live.
 */
data class M3u8PlaylistMetadata(
    val effectiveUrl: String,
    val selectedProgramIndex: Int? = null,
    val isDirectMediaPlaylist: Boolean = false,
    val totalDurationSeconds: Double? = null,
    val failureReason: M3u8InspectionFailure? = null,
    val httpStatusCode: Int? = null,
    val sourceType: StreamSourceType = StreamSourceType.HLS_PLAYLIST,
)
