package interfaces

import java.io.File

interface VideoSubtitle {
    fun buildAndRunCommand(videoFile: File, subtitleFile: File)
}
