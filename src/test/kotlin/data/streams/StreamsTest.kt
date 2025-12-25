package data.streams

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.*
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import ui.progress.Progress
import ui.progress.ProgressDefault

class StreamsTest {
    private val logger = LoggerFactory.getLogger(StreamsTest::class.java)
    private val file: File = File("src/test/resources/test.mkv")
    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(progress)
    private val streams: Set<Streams> = setOf(FfprobeStreams(commandRunner), MediainfoStreams(commandRunner))

    @Test
    fun getStreamsInfo() {
        Assertions.assertDoesNotThrow {
            streams.forEach { stream ->
                logger.info("Testing ${stream::class.simpleName}")
                val info = stream.getStreamsInfo(file)
                logger.info("Streams Info from ${stream::class.simpleName}: $info")
                Assertions.assertNotNull(info)
            }
        }
    }

    @Test
    fun getUnsupportedAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { stream ->
                logger.info("Testing ${stream::class.simpleName}")
                val unsupported = stream.getUnsupportedAudioStreams(file)
                logger.info("Unsupported Audio Streams from ${stream::class.simpleName}: $unsupported")
                Assertions.assertNotNull(unsupported)
            }
        }
    }

    @Test
    fun getAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { stream ->
                logger.info("Testing ${stream::class.simpleName}")
                val audio = stream.getAudioStreams(file)
                logger.info("Audio Streams from ${stream::class.simpleName}: $audio")
                Assertions.assertNotNull(audio)
            }
        }
    }

    @Test
    fun getVideoStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { stream ->
                logger.info("Testing ${stream::class.simpleName}")
                val video = stream.getVideoStreams(file)
                logger.info("Video Streams from ${stream::class.simpleName}: $video")
                Assertions.assertNotNull(video)
            }
        }
    }

    @Test
    fun getSubtitleStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { stream ->
                logger.info("Testing ${stream::class.simpleName}")
                val subtitle = stream.getSubtitleStreams(file)
                logger.info("Subtitle Streams from ${stream::class.simpleName}: $subtitle")
                Assertions.assertNotNull(subtitle)
            }
        }
    }
}
