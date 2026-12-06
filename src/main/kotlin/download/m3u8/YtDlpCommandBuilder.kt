package download.m3u8

import data.command.ExecutableResolver
import java.io.File

/**
 * Builds `yt-dlp` command arrays that always select the highest available resolution and
 * merge/remux using FFmpeg stream copy without ever re-encoding.
 */
class YtDlpCommandBuilder(
    private val ffmpegLocationProvider: () -> String? = ::resolveDefaultFfmpegLocation,
) {
    companion object {
        const val OUTPUT_PATH_PREFIX = "CORTEVIDEO_OUTPUT:"

        private fun resolveDefaultFfmpegLocation(): String? {
            val resolved = ExecutableResolver.resolve(arrayOf("ffmpeg")).firstOrNull() ?: return null
            val file = File(resolved)
            return if (file.isFile) file.parentFile?.absolutePath else null
        }
    }

    /**
     * Constructs the `yt-dlp` command array for downloading [url] at maximum available resolution
     * with zero re-encoding.
     */
    fun build(
        executable: String,
        url: String,
        outputDirectory: File,
        outputFormat: M3u8OutputFormat,
        customBaseName: String? = null,
        referer: String? = null,
        userAgent: String? = null,
    ): Array<String> {
        val command = mutableListOf(
            executable,
            "--no-playlist",
            "--no-simulate",
            "--newline",
            "--progress",
            "--concurrent-fragments", "8",
            "-f", "bestvideo+bestaudio/best",
            "-S", "res,fps,hdr,br",
            "--windows-filenames",
        )

        ffmpegLocationProvider()?.takeIf { it.isNotBlank() }?.let { ffmpegDir ->
            command.addAll(listOf("--ffmpeg-location", ffmpegDir))
        }

        val mergeFormat = when (outputFormat) {
            M3u8OutputFormat.MP4 -> "mp4"
            M3u8OutputFormat.MKV -> "mkv"
            M3u8OutputFormat.TS -> "mkv"
        }
        command.addAll(listOf("--merge-output-format", mergeFormat))
        command.addAll(listOf("--remux-video", outputFormat.extension))

        if (!referer.isNullOrBlank()) {
            command.addAll(listOf("--referer", referer))
        }
        if (!userAgent.isNullOrBlank()) {
            command.addAll(listOf("--user-agent", userAgent))
        }

        val outputTemplate = if (!customBaseName.isNullOrBlank()) {
            "$customBaseName.%(ext)s"
        } else {
            "%(title).100B [%(id)s].%(ext)s"
        }

        command.addAll(
            listOf(
                "-P", outputDirectory.absolutePath,
                "-o", outputTemplate,
                "--print", "after_move:$OUTPUT_PATH_PREFIX%(filepath)s",
                "--",
                url,
            )
        )

        return command.toTypedArray()
    }
}
