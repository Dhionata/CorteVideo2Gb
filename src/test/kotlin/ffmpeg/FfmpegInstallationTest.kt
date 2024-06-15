package ffmpeg

import org.junit.jupiter.api.Test

class FfmpegInstallationTest {

    @Test
    fun testFfmpegInstallation() = try {
        val process = ProcessBuilder("ffmpeg", "-version")
            .redirectOutput(ProcessBuilder.Redirect.INHERIT)
            .redirectError(ProcessBuilder.Redirect.INHERIT)
            .start()

        val exitCode = process.waitFor()
        assert(exitCode == 0) { "FFmpeg não está instalado." }
    } catch (e: Exception) {
        assert(false) { "Erro ao executar o comando FFmpeg.\n$e" }
    }
}
