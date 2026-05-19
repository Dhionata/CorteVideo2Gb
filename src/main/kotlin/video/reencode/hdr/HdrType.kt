package video.reencode.hdr

/**
 * Represents the various High Dynamic Range (HDR) and Standard Dynamic Range (SDR)
 * formats that can be detected in a video file.
 */
enum class HdrType {
    /** Standard Dynamic Range (BT.709 or similar). */
    SDR,

    /** Basic HDR with static metadata (SMPTE ST 2086). */
    HDR10,

    /** Advanced HDR with dynamic metadata. */
    HDR10_PLUS,

    /** Proprietary dynamic HDR format by Dolby Laboratories. */
    DOLBY_VISION,

    /** Hybrid Log-Gamma, primarily used for broadcast HDR. */
    HLG,
}
