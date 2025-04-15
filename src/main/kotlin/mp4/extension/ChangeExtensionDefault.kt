package mp4.extension

import java.io.File

class ChangeExtensionDefault : ChangeExtension {
    override fun changeExtension(file: File): Boolean = file.renameTo(File(file.parentFile, "${file.nameWithoutExtension}.mp4"))
}
