package mp4.extension

import java.io.File

class ChangeExtensionDefault : ChangeExtension {
    override fun changeExtension(file: File): Boolean {
        return try {
            file.renameTo(File(file.parentFile, "${file.nameWithoutExtension}.mp4"))
        } catch (e: Exception) {
            throw Exception(e)
        }
    }
}
