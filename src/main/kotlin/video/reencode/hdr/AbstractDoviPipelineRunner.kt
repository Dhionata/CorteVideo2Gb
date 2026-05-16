package video.reencode.hdr

import java.io.File
import org.slf4j.Logger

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
     * @param logger The logger instance used to report pipeline errors.
     */
    protected fun runPipeline(commands: List<List<String>>, logger: Logger) {
        val processes = commands.map { cmd ->
            ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.INHERIT).start()
        }

        val threads = mutableListOf<Thread>()
        for (i in 0 until processes.size - 1) {
            val t = Thread {
                try {
                    processes[i].inputStream.copyTo(processes[i + 1].outputStream)
                    processes[i + 1].outputStream.close()
                } catch (e: Exception) {
                    logger.error("Pipe Error between process $i and ${i + 1}", e)
                }
            }.apply { start() }
            threads.add(t)
        }

        val exitCode = processes.last().waitFor()
        for (i in 0 until processes.size - 1) {
            processes[i].waitFor()
        }

        threads.forEach { it.join() }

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
            "ffmpeg", "-y", "-i", videoFile.absolutePath,
            "-c:v", "copy", "-bsf:v", "hevc_mp4toannexb",
            "-f", "hevc", "-"
        )
    }
}
