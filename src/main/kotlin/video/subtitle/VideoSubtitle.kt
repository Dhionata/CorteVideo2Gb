package video.subtitle

import java.io.File

interface VideoSubtitle {
    fun hardSubtitles(videoFile: File, subtitleFile: File)
}
