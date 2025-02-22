package video.reencode

import java.io.File

interface FileReencoder {
    fun reencodeFile(inputFile: File, desiredSizeInGB: Double?): File
}
