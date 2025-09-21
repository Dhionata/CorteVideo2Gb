package data.streams

import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.io.File
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

class StreamsTest {
    private val file: File = File("src/test/resources/test.mkv")
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val streams: Set<Streams> = setOf(FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator))

    @Test
    fun getStreamsInfo() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getStreamsInfo(file) }
        }
    }

    @Test
    fun getUnsupportedAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getUnsupportedAudioStreams(file) }
        }
    }

    @Test
    fun getAudioStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getAudioStreams(file) }
        }
    }

    @Test
    fun getVideoStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getVideoStreams(file) }
        }
    }

    @Test
    fun getSubtitleStreams() {
        Assertions.assertDoesNotThrow {
            streams.forEach { it.getSubtitleStreams(file) }
        }
    }
}
