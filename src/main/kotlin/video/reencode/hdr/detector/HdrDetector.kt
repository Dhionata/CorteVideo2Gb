package video.reencode.hdr.detector

import video.reencode.hdr.HdrType
import java.io.File

/**
 * Defines a contract for components responsible for analyzing a video file
 * to determine its High Dynamic Range (HDR) classification.
 */
interface HdrDetector {
    /**
     * Analyzes the given file and determines its specific HDR format.
     *
     * @param file The video [File] to be analyzed.
     * @return The determined [video.reencode.hdr.HdrType] (e.g., SDR, HDR10, DOLBY_VISION).
     */
    fun detectHdrType(file: File): HdrType
}
