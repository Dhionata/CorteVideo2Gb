package video.quality

import data.MediaAnalyser
import data.timeCalculator.DefaultTimeCalculator
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import support.RecordingCommandRunner
import support.StaticStreams

class QualityCalculatorTest {
    private val originalVideoFile = File("src/test/resources/test.mkv")
    private val distortedVideoFile = File("src/test/resources/test.mp4")

    @Test
    fun calculateComparisonUsesProvidedStrategyAndParsesOutput() {
        val commandRunner =
            RecordingCommandRunner(output = "RESULT: 95.0")
        val qualityCalculator =
            QualityCalculatorDefault(
                commandRunner = commandRunner,
                userNotifier = FakeUserNotifier(),
                mediaAnalyser =
                    MediaAnalyser(
                        setOf(
                            StaticStreams(
                                listOf(
                                    mapOf(
                                        "format_name" to "matroska",
                                        "duration" to "00:00:10.000"
                                    )
                                )
                            )
                        )
                    ),
                timeCalculator = DefaultTimeCalculator()
            )

        val strategy =
            object : ComparisonStrategy {
                override val displayName: String = "Fake"

                override fun buildFfmpegFilterArgs(
                    originalVideo: File,
                    distortedVideo: File,
                ): List<String> = listOf("ffmpeg", "-i", originalVideo.path, "-i", distortedVideo.path)

                override fun parseResult(ffmpegOutput: String): String? = ffmpegOutput.substringAfter("RESULT: ")
            }

        val result =
            qualityCalculator.calculateComparison(originalVideoFile, distortedVideoFile, strategy)

        assertEquals("95.0", result)
        val command = commandRunner.commands.single()
        assertTrue(command.contains(originalVideoFile.path))
        assertTrue(command.contains(distortedVideoFile.path))
    }
}
