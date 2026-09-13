package video.reencode.hdr.pipeline

import video.reencode.hdr.HdrOperation
import java.io.File

object HdrOutputNaming {
    fun desiredOutput(source: File, operation: HdrOperation): File {
        require(source.parentFile != null) { "O arquivo HDR precisa possuir um diretório pai." }
        return File(
            source.parentFile,
            "${source.nameWithoutExtension}${operation.outputSuffix}.${source.extension}",
        )
    }
}
