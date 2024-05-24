package interfaces

import java.io.File

// Interface for video file selection
interface VideoFileSelector {
    fun selectFile(): File?
}
