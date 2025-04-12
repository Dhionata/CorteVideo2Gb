package video.reencode

import java.io.File

interface FileRecoder {
    fun recodeFile(inputFile: File, desiredSizeInGB: Double?): File
}
