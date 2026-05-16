package join

import data.MediaAnalysisResult
import data.fileUtilities.FileUtilitiesDefault
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.video.SimplifiedVideoStream
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import support.RecordingCommandRunner
import video.codecs.CodecsProvider

class FfmpegJoinTest {
    private val join =
        FfmpegJoin(
            commandRunner = RecordingCommandRunner(),
            fileUtilities = FileUtilitiesDefault(),
            codecsProvider =
                object : CodecsProvider {
                    override fun getAvailableCodecs(): Array<String> = arrayOf("libx264")
                },
            userNotifier = FakeUserNotifier()
        )

    @Test
    fun buildFilterComplexWithoutMissingAudioDoesNotDuplicateInputs() {
        val analysisResults =
            listOf(
                media("first.mp4", hasAudio = true),
                media("second.mp4", hasAudio = true)
            )

        val filter = join.buildFilterComplex(analysisResults)

        assertEquals("[0:v:0][1:v:0][0:a:0][1:a:0]concat=n=2:v=1:a=1[outv][outa]", filter)
    }

    @Test
    fun buildFilterComplexUsesSilenceOnlyForMissingAudioInputs() {
        val analysisResults =
            listOf(
                media("first.mp4", hasAudio = true),
                media("second.mp4", hasAudio = false)
            )

        val filter = join.buildFilterComplex(analysisResults)

        assertEquals("[0:v:0][1:v:0][0:a:0][2:a:0]concat=n=2:v=1:a=1[outv][outa]", filter)
    }

    private fun media(name: String, hasAudio: Boolean): MediaAnalysisResult {
        val file = File(name)
        return MediaAnalysisResult(
            SimplifiedMediaFile(originalFile = file),
            listOf(SimplifiedVideoStream(index = "0")),
            if (hasAudio) listOf(SimplifiedAudioStream(index = "1", codec = "aac")) else emptyList(),
            emptyList()
        )
    }
}
