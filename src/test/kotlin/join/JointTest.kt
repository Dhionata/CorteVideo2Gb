package join

import data.MediaAnalysisResult
import data.fileUtilities.FileUtilitiesDefault
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.video.SimplifiedVideoStream
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import support.RecordingCommandRunner
import video.codecs.CodecsProvider

class JoinTest {
    @Test
    fun joinFilesUsesConcatDemuxerWhenInputsAreCompatible() {
        val commandRunner = RecordingCommandRunner()
        val join =
            FfmpegJoin(
                commandRunner = commandRunner,
                fileUtilities = FileUtilitiesDefault(),
                codecsProvider =
                    object : CodecsProvider {
                        override fun getAvailableCodecs(): Array<String> = arrayOf("libx264")
                    },
                userNotifier = FakeUserNotifier()
            )

        val inputFile = File("src/test/resources/test.mp4")
        val analysisResults =
            listOf(
                MediaAnalysisResult(
                    SimplifiedMediaFile(originalFile = inputFile),
                    listOf(SimplifiedVideoStream(index = "0", codec = "h264", width = "1920", height = "1080", frameRate = "30/1")),
                    listOf(SimplifiedAudioStream(index = "1", codec = "aac")),
                    emptyList()
                ),
                MediaAnalysisResult(
                    SimplifiedMediaFile(originalFile = inputFile),
                    listOf(SimplifiedVideoStream(index = "0", codec = "h264", width = "1920", height = "1080", frameRate = "30/1")),
                    listOf(SimplifiedAudioStream(index = "1", codec = "aac")),
                    emptyList()
                )
            )

        join.joinFiles(analysisResults)

        val command = commandRunner.commands.single()
        assertTrue(command.containsAll(listOf("-f", "concat", "-safe", "0")))
        assertEquals("ffmpeg", command.first())
    }
}
