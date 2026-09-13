package video.reencode.hdr.pipeline

import java.io.File
import java.util.*

object HdrTempDirectory {
    fun create(prefix: String): File {
        val directory = File(System.getProperty("java.io.tmpdir"), "$prefix${UUID.randomUUID()}")
        check(directory.mkdirs()) { "Não foi possível criar o diretório temporário HDR." }
        return directory
    }
}
