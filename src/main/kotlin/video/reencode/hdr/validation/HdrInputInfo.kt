package video.reencode.hdr.validation

/**
 * The subset of source media information required by the HDR pipelines.
 */
data class HdrInputInfo(
    val container: HdrContainer,
    val videoStreamIndex: Int,
    val codec: String,
    val frameRate: String,
    val frameCount: Long?,
    val profile: String?,
)

enum class HdrContainer {
    MATROSKA,
    MP4,
}
