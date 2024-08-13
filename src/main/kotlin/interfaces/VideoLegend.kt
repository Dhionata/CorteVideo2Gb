package interfaces

import java.io.File

interface VideoLegend {
    fun buildAndRunCommand(videoFile: File, subtitleFile: File)
}
