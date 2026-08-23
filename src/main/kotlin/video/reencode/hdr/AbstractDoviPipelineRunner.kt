package video.reencode.hdr

import data.command.ExecutableResolver
import org.slf4j.LoggerFactory
import java.io.File

/**
 * Base class for Dolby Vision pipeline conversions.
 * Provides common utilities for extracting HEVC streams and executing piped processes,
 * following SOLID principles to avoid scattered internal functions.
 */
abstract class AbstractDoviPipelineRunner {

    companion object {
        private val logger = LoggerFactory.getLogger(AbstractDoviPipelineRunner::class.java)
    }

    /**
     * Executes a sequence of external commands connected via standard input/output pipes.
     *
     * @param commands A list of commands, where each command is a list of its arguments.
     */
    protected fun runPipeline(commands: List<List<String>>) {
        val builders = commands.map { cmd ->
            ProcessBuilder(ExecutableResolver.resolve(cmd)).redirectError(ProcessBuilder.Redirect.INHERIT)
        }

        val processes = ProcessBuilder.startPipeline(builders)

        // Read standard output of the last process in the pipeline to prevent deadlocks
        processes.lastOrNull()?.let { lastProcess ->
            lastProcess.inputStream.bufferedReader().use { reader ->
                reader.forEachLine { line ->
                    logger.info("[Pipeline Output] $line")
                }
            }
        }

        val exitCodes = processes.map { it.waitFor() }

        if (exitCodes.any { it != 0 }) {
            throw RuntimeException("Pipeline execution failed. Exit codes: $exitCodes")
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
