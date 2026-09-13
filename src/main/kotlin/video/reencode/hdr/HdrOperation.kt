package video.reencode.hdr

/**
 * Describes the output contract of a Dolby Vision conversion operation.
 */
enum class HdrOperation(
    val outputSuffix: String,
) {
    /** Removes Dolby Vision metadata and leaves the HDR10 base layer. */
    TO_HDR10("_HDR10"),

    /** Converts Dolby Vision RPU metadata into approximate HDR10+ metadata. */
    TO_HDR10_PLUS_DYNAMIC("_HDR10Plus_Dynamic"),

    /** Preserves an already present HDR10+ stream while removing Dolby Vision metadata. */
    KEEP_HDR10_PLUS("_Pure_HDR10Plus"),
}
