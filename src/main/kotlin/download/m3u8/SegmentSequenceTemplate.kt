package download.m3u8

/**
 * Parsed URL template for a numbered HLS/DASH media segment sequence (e.g. `seg-9-v1-a1.m4s`, `segment_004.ts`).
 *
 * @property originAndDir Scheme, authority, and directory path ending with `/` (e.g. `https://host/path/2160p.av1.mp4/`).
 * @property filePrefix Text before the segment index (e.g. `seg-`).
 * @property segmentNumber Numeric index observed in the original URL (e.g. `9`).
 * @property padWidth Zero-padding width when the original number was zero-padded (e.g. `4` for `0009`), or `0` otherwise.
 * @property fileSuffix Text between the segment index and `.extension` (e.g. `-v1-a1`).
 * @property extension File extension without dot (e.g. `m4s`, `ts`).
 * @property rawQuery Optional raw query string (without `?`) to preserve on derived URLs.
 */
data class SegmentSequenceTemplate(
    val originAndDir: String,
    val filePrefix: String,
    val segmentNumber: Int,
    val padWidth: Int,
    val fileSuffix: String,
    val extension: String,
    val rawQuery: String? = null,
) {
    companion object {
        private val fmp4Extensions = setOf("m4s", "m4v", "m4a", "cmfv", "cmfa")
    }

    /** `true` when segments are fragmented MP4 (requiring an initialization segment with `ftyp`/`moov`). */
    val isFmp4: Boolean
        get() = extension.lowercase() in fmp4Extensions

    /** Builds the URL for segment number [index]. */
    fun segmentUrl(index: Int): String {
        val formattedNumber = if (padWidth > 1) {
            index.toString().padStart(padWidth, '0')
        } else {
            index.toString()
        }
        val base = "$originAndDir$filePrefix$formattedNumber$fileSuffix.$extension"
        return appendQuery(base)
    }

    /** Returns ordered unique candidate URLs for the fMP4 initialization segment. */
    fun initSegmentCandidates(): List<String> {
        val candidates = LinkedHashSet<String>()
        val names = buildList {
            if (fileSuffix.isNotBlank()) {
                add("init$fileSuffix.mp4")
                add("init$fileSuffix.m4s")
                add("init$fileSuffix.m4v")
                add("init$fileSuffix.m4a")
            }
            add("init.mp4")
            add("init.m4s")
            add("init-0.mp4")
        }

        names.forEach { name ->
            val base = "$originAndDir$name"
            if (!rawQuery.isNullOrBlank()) {
                candidates.add("$base?$rawQuery")
            }
            candidates.add(base)
        }
        return candidates.toList()
    }

    private fun appendQuery(base: String): String {
        return if (!rawQuery.isNullOrBlank()) "$base?$rawQuery" else base
    }
}
