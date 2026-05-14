package video.reencode

import data.MediaAnalysisResult
import data.fileUtilities.FileUtilitiesDefault
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.video.SimplifiedVideoStream
import data.timeCalculator.DefaultTimeCalculator
import java.io.File
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import support.RecordingCommandRunner
import video.codecs.CodecsProvider

class RecodeTest {
    @Test
    fun testRecodeBuildsExpectedCommand() {
        val commandRunner = RecordingCommandRunner()
        val fileRecoder: FileRecoder =
            FfmpegFileRecoder(
                codecsProvider =
                    object : CodecsProvider {
                        override fun getAvailableCodecs(): Array<String> = arrayOf("libx264")
                    },
                userNotifier =
                    FakeUserNotifier().apply {
                        selectedCodec = "libx264"
                        desiredExtensionResponse = "mp4"
                    },
                commandRunner = commandRunner,
                fileUtilities = FileUtilitiesDefault(),
                timeCalculator = DefaultTimeCalculator()
            )

        val analysisResult =
            MediaAnalysisResult(
                SimplifiedMediaFile(
                    originalFile = File("src/test/resources/test.mkv"),
                    duration = "00:00:10.000"
                ),
                listOf(SimplifiedVideoStream(index = "0", bitrate = "1200000")),
                listOf(SimplifiedAudioStream(index = "1", codec = "aac")),
                listOf(SimplifiedSubtitleStream(index = "2"))
            )
        assertDoesNotThrow { fileRecoder.recodeFile(analysisResult) }
        assertTrue(commandRunner.commands.single().contains("-c:v"))
    }
}
