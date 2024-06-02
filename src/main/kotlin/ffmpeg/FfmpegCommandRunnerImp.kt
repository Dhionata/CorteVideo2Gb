package ffmpeg

import interfaces.FfmpegCommandRunner
import java.util.logging.Logger

class FfmpegCommandRunnerImp : FfmpegCommandRunner {
    private val logger = Logger.getLogger(this::class.java.name)

    override fun runCommand(command: Array<String>) {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        process.inputStream.bufferedReader().use { reader ->
            reader.lines().forEach { logger.info(it) }
        }
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            throw RuntimeException("FFmpeg process failed with exit code: $exitCode")
        }
    }
}
