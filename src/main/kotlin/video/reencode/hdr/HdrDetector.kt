package video.reencode.hdr

import java.io.File

interface HdrDetector {
    fun detectHdrType(file: File): HdrType
}
