package video.reencode.hdr.pipeline

import data.command.CommandRunner
import java.io.File

/** Extracts exactly the primary HEVC video stream in Annex B form. */
class HdrHevcExtractor(
    commandRunner: CommandRunner,
) {
    private val executor = HdrCommandExecutor(commandRunner)

    fun extract(source: File, destination: File) {
        executor.run(
            listOf(
                "ffmpeg",
                "-hide_banner",
                "-loglevel",
                "error",
                "-y",
                "-i",
                source.absolutePath,
                "-map",
                "0:v:0",
                "-an",
                "-sn",
                "-dn",
                "-c:v",
                "copy",
                "-bsf:v",
                "hevc_mp4toannexb",
                "-f",
                "hevc",
                destination.absolutePath,
            )
        )
        requireValidOutput(destination, "extração HEVC")
    }

    private fun requireValidOutput(file: File, operation: String) {
        check(file.isFile && file.length() > 0L) {
            "A $operation não gerou um fluxo HEVC válido."
        }
    }
}
