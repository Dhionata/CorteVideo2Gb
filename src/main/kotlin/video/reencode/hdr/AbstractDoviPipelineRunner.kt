package video.reencode.hdr

import java.io.File

/**
 * Base class for Dolby Vision pipeline conversions.
 * Provides common utilities for extracting HEVC streams and executing piped processes,
 * following SOLID principles to avoid scattered internal functions.
 */
abstract class AbstractDoviPipelineRunner {

    /**
     * Executes a sequence of external commands connected via standard input/output pipes.
     *
     * @param commands A list of commands, where each command is a list of its arguments.
     */
    protected fun runPipeline(commands: List<List<String>>) {
        val builders = commands.map { cmd ->
            ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.INHERIT)
        }

        val processes = ProcessBuilder.startPipeline(builders)
        val exitCode = processes.last().waitFor()
        for (process in processes) {
            process.waitFor()
        }

        if (exitCode != 0) {
            throw RuntimeException("Pipeline execution failed with exit code $exitCode")
        }
    }

    /**
     * Builds the base FFmpeg command to extract an HEVC stream from a video file to stdout.
     * Reused across different pipeline stages.
     */
    protected fun buildBaseExtractCmd(videoFile: File): List<String> {
        return listOf(
            "ffmpeg",
            "-y",
            "-i",
            videoFile.absolutePath,
            "-c:v",
            "copy",
            "-bsf:v",
            "hevc_mp4toannexb",
            "-f",
            "hevc",
            "-"
        )
    }
}
