package download.m3u8

/**
 * Categorized failure reasons detected while inspecting or downloading an M3U8 URL.
 */
enum class M3u8InspectionFailure {
    SEGMENT_URL_NOT_PLAYLIST,
    HTML_PAGE_INSTEAD_OF_PLAYLIST,
    NOT_AN_M3U8_PLAYLIST,
    HTTP_ERROR,
    YT_DLP_FAILED,
}
